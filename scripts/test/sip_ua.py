"""极简 SIP UA：只做 REGISTER + 应答 INVITE + ACK/BYE，用来验证坐席分机链路。

场景：手上没有 MicroSIP 之类软电话，或者要在 CI/无人值守环境里验证
「分机能注册 → 坐席能签入 → 能接通 → 能挂断 → 状态机回到话后处理」。
它不处理 RTP，接通判定以 SIP 状态机（200 OK + ACK）为准。

用法（密码走参数，不要写进仓库）：
    python sip_ua.py --host 192.168.20.88 --local 192.168.10.146 \\
        --account 2002:<密码> --account 3001:<密码>

可选：
    --port     本地 SIP 端口（默认 5070）
    --expires  注册有效期秒数（默认 3600）
    --ring     应答前保持振铃的秒数（默认 0，模拟秒接）
    --quiet    不打印每个请求

退出方式：Ctrl+C，进程退出后 NAT 映射消失，contact 到期自动清掉。
"""
import argparse
import hashlib
import random
import re
import socket
import sys
import threading
import time

LOG_LOCK = threading.Lock()


def log(msg):
    with LOG_LOCK:
        print("%s %s" % (time.strftime("%H:%M:%S"), msg), flush=True)


def md5(text):
    return hashlib.md5(text.encode()).hexdigest()


class SipUa:
    def __init__(self, host, local_ip, port, expires=3600, ring=0, quiet=False):
        self.host = host
        self.local_ip = local_ip
        self.port = port
        self.expires = expires
        self.ring = ring
        self.quiet = quiet
        self.accounts = {}
        self.sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.sock.bind(("0.0.0.0", port))
        self.calls = {}

    # ---------------------------------------------------------------- REGISTER
    def register(self, user, password, expires=None):
        expires = self.expires if expires is None else expires
        uri = "sip:%s" % self.host
        callid = "%s-%d@%s" % (user, int(time.time()), self.local_ip)
        contact = "<sip:%s@%s:%d>" % (user, self.local_ip, self.port)

        def build(cseq, auth=None):
            lines = [
                "REGISTER %s SIP/2.0" % uri,
                "Via: SIP/2.0/UDP %s:%d;branch=z9hG4bKreg%d%d;rport"
                % (self.local_ip, self.port, cseq, random.randint(1, 9)),
                "Max-Forwards: 70",
                "From: <sip:%s@%s>;tag=reg%d" % (user, self.host, cseq),
                "To: <sip:%s@%s>" % (user, self.host),
                "Call-ID: %s" % callid,
                "CSeq: %d REGISTER" % cseq,
                "Contact: %s;expires=%d" % (contact, expires),
                "Expires: %d" % expires,
                "User-Agent: itxinfei-callcenter-sipua",
            ]
            if auth:
                lines.append("Authorization: " + auth)
            lines += ["Content-Length: 0", "", ""]
            return "\r\n".join(lines)

        self.sock.sendto(build(1).encode(), (self.host, 5060))
        reply = self.expect_response(5)
        if reply is None:
            log("[%s] 注册无响应，检查 host/端口/网络" % user)
            return False
        first = reply.split("\r\n")[0]
        if "200" in first:
            log("[%s] 注册成功 %s" % (user, first))
            self.accounts[user] = password
            return True
        challenge = re.search(r"WWW-Authenticate:\s*(.*)", reply, re.I)
        if not challenge:
            log("[%s] 注册失败 %s" % (user, first))
            return False
        auth = self.digest(user, password, challenge.group(1).strip(), "REGISTER", uri)
        self.sock.sendto(build(2, auth).encode(), (self.host, 5060))
        reply2 = self.expect_response(5)
        first2 = (reply2 or "").split("\r\n")[0]
        if reply2 and "200" in first2:
            log("[%s] 认证注册成功 %s" % (user, first2))
            self.accounts[user] = password
            return True
        log("[%s] 认证注册失败 %s" % (user, first2))
        return False

    def digest(self, user, password, header, method, uri):
        params = dict(re.findall(r'(\w+)="?([^",]+)"?', header))
        realm = params.get("realm", "asterisk")
        nonce = params.get("nonce", "")
        opaque = params.get("opaque", "")
        qop = "auth" if "auth" in params.get("qop", "") else ""
        nc = "00000001"
        cnonce = "%08x" % random.getrandbits(32)
        ha1 = md5("%s:%s:%s" % (user, realm, password))
        ha2 = md5("%s:%s" % (method, uri))
        if qop:
            response = md5("%s:%s:%s:%s:%s:%s" % (ha1, nonce, nc, cnonce, qop, ha2))
            return ('Digest username="%s", realm="%s", nonce="%s", uri="%s", response="%s", '
                    'algorithm=MD5, qop=%s, nc=%s, cnonce="%s", opaque="%s"'
                    % (user, realm, nonce, uri, response, qop, nc, cnonce, opaque))
        response = md5("%s:%s:%s" % (ha1, nonce, ha2))
        return ('Digest username="%s", realm="%s", nonce="%s", uri="%s", response="%s", '
                'algorithm=MD5, opaque="%s"' % (user, realm, nonce, uri, response, opaque))

    # ------------------------------------------------------------- 请求处理
    def expect_response(self, timeout):
        self.sock.settimeout(timeout)
        while True:
            try:
                data, addr = self.sock.recvfrom(8192)
            except socket.timeout:
                return None
            text = data.decode(errors="replace")
            if text.upper().startswith("SIP/2.0/"):
                return text
            self.handle_request(text, addr)

    def handle_request(self, text, addr):
        lines = text.split("\r\n")
        method = lines[0].split(" ")[0]
        headers = {}
        for line in lines[1:]:
            if ":" in line:
                key, value = line.split(":", 1)
                headers[key.strip().lower()] = value.strip()
        user_match = re.search(r"sip:([^@]+)@", headers.get("to", ""))
        user = user_match.group(1) if user_match else "?"
        if not self.quiet:
            log("[%s] %s" % (user, method))

        def reply(code, reason, extra=None, body=""):
            to = headers.get("to", "")
            if "tag=" not in to:
                to = "%s;tag=sipuatag" % to
            out = [
                "SIP/2.0 %d %s" % (code, reason),
                "Via: %s" % headers.get("via", ""),
                "From: %s" % headers.get("from", ""),
                "To: %s" % to,
                "Call-ID: %s" % headers.get("call-id", ""),
                "CSeq: %s" % headers.get("cseq", ""),
                "Contact: <sip:%s@%s:%d>" % (user, self.local_ip, self.port),
            ]
            if extra:
                out.append(extra)
            if body:
                out += ["Content-Type: application/sdp", "Content-Length: %d" % len(body), "", body, ""]
            else:
                out += ["Content-Length: 0", "", ""]
            self.sock.sendto("\r\n".join(out).encode(), addr)

        if method == "INVITE":
            reply(100, "Trying")
            reply(180, "Ringing")
            if self.ring:
                time.sleep(self.ring)
            sdp = ("v=0\r\no=- 1 1 IN IP4 %s\r\ns=itxinfei-callcenter\r\nc=IN IP4 %s\r\nt=0 0\r\n"
                   "m=audio %d RTP/AVP 0\r\na=rtpmap:0 PCMU/8000\r\n"
                   % (self.local_ip, self.local_ip, self.port + 2))
            reply(200, "OK", "Allow: INVITE, ACK, BYE, CANCEL, OPTIONS", sdp)
            self.calls[headers.get("call-id")] = headers
            log("[%s] 已应答，客户/对方可开始通话" % user)
        elif method == "ACK":
            log("[%s] 收到 ACK，通话成立" % user)
        elif method == "BYE":
            reply(200, "OK")
            self.calls.pop(headers.get("call-id"), None)
            log("[%s] 收到 BYE，通话结束" % user)
        elif method == "CANCEL":
            reply(200, "OK")
            self.calls.pop(headers.get("call-id"), None)
            log("[%s] 收到 CANCEL" % user)
        else:
            reply(200, "OK")

    def serve(self):
        self.sock.settimeout(1)
        last_refresh = time.time()
        while True:
            try:
                data, addr = self.sock.recvfrom(8192)
            except socket.timeout:
                if self.expires > 0 and time.time() - last_refresh > self.expires / 2:
                    for user, password in self.accounts.items():
                        self.register(user, password)
                    last_refresh = time.time()
                continue
            except KeyboardInterrupt:
                return
            text = data.decode(errors="replace")
            if text.upper().startswith("SIP/2.0/"):
                if "200" not in text.split("\r\n")[0] and not self.quiet:
                    log("响应 %s" % text.split("\r\n")[0])
            else:
                self.handle_request(text, addr)


def main():
    parser = argparse.ArgumentParser(description="极简 SIP UA：注册 + 接听 + 挂断")
    parser.add_argument("--host", default="192.168.20.88", help="Asterisk 地址")
    parser.add_argument("--local", default="", help="本机对外 IP，不填自动探测")
    parser.add_argument("--port", type=int, default=5070, help="本地 SIP 端口")
    parser.add_argument("--expires", type=int, default=3600, help="注册有效期")
    parser.add_argument("--ring", type=int, default=0, help="应答前振铃秒数")
    parser.add_argument("--quiet", action="store_true")
    parser.add_argument("--account", action="append", default=[], help="分机:密码，可多次")
    args = parser.parse_args()

    accounts = []
    for item in args.account:
        if ":" not in item:
            parser.error("--account 需要 分机:密码 格式")
        user, password = item.split(":", 1)
        accounts.append((user.strip(), password.strip()))
    if not accounts:
        parser.error("至少要给一个 --account")

    local_ip = args.local
    if not local_ip:
        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        probe.connect((args.host, 5060))
        local_ip = probe.getsockname()[0]
        probe.close()

    ua = SipUa(args.host, local_ip, args.port, args.expires, args.ring, args.quiet)
    log("本地地址 %s:%d，Asterisk %s" % (local_ip, args.port, args.host))
    for user, password in accounts:
        ua.register(user, password)
    log("进入监听（Ctrl+C 退出）；注册到期会按一半有效期自动续期")
    try:
        ua.serve()
    except KeyboardInterrupt:
        log("退出")


if __name__ == "__main__":
    main()
