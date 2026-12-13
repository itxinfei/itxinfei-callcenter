#!/usr/bin/env bash
# 88 环境自检：模拟压测工具链是否齐备
# 注意：baresip 的 -v 会进入交互控制台并挂起，只检查是否存在
echo "== 工具路径 =="
for t in sipsak sngrep tcpdump sipp baresip; do
  p=$(command -v "$t")
  echo "$t -> ${p:-NOT FOUND}"
done

echo "== 版本 =="
sipp -v 2>&1 | grep -i 'SIPp v' | head -1
dpkg-query -W -f='sipsak ${Version}\nsngrep ${Version}\ntcpdump ${Version}\nbaresip ${Version}\n' sipsak sngrep tcpdump baresip 2>/dev/null

echo "== python =="
python3 -V
python3 - <<'PY'
mods = ["websockets", "requests", "aiohttp"]
for m in mods:
    try:
        mod = __import__(m)
        print("%s: %s" % (m, getattr(mod, "__version__", "ok")))
    except Exception:
        print("%s: missing" % m)
PY

echo "== 容器 =="
docker ps --format '{{.Names}}' | grep -Ei 'asterisk|mysql|redis|nacos' | head -8

echo "== 端口 =="
ss -lnt 2>/dev/null | grep -E ':(5038|5060|8091|4573)' | head -8
