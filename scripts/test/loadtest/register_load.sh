#!/usr/bin/env bash
# 批量注册测试分机（sipsak），用于制造"在线用户数"和 REGISTER 压力
# 用法：register_load.sh [起始号] [数量] [密码] [Asterisk地址] [注册有效期秒]
set -uo pipefail

BASE=${1:-9000}
N=${2:-200}
PASS=${3:?usage: register_load.sh <host> <user> <password>}
HOST=${4:-192.168.20.88}
EXP=${5:-3600}

ok=0
fail=0
t0=$(date +%s)
for i in $(seq 0 $((N - 1))); do
  e=$((BASE + i))
  if sipsak -U -u "$e" -x "$EXP" -s "sip:$e@$HOST" -a "$PASS" >/dev/null 2>&1; then
    ok=$((ok + 1))
  else
    fail=$((fail + 1))
    echo "reg fail: $e"
  fi
done
t1=$(date +%s)

echo "== 注册结果 =="
echo "registered=$ok failed=$fail elapsed=$((t1 - t0))s"
echo "asterisk contacts: $(docker exec asterisk asterisk -rx 'pjsip show contacts' 2>/dev/null | grep -c 'Contact:')"
echo "asterisk endpoints in use: $(docker exec asterisk asterisk -rx 'pjsip show endpoints' 2>/dev/null | grep -c 'Available')"
