#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
可编程主叫（UAC）按键注入器：没有真实话机时，用它拨打 IVR 号码并按时间点发送 DTMF。

存在的意义：
  IVR 的「收号」节点不是靠 Asterisk 的 getdtmf，而是靠 AudioSocket 0x03 DTMF 帧
  （Asterisk 22.4+ 才有 DTMF 转发）。sipp 的 send 只能造 SIP 报文，造不出 RTP 里的
  telephone-event，所以按键只能由一个自己控制 RTP 的 UAC 来发。

用法：
  python3 ivr_keypad.py --did 027666666 --digit 1 --digit-at 8 --hold 12
  python3 ivr_keypad.py --did 027666666 --digit '*' --digit-at 6      # 结束符/无效键
  python3 ivr_keypad.py --did 027666666 --no-digit --hold 10          # 完全不按键

说明：
  - 只做 IP 对接，不发 REGISTER（和 sip 中继一致）。
  - 全程 20ms 一包 PCMU 静音，保证 RTP 活跃，不被 res_pjsip 的 60 秒 RTP 超时踢掉。
  - DTMF 走 RFC4733（payload 101），三包同 event，最后一包带 E 位结束。
"""
import argparse
import random
import socket
import struct
import sys
import threading
import time

LOG_LOCK = threading.Lock()


def log(msg):
    with LOG_LOCK:
        print("%s %s" % (time.strftime("%H:%M:%S"), msg), flush=True)


def new_tag():
    return "%08x" % random.getrandbits(32)


def parse_message(data):
    head, _, body = data.partition(b"\r\n\r\n")
    lines = head.decode("utf-8", "replace").split("\r\n")
    start = lines[0] if lines else ""
    headers = {}
    for line in lines[1:]:
        if ":" not in line:
            continue
        name, _, value = line.partition(":")
        name = name.strip().lower()
        if name in headers:
            headers[name] = headers[name] + "\r\n" + line.strip()
        else:
            headers[name] = value.strip()
    return start, headers, body


def sdp_peer(body):
    ip, port = None, None
    for raw in (body or "").decode("utf-8", "replace").split("\r\n"):
        if raw.startswith("c=IN IP4"):
            ip = raw.split()[-1]
        elif raw.startswith("m=audio"):
            port = int(raw.split()[1])
    return ip, port


def sdp_local(ip, port):
    return ("v=0\r\n"
            "o=- %d 1 IN IP4 %s\r\n"
            "s=ivr-keypad\r\n"
            "c=IN IP4 %s\r\n"
            "t=0 0\r\n"
            "m=audio %d RTP/AVP 0 101\r\n"
            "a=rtpmap:0 PCMU/8000\r\n"
            "a=rtpmap:101 telephone-event/8000\r\n"
            "a=fmtp:101 0-16\r\n"
            "a=ptime:20\r\n"
            "a=sendrecv\r\n") % (int(time.time()), ip, ip, port)


DIGIT_EVENT = {
    "0": 0, "1": 1, "2": 2, "3": 3, "4": 4, "5": 5, "6": 6, "7": 7, "8": 8, "9": 9,
    "*": 10, "#": 11, "A": 12, "B": 13, "C": 14, "D": 15,
}


class Uac(object):
    def __init__(self, host, port, did, caller, local_ip, rtp_port, digit="1"):
        self.host = host
        self.port = port
        self.did = did
        self.caller = caller
        self.digit = digit
        self.local_ip = local_ip
        self.rtp_port = rtp_port
        self.sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.sock.bind(("0.0.0.0", 0))
        self.sock.settimeout(0.5)
        self.rtp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.rtp.bind(("0.0.0.0", rtp_port))
        self.call_id = "%d%s@ivr-keypad" % (int(time.time()), new_tag())
        self.from_tag = new_tag()
        self.branch = "z9hG4bK" + new_tag()
        self.cseq = 1
        self.peer = (host, port)
        self.peer_rtp = None
        self.stopped = threading.Event()
        self.digits = []
        self.digit_at = None
        self.answered_at = None
        # 200 OK 里的 To 头带 tag，ACK/BYE 必须原样带回，否则 Asterisk 认不出对话（会回 501）
        self.to_header = None

    # ---------------------------------------------------------- SIP 发包
    def send(self, text):
        self.sock.sendto(text.encode("utf-8"), self.peer)

    def common(self):
        return [
            "Via: SIP/2.0/UDP %s:%d;branch=%s" % (self.local_ip, self.sock.getsockname()[1], self.branch),
            "Max-Forwards: 70",
            "From: <sip:%s@%s>;tag=%s" % (self.caller, self.host, self.from_tag),
            "To: %s" % (self.to_header or "<sip:%s@%s:%d>" % (self.did, self.host, self.port)),
            "Call-ID: %s" % self.call_id,
            "Contact: <sip:%s@%s:%d>" % (self.caller, self.local_ip, self.sock.getsockname()[1]),
            "User-Agent: itxinfei-ivr-keypad",
        ]

    def invite(self):
        body = sdp_local(self.local_ip, self.rtp_port)
        msg = "\r\n".join(["INVITE sip:%s@%s:%d SIP/2.0" % (self.did, self.host, self.port)]
                          + self.common()
                          + ["CSeq: %d INVITE" % self.cseq,
                             "Content-Type: application/sdp",
                             "Content-Length: %d" % len(body)]) + "\r\n\r\n" + body
        log("[UAC] INVITE → sip:%s@%s:%d 主叫=%s rtp=%d" % (self.did, self.host, self.port, self.caller, self.rtp_port))
        self.send(msg)

    def ack(self):
        msg = "\r\n".join(["ACK sip:%s@%s:%d SIP/2.0" % (self.did, self.host, self.port)]
                          + self.common()
                          + ["CSeq: %d ACK" % self.cseq, "Content-Length: 0"]) + "\r\n\r\n"
        self.send(msg)
        log("[UAC] ACK")

    def bye(self):
        self.cseq += 1
        msg = "\r\n".join(["BYE sip:%s@%s:%d SIP/2.0" % (self.did, self.host, self.port)]
                          + self.common()
                          + ["CSeq: %d BYE" % self.cseq, "Content-Length: 0"]) + "\r\n\r\n"
        self.send(msg)
        log("[UAC] BYE")

    def reply(self, headers, code, phrase, to_tag=None):
        to_header = headers.get("to", "")
        if code > 100 and "tag=" not in to_header:
            to_header = "%s;tag=%s" % (to_header, to_tag or new_tag())
        msg = "\r\n".join([
            "SIP/2.0 %d %s" % (code, phrase),
            "Via: %s" % headers.get("via", ""),
            "From: %s" % headers.get("from", ""),
            "To: %s" % to_header,
            "Call-ID: %s" % headers.get("call-id", ""),
            "CSeq: %s" % headers.get("cseq", ""),
            "Content-Length: 0",
        ]) + "\r\n\r\n"
        self.send(msg)

    # ---------------------------------------------------------- RTP
    def rtp_loop(self):
        seq = random.randint(0, 30000)
        ts = random.randint(0, 100000)
        ssrc = random.getrandbits(32)
        payload = bytes([0xFF] * 160)  # PCMU 静音
        sent = 0
        digit_sent = False
        while not self.stopped.is_set():
            if self.answered_at is not None:
                elapsed = time.time() - self.answered_at
                if (not digit_sent and self.digits and self.digit_at is not None
                        and elapsed >= self.digit_at):
                    for idx, digit in enumerate(self.digits):
                        event = DIGIT_EVENT.get(digit.upper())
                        if event is None:
                            log("[UAC] 忽略不支持的按键 %r" % digit)
                            continue
                        for k in range(3):
                            duration = 160 * (k + 1)
                            end_bit = 0x80 if k == 2 else 0x00
                            body = struct.pack("!BBBB", event, end_bit | 0x0A, (duration >> 8) & 0xFF, duration & 0xFF)
                            self.send_rtp(seq, ts, ssrc, 101, body)
                            seq += 1
                            ts += 160
                            time.sleep(0.02)
                        log("[UAC] 发按键 %s（event=%d）" % (digit, event))
                    digit_sent = True
                    continue
            self.send_rtp(seq, ts, ssrc, 0, payload)
            seq += 1
            ts += 160
            sent += 1
            time.sleep(0.02)
        log("[UAC] RTP 共发送 %d 包" % sent)

    def send_rtp(self, seq, ts, ssrc, pt, body):
        if not self.peer_rtp:
            return
        header = struct.pack("!BBHII", 0x80, pt, seq & 0xFFFF, ts & 0xFFFFFFFF, ssrc)
        try:
            self.rtp.sendto(header + body, self.peer_rtp)
        except OSError:
            pass

    # ---------------------------------------------------------- 主流程
    def run(self, no_digit, digit_at, hold):
        self.digits = [] if no_digit else list(self.digit)
        self.digit_at = digit_at
        self.invite()
        deadline = time.time() + 30
        answered = False
        while time.time() < deadline and not answered:
            try:
                data, addr = self.sock.recvfrom(65535)
            except socket.timeout:
                continue
            start, headers, body = parse_message(data)
            method = start.split(" ")[0].upper() if start else ""
            if start.startswith("SIP/2.0"):
                code = int(start.split(" ")[1])
                if code < 200:
                    log("[UAC] ← %s" % start)
                    if code == 183:
                        peer = sdp_peer(body)
                        if peer[0]:
                            self.peer_rtp = peer
                    continue
                if code >= 300:
                    log("[UAC] ← 呼叫被拒 %s" % start)
                    return 1
                log("[UAC] ← %s" % start)
                self.to_header = headers.get("to")
                self.peer_rtp = sdp_peer(body)
                self.cseq = int(headers.get("cseq", "1 INVITE").split()[0])
                self.ack()
                if self.peer_rtp[0] is None:
                    self.peer_rtp = (addr[0], 4000)
                log("[UAC] 接通，对端 RTP=%s:%s" % self.peer_rtp)
                self.answered_at = time.time()
                answered = True
            elif method == "BYE":
                log("[UAC] ← BYE（对端挂断）")
                self.reply(headers, 200, "OK")
                return 0
            elif method == "INFO":
                self.reply(headers, 200, "OK")
            elif method == "OPTIONS":
                self.reply(headers, 200, "OK")
        if not answered:
            log("[UAC] 30 秒内没接通，放弃")
            return 1

        sender = threading.Thread(target=self.rtp_loop, daemon=True)
        sender.start()

        end = time.time() + hold
        self.sock.settimeout(0.5)
        while time.time() < end:
            try:
                data, addr = self.sock.recvfrom(65535)
            except socket.timeout:
                continue
            start, headers, body = parse_message(data)
            method = start.split(" ")[0].upper() if start else ""
            if method == "BYE":
                log("[UAC] ← BYE（对端挂断），通话 %.1f 秒" % (time.time() - self.answered_at))
                self.reply(headers, 200, "OK")
                self.stopped.set()
                sender.join(timeout=2)
                return 0
            elif method in ("INFO", "OPTIONS", "UPDATE"):
                self.reply(headers, 200, "OK")

        log("[UAC] 保持 %.0f 秒到点，主动挂断" % hold)
        self.bye()
        t = time.time() + 3
        while time.time() < t:
            try:
                data, _ = self.sock.recvfrom(65535)
            except socket.timeout:
                continue
            start, _, _ = parse_message(data)
            if start.startswith("SIP/2.0"):
                log("[UAC] ← %s" % start)
                break
        self.stopped.set()
        sender.join(timeout=2)
        return 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=5060)
    ap.add_argument("--did", default="027666666")
    ap.add_argument("--caller", default="13900000009")
    ap.add_argument("--digit", default="1")
    ap.add_argument("--digit-at", type=float, default=8.0)
    ap.add_argument("--hold", type=float, default=12.0)
    ap.add_argument("--rtp-port", type=int, default=0)
    ap.add_argument("--no-digit", action="store_true")
    args = ap.parse_args()

    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect((args.host, args.port))
        local_ip = probe.getsockname()[0]
    except OSError:
        local_ip = "127.0.0.1"
    finally:
        probe.close()

    rtp_port = args.rtp_port
    if not rtp_port:
        tmp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        tmp.bind(("0.0.0.0", 0))
        rtp_port = tmp.getsockname()[1]
        tmp.close()

    uac = Uac(args.host, args.port, args.did, args.caller, local_ip, rtp_port, args.digit)
    return uac.run(args.no_digit, args.digit_at, args.hold)


if __name__ == "__main__":
    sys.exit(main())
