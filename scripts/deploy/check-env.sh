#!/bin/bash
# =============================================================================
# 88 测试环境自检：容器、端口、对象存储、录音回写链路
# 用途：机器重启后先跑一遍，别等业务报错了才发现某个容器没起来。
# 用法： bash check-env.sh
#        BACKEND=http://192.168.20.180:9999 bash check-env.sh   # 顺带验后端可达（默认即开发机）
#        MYSQL_ROOT_PASSWORD=xxx bash check-env.sh             # 顺带查录音占位（缺则跳过该项）
# =============================================================================
set -uo pipefail
BACKEND="${BACKEND:-http://192.168.20.180:9999}"
# 对象存储实际容器名是 rustfs（不是 minio）；旧名单会恒报一项 FAIL
CORE_CONTAINERS="mysql redis nacos rustfs asterisk seata seata-namingserver"
FAIL=0

ok()   { printf '  OK   %s\n' "$*"; }
bad()  { printf '  FAIL %s\n' "$*"; FAIL=$((FAIL+1)); }

echo "== 容器 =="
for c in $CORE_CONTAINERS; do
  st=$(docker inspect -f '{{.State.Status}}' "$c" 2>/dev/null || echo missing)
  rt=$(docker inspect -f '{{.HostConfig.RestartPolicy.Name}}' "$c" 2>/dev/null || echo -)
  case "$st" in
    running|healthy) ok "$c ($st, restart=$rt)" ;;
    *) bad "$c 状态 $st，restart=$rt" ;;
  esac
done

echo "== 宿主端口 =="
for p in 3306 6379 8848 9000 5038; do
  if ss -lnt 2>/dev/null | grep -q ":$p "; then ok "port $p listen"; else bad "port $p 未监听"; fi
done

echo "== 对象存储 =="
code=$(curl -s -m 4 -o /dev/null -w '%{http_code}' http://127.0.0.1:9000/minio/health/live 2>/dev/null || echo 000)
[ "$code" = "200" ] && ok "RUSTFS health 200" || bad "RUSTFS health=$code"

echo "== Asterisk 容器到后端 =="
code=$(docker exec asterisk curl -s -m 5 -o /dev/null -w '%{http_code}' \
        -X POST "$BACKEND/itxinfei-callcenter-aster/record/upload" 2>/dev/null || echo 000)
[ "$code" = "200" ] && ok "容器 -> $BACKEND 200" || bad "容器 -> $BACKEND 返回 $code"

echo "== 录音与回写 =="
wav=$(docker exec asterisk sh -c 'ls -1 /data/*.wav 2>/dev/null | wc -l')
echo "  INFO /data wav 数: $wav（仅 /data 根，不含 /data/file 已回传目录）"
if [ -z "${MYSQL_ROOT_PASSWORD:-}" ]; then
  echo "  INFO 未提供 MYSQL_ROOT_PASSWORD，跳过 call_info 占位检查"
else
  docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" itxinfei_callcenter --default-character-set=utf8mb4 -t -e "
select
  sum(file_id is null or file_id='') as empty_cnt,
  sum(file_id regexp '^[0-9]{15,}\$') as numeric_id,
  sum(file_id regexp '^[0-9a-f]{24}\$') as object_placeholder
from call_info;" 2>/dev/null | grep -v Warning
  ph=$(docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" itxinfei_callcenter -N -B -e \
    "select count(*) from call_info where file_id regexp '^[0-9a-f]{24}\$'" 2>/dev/null)
  [ "${ph:-0}" -gt 0 ] && bad "有 $ph 条录音仍是 objectId 占位，跑 DB_ONLY=1 reupload-record.sh" \
                       || ok "无 objectId 占位"
fi

echo "== 结果 =="
[ "$FAIL" = 0 ] && echo "全部通过" || echo "有 $FAIL 项失败"
# 恒 exit 0 会让调用方（人工/CI）无法感知失败，按结果返回
[ "$FAIL" = 0 ]
exit $?
