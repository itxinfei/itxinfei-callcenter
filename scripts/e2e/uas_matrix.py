#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
可编程被叫（号码行为表 UAS）：一个进程模拟运营商侧各种接听结局，用来在没有真实外呼线路时
把「外呼任务 -> 调度器 -> AMI Originate -> 中继 -> 被叫结局 -> 结果码 -> CDR/录音」整条链路测实。

行为按被叫号**后两位**决定（调度器只把号码送出来，所以用号码编码结局最省事）：

  后两位 01  200 接听，保持 15s，发 440Hz 回铃样音频 -> 期望结果码 1000 正常挂断
  后两位 02  486 Busy Here                          -> 期望 1017 忙
  后两位 03  180 振铃后一直不接（保持 40s）          -> Asterisk 超时，期望 1018 未应答
  后两位 04  404 Not Found                          -> 期望 1001 空号
  后两位 05  503 Service Unavailable                -> 期望 9999/异常（观察项，映射由 Asterisk 决定）
  后两位 06  183 早媒体(带 SDP，放 3s) 后 200 接听  -> 期望 1000 正常挂断（验彩铃/早媒体分支）
  后两位 07  200 接听后 2s 主动挂断                  -> 期望 1000 正常挂断（短通话）
  后两位 08  200 接听但**不发 RTP**（黑洞）           -> 期望 1000，用于验录音/媒体缺失分支
  其他       200 接听保持 5s

用法：
  python uas_matrix.py --port 5090                     # 当假运营商，供 trunk 指向本机
  python uas_matrix.py --selftest                      # 自测：本机发 INVITE 校验 8 种结局
  python uas_matrix.py --port 5090 --tone silence      # 接听时不放音（纯静音 RTP）

说明：
  - 不注册、不需要口令：Asterisk 侧用「IP 对接」的中继指向本机端口即可。
  - 每个会话独立 RTP 端口（rtp_base + 序号*2），支持并发多路。
  - 收到 OPTIONS 回 200（供 qualify 探测），收到 BYE/CANCEL 按 RFC 应答。
"""
import argparse
import math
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


# ---------------------------------------------------------------- 号码 -> 结局
# answer_seconds: 接听保持多久后由 UAS 主动 BYE；None 表示不接（拒绝/振铃/错误响应）
BEHAVIORS = {
    "01": dict(kind="answer", answer_seconds=15, note="接听15s"),
    "02": dict(kind="reject", code=486, reason="Busy Here", note="486 忙"),
    "03": dict(kind="ring_only", ring_seconds=40, note="只振铃不接"),
    "04": dict(kind="reject", code=404, reason="Not Found", note="404 空号"),
    "05": dict(kind="reject", code=503, reason="Service Unavailable", note="503 拒接"),
    "06": dict(kind="early_media", early_seconds=3, answer_seconds=10, note="183彩铃3s后接听"),
    "07": dict(kind="answer", answer_seconds=2, note="接听2s即挂"),
    "08": dict(kind="answer", answer_seconds=10, no_rtp=True, note="接听但不发RTP"),
}
DEFAULT_BEHAVIOR = dict(kind="answer", answer_seconds=5, note="接听5s")


def behavior_of(number):
    tail = (number or "")[-2:]
    return BEHAVIORS.get(tail, DEFAULT_BEHAVIOR), tail


# ---------------------------------------------------------------- 工具
def ulaw_encode(sample):
    sign = 0x00 if sample >= 0 else 0x80
    a = min(abs(int(sample)), 32635) + 0x84
    exp = 7
    mask = 0x4000
    while exp > 0 and (a & mask) == 0:
        mask >>= 1
        exp -= 1
    mant = (a >> (exp + 3)) & 0x0F
    return (~(sign | (exp << 4) | mant)) & 0xFF


def tone_payload(tone, samples=160, phase=0):
    """20ms @8kHz 的 PCMU 负载。tone=silence 时全 0xFF（µ-law 静音）。"""
    if tone == "silence":
        return bytes([0xFF] * samples), phase
    data = bytearray(samples)
    for i in range(samples):
        sample = 12000 * math.sin(2 * math.pi * 440 * ((phase + i) / 8000.0))
        data[i] = ulaw_encode(sample)
    return bytes(data), (phase + samples) % 8000


def new_tag():
    return "%08x" % random.getrandbits(32)


def new_call_id():
    return "%d.%s@uas-matrix" % (int(time.time() * 1000) % 1000000, new_tag())


def parse_message(data):
    if isinstance(data, str):
        data = data.encode("utf-8", "replace")
    head, _, body = data.partition(b"\r\n\r\n")
    lines = head.decode("utf-8", "replace").split("\r\n")
    start = lines[0] if lines else ""
    headers = {}
    order = []
    for line in lines[1:]:
        if ":" not in line:
            continue
        name, _, value = line.partition(":")
        name = name.strip().lower()
        value = value.strip()
        # Via 允许多行
        if name in headers:
            headers[name] = headers[name] + "\r\n" + line.strip()
        else:
            headers[name] = value
            order.append(name)
    return start, headers, body


def sdp_for(ip, port):
    return ("v=0\r\n"
            "o=- %d %d IN IP4 %s\r\n"
            "s=uas-matrix\r\n"
            "c=IN IP4 %s\r\n"
            "t=0 0\r\n"
            "m=audio %d RTP/AVP 0\r\n"
            "a=rtpmap:0 PCMU/8000\r\n"
            "a=ptime:20\r\n"
            "a=sendrecv\r\n") % (int(time.time()), int(time.time()), ip, ip, port)


def sdp_peer(body):
    """从对端 SDP 里取 RTP 目标 IP 与端口。"""
    ip, port = None, None
    for raw in (body or "").decode("utf-8", "replace").split("\r\n"):
        if raw.startswith("c=IN IP4"):
            ip = raw.split()[-1]
        elif raw.startswith("m=audio"):
            port = int(raw.split()[1])
    return ip, port


# ---------------------------------------------------------------- 会话
class Call(object):
    def __init__(self, call_id, number, behavior, peer, invite_headers, branch, cseq, rtp_port):
        self.call_id = call_id
        self.number = number
        self.behavior = behavior
        self.peer = peer
        self.headers = invite_headers
        self.branch = branch
        self.cseq = cseq
        self.rtp_port = rtp_port
        self.to_tag = new_tag()
        self.state = "new"
        self.started = time.time()
        self.peer_rtp = (None, None)
        self.stop = threading.Event()
        self.last_response = None


class UasMatrix(object):
    def __init__(self, bind="0.0.0.0", port=5090, rtp_base=5092, tone="tone"):
        self.bind = bind
        self.port = port
        self.rtp_base = rtp_base
        self.tone = tone
        self.sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.sock.bind((bind, port))
        self.calls = {}
        self.local_ip = None
        self.rtp_index = 0

    def send(self, text, addr):
        self.sock.sendto(text.encode("utf-8"), addr)

    def base_response(self, call, code, phrases, body="", extra_headers=None):
        headers = call.headers
        to_header = headers.get("to", "")
        if "tag=" not in to_header:
            to_header = "%s;tag=%s" % (to_header, call.to_tag)
        lines = [
            "SIP/2.0 %d %s" % (code, phrases),
            "Via: %s" % headers.get("via", ""),
            "From: %s" % headers.get("from", ""),
            "To: %s" % to_header,
            "Call-ID: %s" % call.call_id,
            "CSeq: %s" % headers.get("cseq", ""),
        ]
        if code >= 180:
            lines.append("Contact: <sip:%s:%d>" % (self.local_ip, self.port))
        for key, value in (extra_headers or {}).items():
            lines.append("%s: %s" % (key, value))
        if body:
            lines.append("Content-Type: application/sdp")
        lines.append("Content-Length: %d" % len(body))
        return "\r\n".join(lines) + "\r\n\r\n" + body

    # ---------------- 收包主循环
    def serve(self):
        log("[UAS] 监听 %s:%d（rtp from %d）tone=%s" % (self.bind, self.port, self.rtp_base, self.tone))
        while True:
            try:
                data, addr = self.sock.recvfrom(65535)
            except ConnectionResetError:
                # Windows 上 UDP 会把对端 ICMP 不可达当作连接重置抛出来，忽略即可
                time.sleep(0.05)
                continue
            if self.local_ip is None:
                probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
                try:
                    probe.connect((addr[0], 9))
                    self.local_ip = probe.getsockname()[0]
                except OSError:
                    self.local_ip = "127.0.0.1"
                finally:
                    probe.close()
            try:
                start, headers, body = parse_message(data)
                method = start.split(" ")[0].upper() if start else ""
                if method == "INVITE":
                    self.on_invite(start, headers, body, addr)
                elif method == "ACK":
                    self.on_ack(headers)
                elif method == "BYE":
                    self.on_bye(headers, addr)
                elif method == "CANCEL":
                    self.on_cancel(headers, addr)
                elif method == "OPTIONS":
                    self.on_options(headers, addr)
                elif method in ("INFO", "UPDATE", "NOTIFY"):
                    self.respond_simple(headers, addr, 200, "OK")
                elif method == "REGISTER":
                    # 不支持注册：IP 对接中继不需要；账号认证中继请用 uas.py
                    self.respond_simple(headers, addr, 405, "Method Not Allowed")
                else:
                    self.respond_simple(headers, addr, 501, "Not Implemented")
            except Exception as exc:  # 单包出错不能把服务打死
                log("[UAS] 处理异常: %r" % exc)

    def respond_simple(self, headers, addr, code, phrase):
        to_header = headers.get("to", "")
        if code > 100 and "tag=" not in to_header:
            to_header = "%s;tag=%s" % (to_header, new_tag())
        msg = "\r\n".join([
            "SIP/2.0 %d %s" % (code, phrase),
            "Via: %s" % headers.get("via", ""),
            "From: %s" % headers.get("from", ""),
            "To: %s" % to_header,
            "Call-ID: %s" % headers.get("call-id", ""),
            "CSeq: %s" % headers.get("cseq", ""),
            "Content-Length: 0",
        ]) + "\r\n\r\n"
        self.send(msg, addr)

    def on_options(self, headers, addr):
        msg = "\r\n".join([
            "SIP/2.0 200 OK",
            "Via: %s" % headers.get("via", ""),
            "From: %s" % headers.get("from", ""),
            "To: %s;tag=%s" % (headers.get("to", ""), new_tag()),
            "Call-ID: %s" % headers.get("call-id", ""),
            "CSeq: %s" % headers.get("cseq", ""),
            "Allow: INVITE,ACK,BYE,CANCEL,OPTIONS,INFO",
            "Accept: application/sdp",
            "Content-Length: 0",
        ]) + "\r\n\r\n"
        self.send(msg, addr)

    def on_invite(self, start, headers, body, addr):
        call_id = headers.get("call-id", "")
        ruri = start.split(" ")[1] if len(start.split(" ")) > 1 else ""
        number = ruri.split("sip:")[-1].split("@")[0] if "sip:" in ruri else ""
        if not number:
            # 有些栈把号码放在 To 头里
            to = headers.get("to", "")
            number = to.split("sip:")[-1].split("@")[0].split(">")[0] if "sip:" in to else ""
        behavior, tail = behavior_of(number)
        existing = self.calls.get(call_id)
        if existing and existing.last_response:
            # INVITE 重传：原样重发上次响应，避免重复起会话
            self.send(existing.last_response, addr)
            return
        self.rtp_index = (self.rtp_index + 1) % 200
        call = Call(call_id, number, behavior, addr, headers, headers.get("via", ""),
                    headers.get("cseq", ""), self.rtp_base + self.rtp_index * 2)
        self.calls[call_id] = call
        log("[UAS] INVITE 被叫=%s 行为=%s(%s) 来自 %s:%d" % (number or "?", behavior["kind"], behavior.get("note", ""), addr[0], addr[1]))

        kind = behavior["kind"]
        if kind == "reject":
            call.last_response = self.base_response(call, behavior["code"], behavior["reason"],
                                                    extra_headers={"Reason": 'Q.850;cause=%d' % (17 if behavior["code"] == 486 else 16)})
            self.send(call.last_response, addr)
            call.state = "rejected"
            return

        if kind == "ring_only":
            ring = self.base_response(call, 180, "Ringing")
            self.send(ring, addr)
            call.state = "ringing"
            # 一直不接；到点后补 480，避免对端无限等
            def later():
                time.sleep(behavior.get("ring_seconds", 40))
                if call.state == "ringing":
                    self.send(self.base_response(call, 480, "Temporarily Unavailable"), addr)
                    call.state = "timeout"
            threading.Thread(target=later, daemon=True).start()
            return

        # 正常接听；early_media 先给 183 再 200
        ip, port = sdp_peer(body)
        call.peer_rtp = (ip or addr[0], port or 0)

        def answer_later():
            if kind == "early_media":
                self.send(self.base_response(call, 100, "Trying"), addr)
                early = self.base_response(call, 183, "Session Progress",
                                           sdp_for(self.local_ip, call.rtp_port))
                self.send(early, addr)
                call.state = "early"
                self.start_media(call)  # 早媒体：先放音
                time.sleep(behavior.get("early_seconds", 3))
                call.stop.set()
                time.sleep(0.05)
            ok = self.base_response(call, 200, "OK", sdp_for(self.local_ip, call.rtp_port))
            call.last_response = ok
            self.send(ok, addr)
            call.state = "answered"
            if not behavior.get("no_rtp"):
                self.start_media(call)
            hold = behavior.get("answer_seconds", 5)
            time.sleep(hold)
            # ACK 到达后状态会变成 talking，两种状态都算「已接通」，到点由本端挂断
            if call.state in ("answered", "talking"):
                self.send_bye(call)

        threading.Thread(target=answer_later, daemon=True).start()

    def start_media(self, call):
        ip, port = call.peer_rtp
        if not port:
            return
        stop = threading.Event()
        call.media_stop = stop
        tone = "silence" if call.behavior.get("no_rtp") else self.tone
        ssrc = random.getrandbits(32)

        def sender():
            seq = 0
            ts = 0
            phase = 0
            sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            try:
                while not stop.is_set() and not call.stop.is_set():
                    payload, phase = tone_payload(tone, 160, phase)
                    header = struct.pack("!BBHII", 0x80, 0, seq & 0xFFFF, ts & 0xFFFFFFFF, ssrc)
                    sock.sendto(header + payload, (ip, port))
                    seq += 1
                    ts += 160
                    time.sleep(0.02)
            finally:
                sock.close()

        threading.Thread(target=sender, daemon=True).start()

    def on_ack(self, headers):
        call = self.calls.get(headers.get("call-id", ""))
        if call:
            call.state = "talking"

    def on_bye(self, headers, addr):
        call = self.calls.get(headers.get("call-id", ""))
        if call:
            self.stop_media(call)
            call.state = "hangup"
            log("[UAS] 对端挂断 被叫=%s 通话 %.1fs" % (call.number, time.time() - call.started))
        self.respond_simple(headers, addr, 200, "OK")

    def on_cancel(self, headers, addr):
        call = self.calls.get(headers.get("call-id", ""))
        self.respond_simple(headers, addr, 200, "OK")
        if call:
            self.stop_media(call)
            call.state = "cancelled"
            cancel_headers = dict(headers)
            cancel_headers["cseq"] = call.cseq
            self.send(self.base_response(call, 487, "Request Terminated"), addr)

    def stop_media(self, call):
        stop = getattr(call, "media_stop", None)
        if stop:
            stop.set()

    def send_bye(self, call):
        """UAS 主动挂断：From/To 互换，CSeq 递增。"""
        to_header = call.headers.get("to", "")
        if "tag=" not in to_header:
            to_header = "%s;tag=%s" % (to_header, call.to_tag)
        from_header = call.headers.get("from", "")
        from_header = "%s;tag=%s" % (from_header, call.to_tag) if "tag=" not in from_header else from_header
        contact = call.headers.get("contact", "<sip:%s:%d>" % (self.local_ip, self.port))
        target = contact.strip().strip("<>")
        cseq_num = 1
        try:
            cseq_num = int(call.headers.get("cseq", "1 INVITE").split()[0]) + 1
        except (ValueError, IndexError):
            pass
        bye = "\r\n".join([
            "SIP/2.0 BYE %s" % target,
            "Via: SIP/2.0/UDP %s:%d;branch=z9hG4bK%s" % (self.local_ip, self.port, new_tag()),
            "From: %s" % to_header,
            "To: %s" % from_header,
            "Call-ID: %s" % call.call_id,
            "CSeq: %d BYE" % cseq_num,
            "Max-Forwards: 70",
            "Content-Length: 0",
        ]) + "\r\n\r\n"
        self.send(bye, call.peer)
        call.state = "bye-sent"
        log("[UAS] 主动挂断 被叫=%s 通话 %.1fs" % (call.number, time.time() - call.started))
        self.stop_media(call)


# ---------------------------------------------------------------- 自测
def selftest(bind_host="127.0.0.1", port=5090, rtp_base=5092):
    """本机起 UAS + 发 INVITE，逐条校验 8 种结局是否真的按号码返回。"""
    server = UasMatrix(bind=bind_host, port=port, rtp_base=rtp_base)
    threading.Thread(target=server.serve, daemon=True).start()
    time.sleep(0.3)

    def invite(number, wait=6.0, expect_seq=None):
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.bind(("127.0.0.1", 0))
        sock.settimeout(0.4)
        local = sock.getsockname()
        call_id = new_call_id()
        from_tag = new_tag()
        body = sdp_for("127.0.0.1", local[1] + 1000)
        msg = "\r\n".join([
            "INVITE sip:%s@%s:%d SIP/2.0" % (number, bind_host, port),
            "Via: SIP/2.0/UDP 127.0.0.1:%d;branch=z9hG4bK%s" % (local[1], new_tag()),
            "From: <sip:tfake@127.0.0.1>;tag=%s" % from_tag,
            "To: <sip:%s@%s>" % (number, bind_host),
            "Call-ID: %s" % call_id,
            "CSeq: 1 INVITE",
            "Contact: <sip:tfake@127.0.0.1:%d>" % local[1],
            "Max-Forwards: 70",
            "Content-Type: application/sdp",
            "Content-Length: %d" % len(body),
        ]) + "\r\n\r\n" + body
        sent = time.time()
        sock.sendto(msg.encode(), (bind_host, port))
        codes = []
        sdp_seen = False
        deadline = sent + wait
        answered = False
        while time.time() < deadline:
            try:
                data, _ = sock.recvfrom(65535)
            except socket.timeout:
                if expect_seq and len(codes) >= len(expect_seq):
                    break
                continue
            start, headers, rbody = parse_message(data)
            if not start.startswith("SIP/2.0"):
                continue
            code = int(start.split()[1])
            codes.append(code)
            text = rbody.decode("utf-8", "replace") if isinstance(rbody, (bytes, bytearray)) else (rbody or "")
            if "m=audio" in text:
                sdp_seen = True
            if code == 200 and not answered:
                answered = True
                ack = "\r\n".join([
                    "ACK sip:%s@%s:%d SIP/2.0" % (number, bind_host, port),
                    "Via: SIP/2.0/UDP 127.0.0.1:%d;branch=z9hG4bK%s" % (local[1], new_tag()),
                    "From: <sip:tfake@127.0.0.1>;tag=%s" % from_tag,
                    "To: %s" % headers.get("to", ""),
                    "Call-ID: %s" % call_id,
                    "CSeq: 1 ACK",
                    "Max-Forwards: 70",
                    "Content-Length: 0",
                ]) + "\r\n\r\n"
                sock.sendto(ack.encode(), (bind_host, port))
                if number.endswith(("01", "07", "08")):
                    break
        sock.close()
        return codes, sdp_seen

    cases = [
        ("13900000001", "200 接听", lambda codes, sdp: 200 in codes and sdp),
        ("13900000002", "486 忙", lambda codes, sdp: 486 in codes),
        ("13900000003", "180 只振铃", lambda codes, sdp: 180 in codes and 200 not in codes),
        ("13900000004", "404 空号", lambda codes, sdp: 404 in codes),
        ("13900000005", "503 拒接", lambda codes, sdp: 503 in codes),
        ("13900000006", "183 早媒体后 200", lambda codes, sdp: 183 in codes and 200 in codes and sdp),
        ("13900000007", "200 后 2s 挂断", lambda codes, sdp: 200 in codes),
        ("13900000008", "200 不发 RTP", lambda codes, sdp: 200 in codes),
    ]
    print("")
    print("%-14s %-18s %-10s %-8s %s" % ("被叫", "期望结局", "实际响应", "SDP", "判定"))
    print("-" * 70)
    failures = 0
    for number, name, check in cases:
        codes, sdp = invite(number, wait=6.0)
        ok = False
        try:
            ok = check(codes, sdp)
        except Exception:
            ok = False
        if not ok:
            failures += 1
        print("%-14s %-18s %-10s %-8s %s" % (
            number, name, ",".join(str(c) for c in codes) or "-", "有" if sdp else "无",
            "PASS" if ok else "FAIL"))
    print("")
    print("自测结果：%d/%d 通过" % (len(cases) - failures, len(cases)))
    return 0 if failures == 0 else 1


def main():
    parser = argparse.ArgumentParser(description="可编程被叫 UAS：按被叫号返回不同接听结局")
    parser.add_argument("--bind", default="0.0.0.0", help="监听地址，默认 0.0.0.0")
    parser.add_argument("--port", type=int, default=5090, help="SIP 端口，默认 5090")
    parser.add_argument("--rtp-base", type=int, default=5092, help="RTP 起始端口，默认 5092")
    parser.add_argument("--tone", default="tone", choices=["tone", "silence"], help="接听时发 440Hz 音还是纯静音")
    parser.add_argument("--selftest", action="store_true", help="自测 8 种结局（本机回环，不需要 Asterisk）")
    args = parser.parse_args()
    if args.selftest:
        sys.exit(selftest("127.0.0.1", args.port, args.rtp_base))
    UasMatrix(args.bind, args.port, args.rtp_base, args.tone).serve()


if __name__ == "__main__":
    main()
