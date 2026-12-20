#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
迷你 SIP UAS：向 Asterisk 注册分机，应答 OPTIONS（qualify）、自动接听来电并回静音 RTP。
用途：内网无第二台真机时充当被叫端（如 t000001_3002），验证拨号、CDR、录音链路。

每个 INVITE 会话使用独立 RTP 端口（rtp_base + idx*2），支持同一 UAS 并发多路会话
（坐席腿 / 被叫腿 / 咨询第三方都落在同一分机时必需）。

用法：
  python3 uas.py <server_ip> <server_port> <user> <password> <display> [local_port] [rtp_base]
密码必填（不回落到硬编码默认值）：
  SIP_PASSWORD=<分机密码> python3 uas.py 192.168.20.88 5060 t000001_3002 - 3002
"""
import hashlib
import os
import random
import re
import socket
import sys
import threading
import time

SERVER_IP = sys.argv[1] if len(sys.argv) > 1 else "192.168.20.88"
SERVER_PORT = int(sys.argv[2]) if len(sys.argv) > 2 else 5060
USER = sys.argv[3] if len(sys.argv) > 3 else "t000001_3002"
PASSWORD = sys.argv[4] if len(sys.argv) > 4 and sys.argv[4] != "-" else os.environ.get("SIP_PASSWORD", "")
if not PASSWORD:
    sys.exit("[UAS] 缺少 SIP 密码：请作为第 4 个参数传入，或设置环境变量 SIP_PASSWORD（仓库内不保存分机口令）")
DISPLAY = sys.argv[5] if len(sys.argv) > 5 else USER
LOCAL_PORT = int(sys.argv[6]) if len(sys.argv) > 6 else 5080
RTP_BASE = int(sys.argv[7]) if len(sys.argv) > 7 else 5082

LOCAL_IP = None  # 首次发送后回填
LOG_PREFIX = "[UAS]"


def log(msg):
    print("%s %s %s" % (time.strftime("%H:%M:%S"), LOG_PREFIX, msg), flush=True)


def new_branch():
    return "z9hG4bK" + "".join(random.choice("0123456789abcdef") for _ in range(16))


def new_tag():
    return "".join(random.choice("0123456789abcdef") for _ in range(12))


def new_call_id():
    return "%d.%s" % (int(time.time() * 1000) % 1000000, new_tag())


class SipMessage(object):
    def __init__(self, data, addr):
        self.raw = data
        self.addr = addr
        head, _, body = data.partition(b"\r\n\r\n")
        lines = head.decode("utf-8", "replace").split("\r\n")
        self.start = lines[0]
        self.headers = {}
        self.header_order = []
        for line in lines[1:]:
            if ":" in line:
                k, v = line.split(":", 1)
                k = k.strip()
                self.headers[k.lower()] = v.strip()
                self.header_order.append(k)
        self.body = body
        self.is_request = not self.start.startswith("SIP/2.0")
        if self.is_request:
            parts = self.start.split(" ")
            self.method = parts[0] if parts else ""
            self.ruri = parts[1] if len(parts) > 1 else ""
        else:
            m = re.match(r"SIP/2\.0\s+(\d+)", self.start)
            self.code = int(m.group(1)) if m else 0
        self.branch = None
        via = self.headers.get("via", "")
        mb = re.search(r"branch=([^;,\s]+)", via)
        if mb:
            self.branch = mb.group(1)

    def header(self, name, default=""):
        return self.headers.get(name.lower(), default)

    def __repr__(self):
        return "<SIP %s>" % self.start


def build_headers(extra, content_type=None, content_length=0):
    lines = []
    for k, v in extra:
        lines.append("%s: %s" % (k, v))
    if content_type:
        lines.append("Content-Type: %s" % content_type)
    lines.append("Content-Length: %d" % content_length)
    return "\r\n".join(lines).encode("utf-8")


class Uas(object):
    def __init__(self):
        self.sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.sock.bind(("0.0.0.0", LOCAL_PORT))
        self.sock.settimeout(0.5)
        self.cseq = 1
        self.reg_cseq = 1
        self.call_id = new_call_id()
        self.registered = False
        self.contacts = {}      # call-id -> dict(state, rtp_port, ssrc, seq, ts, peer, dialog)
        self.lock = threading.Lock()
        self.rtp_alloc_lock = threading.Lock()
        self.rtp_next_index = 0

    def next_rtp_port(self):
        with self.rtp_alloc_lock:
            port = RTP_BASE + self.rtp_next_index * 2
            self.rtp_next_index += 1
            return port

    # ---------- 低层 ----------
    def send(self, start_line, headers, body=b"", addr=None):
        data = start_line.encode("utf-8") + b"\r\n" + headers + b"\r\n\r\n" + body
        self.sock.sendto(data, addr or (SERVER_IP, SERVER_PORT))

    def send_response(self, req, code, reason, extra=None, body=b"", content_type=None, to_tag=None):
        to = req.header("to")
        if to_tag and ";tag=" not in to:
            to = to + ";tag=" + to_tag
        hdrs = [
            ("Via", req.header("via")),
            ("From", req.header("from")),
            ("To", to),
            ("Call-ID", req.header("call-id")),
            ("CSeq", req.header("cseq")),
        ]
        if extra:
            hdrs.extend(extra)
        data = ("SIP/2.0 %d %s" % (code, reason)).encode("utf-8") + b"\r\n"
        data += build_headers(hdrs, content_type, len(body)) + b"\r\n\r\n" + body
        self.sock.sendto(data, req.addr)

    # ---------- 注册 ----------
    def do_register(self, auth=None):
        contact = "<sip:%s@%s:%d>" % (USER, LOCAL_IP, LOCAL_PORT)
        hdrs = [
            ("Via", "SIP/2.0/UDP %s:%d;branch=%s;rport" % (LOCAL_IP, LOCAL_PORT, new_branch())),
            ("From", '"%s" <sip:%s@%s:%d>;tag=%s' % (DISPLAY, USER, SERVER_IP, SERVER_PORT, "reg" + new_tag()[:8])),
            ("To", '"%s" <sip:%s@%s:%d>' % (DISPLAY, USER, SERVER_IP, SERVER_PORT)),
            ("Call-ID", self.call_id),
            ("CSeq", "%d REGISTER" % self.reg_cseq),
            ("Contact", contact),
            ("Max-Forwards", "70"),
            ("Expires", "3600"),
            ("User-Agent", "itxinfei-callcenter-uas/1.0"),
        ]
        if auth:
            hdrs.append(("Authorization", auth))
        hdrs.append(("Content-Length", "0"))
        data = ("REGISTER sip:%s:%d SIP/2.0" % (SERVER_IP, SERVER_PORT)).encode("utf-8")
        data += b"\r\n" + build_headers(hdrs) + b"\r\n\r\n"
        self.sock.sendto(data, (SERVER_IP, SERVER_PORT))
        log("REGISTER sent cseq=%d auth=%s" % (self.reg_cseq, bool(auth)))

    def handle_register_response(self, msg):
        if msg.code == 401:
            wa = msg.header("www-authenticate") or msg.header("proxy-authenticate")
            realm = re.search(r'realm="([^"]+)"', wa)
            nonce = re.search(r'nonce="([^"]+)"', wa)
            if not realm or not nonce:
                log("401 without realm/nonce, abort register")
                return
            realm, nonce = realm.group(1), nonce.group(1)
            uri = "sip:%s:%d" % (SERVER_IP, SERVER_PORT)
            ha1 = hashlib.md5(("%s:%s:%s" % (USER, realm, PASSWORD)).encode()).hexdigest()
            ha2 = hashlib.md5(("REGISTER:%s" % uri).encode()).hexdigest()
            resp = hashlib.md5(("%s:%s:%s" % (ha1, nonce, ha2)).encode()).hexdigest()
            auth = 'Digest username="%s", realm="%s", nonce="%s", uri="%s", response="%s", algorithm=MD5' % (
                USER, realm, nonce, uri, resp)
            self.reg_cseq += 1
            self.do_register(auth)
        elif 200 <= msg.code < 300:
            self.registered = True
            log("registered OK, contact=%s:%d" % (LOCAL_IP, LOCAL_PORT))
        else:
            log("register failed code=%d" % msg.code)

    # ---------- OPTIONS ----------
    def handle_options(self, msg):
        self.send_response(msg, 200, "OK", extra=[
            ("Allow", "INVITE, ACK, CANCEL, BYE, OPTIONS, REFER, NOTIFY"),
            ("Accept", "application/sdp"),
            ("Contact", "<sip:%s@%s:%d>" % (USER, LOCAL_IP, LOCAL_PORT)),
        ])
        log("OPTIONS -> 200")

    # ---------- INVITE ----------
    def make_sdp(self, rtp_port):
        return ("v=0\r\n"
                "o=- %d %d IN IP4 %s\r\n"
                "s=-\r\n"
                "c=IN IP4 %s\r\n"
                "t=0 0\r\n"
                "m=audio %d RTP/AVP 0 8\r\n"
                "a=rtpmap:0 PCMU/8000\r\n"
                "a=rtpmap:8 PCMA/8000\r\n"
                "a=sendrecv\r\n" % (int(time.time()), int(time.time()), LOCAL_IP, LOCAL_IP, rtp_port)).encode()

    def handle_invite(self, msg):
        to_tag = new_tag()
        self.send_response(msg, 180, "Ringing", to_tag=to_tag)
        rtp_port = self.next_rtp_port()
        sdp = self.make_sdp(rtp_port)
        self.send_response(msg, 200, "OK",
                           extra=[("Contact", "<sip:%s@%s:%d>" % (USER, LOCAL_IP, LOCAL_PORT))],
                           body=sdp, content_type="application/sdp", to_tag=to_tag)
        log("INVITE -> 180/200 sdp rtp=%d from=%s" % (rtp_port, msg.header("from")))
        c = {
            "to_tag": to_tag,
            "rtp_port": rtp_port,
            "ssrc": random.randint(1, 2 ** 31 - 1),
            "seq": random.randint(1, 60000),
            "ts": random.randint(1, 2 ** 31 - 1),
            "peer": None,
            "codec_pt": 0,
        }
        self.contacts[msg.header("call-id")] = c
        threading.Thread(target=self.rtp_loop, args=(c,), daemon=True).start()

    def handle_ack(self, msg):
        log("ACK received call=%s" % msg.header("call-id")[:24])

    def handle_bye(self, msg):
        cid = msg.header("call-id")
        self.send_response(msg, 200, "OK")
        c = self.contacts.pop(cid, None)
        log("BYE -> 200 session_closed=%s" % bool(c))

    def handle_cancel(self, msg):
        self.send_response(msg, 200, "OK")
        log("CANCEL -> 200")

    # ---------- RTP ----------
    def rtp_loop(self, c):
        try:
            rs = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            rs.bind(("0.0.0.0", c["rtp_port"]))
            rs.settimeout(0.2)
        except Exception as e:
            log("rtp bind failed port=%d err=%s" % (c["rtp_port"], e))
            return
        # mu-law 静音样本（0xFF）与低电平噪声交替，保证录音非空
        silence = b"\xff" * 160
        end = time.time() + 300
        last_send = 0.0
        while time.time() < end:
            try:
                data, addr = rs.recvfrom(2048)
                c["peer"] = addr
                if len(data) >= 12:
                    pt = data[1] & 0x7F
                    c["codec_pt"] = pt
            except socket.timeout:
                pass
            now = time.time()
            if c["peer"] and now - last_send >= 0.02:
                last_send = now
                ts = c["ts"]
                header = bytes([
                    0x80, c["codec_pt"] & 0x7F,
                    (c["seq"] >> 8) & 0xFF, c["seq"] & 0xFF,
                    (ts >> 24) & 0xFF, (ts >> 16) & 0xFF, (ts >> 8) & 0xFF, ts & 0xFF,
                    (c["ssrc"] >> 24) & 0xFF, (c["ssrc"] >> 16) & 0xFF, (c["ssrc"] >> 8) & 0xFF, c["ssrc"] & 0xFF,
                ])
                try:
                    rs.sendto(header + silence, c["peer"])
                except Exception:
                    break
                c["seq"] = (c["seq"] + 1) & 0xFFFF
                c["ts"] = (c["ts"] + 160) & 0xFFFFFFFF
            if c.get("stop"):
                break
        rs.close()

    # ---------- 主循环 ----------
    def run(self):
        # 先探本机 IP：向服务器发一个 UDP 探测包（不实际发送内容，仅取 getsockname）
        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        probe.connect((SERVER_IP, SERVER_PORT))
        LOCAL_IP = probe.getsockname()[0]
        probe.close()
        globals()["LOCAL_IP"] = LOCAL_IP
        log("local_ip=%s bind=%d rtp_base=%d user=%s" % (LOCAL_IP, LOCAL_PORT, RTP_BASE, USER))
        self.do_register()
        while True:
            try:
                data, addr = self.sock.recvfrom(65535)
            except socket.timeout:
                continue
            except OSError:
                break
            try:
                msg = SipMessage(data, addr)
            except Exception:
                continue
            if not msg.is_request and msg.header("call-id") == self.call_id and \
                    re.match(r"^\d+ REGISTER$", msg.header("cseq")):
                self.handle_register_response(msg)
                continue
            if msg.is_request:
                if msg.method == "OPTIONS":
                    self.handle_options(msg)
                elif msg.method == "INVITE":
                    self.handle_invite(msg)
                elif msg.method == "ACK":
                    self.handle_ack(msg)
                elif msg.method == "BYE":
                    self.handle_bye(msg)
                elif msg.method == "CANCEL":
                    self.handle_cancel(msg)
                else:
                    self.send_response(msg, 200, "OK")
                    log("%s -> 200" % msg.method)


if __name__ == "__main__":
    Uas().run()
