#!/usr/bin/env bash
# =============================================================================
# 补传 Asterisk 未上传的通话录音
#
# 背景：Asterisk 用 MixMonitor 录音，落盘在 voice-root-dir（默认 /data）。
#       录音结束后回调后端 /record/upload，后端存进对象存储（RUSTFS），
#       再把 call_info.file_id 从 MixMonitor 的 objectId 占位换成真实文件 ID。
#       后端或对象存储不在线的那段时间，录音只留在容器 /data 里，
#       call_info.file_id 一直是 objectId 占位 —— CDR 点播放就播不出来。
#       注意：上传接口 HTTP 码恒 200，成败看响应体 {"code":200,"status":true}；
#       code:500 一般是后端连不上对象存储（RUSTFS 9000）。
#
# 两种跑法：
#   DB_ONLY=1（推荐）：只补 call_info 里还留着 objectId 占位的，不传无主录音
#   默认全量：扫 /data 下所有 wav
#
# 用法：
#   DB_ONLY=1 bash reupload-record.sh              # 只补库里有占位的（推荐）
#   DB_ONLY=1 bash reupload-record.sh --dry-run    # 先看要补几个
#   DB_ONLY=1 bash reupload-record.sh --limit 5    # 只补 5 个验链路
#   bash reupload-record.sh                        # 全量扫 /data
#   BACKEND=http://192.168.20.88:9010 bash reupload-record.sh
#
# 环境变量：
#   BACKEND      后端地址，默认 http://192.168.20.1:9010
#                host 取 asterisk.media.stream.host（本机 VMware VMnet8 地址，容器可直达）
#                port 取 server.port，不是 stream.port
#   CONTAINER    Asterisk 容器名，默认 asterisk
#   DIR          容器内录音目录，默认 /data
#   STATE        已传记录目录，默认 /var/lib/itxinfei-callcenter-record
#   PATH_PREFIX  后端 context-path，默认 /itxinfei-callcenter-aster
#   DB_ONLY      1 = 只补库里有占位的
#   MYSQL_USER/MYSQL_PWD/DB_NAME/DB_CONTAINER  库连接（MYSQL_PWD 无默认，必填）；容器 mysql
#   RECORD_FAIL_REPORT_URL  失败计数上报地址，默认 ${BACKEND}${PATH_PREFIX}/record/internal/mark-fail；
#                           置空则不上报。来源需在 asterisk.record.allow-ips 内；
#                           后端配了 asterisk.record.token 时还要带 RECORD_TOKEN
#   RECORD_TOKEN 与后端 asterisk.record.token 一致时才带 X-Record-Token；留空则不带
# =============================================================================
set -uo pipefail

BACKEND="${BACKEND:-http://192.168.20.1:9010}"
CONTAINER="${CONTAINER:-asterisk}"
DIR="${DIR:-/data}"
STATE="${STATE:-/var/lib/itxinfei-callcenter-record}"
PATH_PREFIX="${PATH_PREFIX:-/itxinfei-callcenter-aster}"
DB_ONLY="${DB_ONLY:-0}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PWD="${MYSQL_PWD:?need MYSQL_PWD}"
DB_NAME="${DB_NAME:-itxinfei_callcenter}"
DB_CONTAINER="${DB_CONTAINER:-mysql}"
UPLOAD_URL="${BACKEND}${PATH_PREFIX}/record/upload"
# 失败计数上报：置空即关闭。地址与令牌口径见文件头说明
# 注意用 ${VAR-默认}（不带冒号）：带冒号的 :- 会把「显式置空」当成未设而回退默认地址，
# 那样 RECORD_FAIL_REPORT_URL= 就关不掉上报，与本文件头「置空则不上报」的承诺不符。
REPORT_URL="${RECORD_FAIL_REPORT_URL-${BACKEND}${PATH_PREFIX}/record/internal/mark-fail}"
REPORT_TOKEN="${RECORD_TOKEN:-}"

report_fail() {
  [ -z "$REPORT_URL" ] && return 0
  if [ -n "$REPORT_TOKEN" ]; then
    curl -sS -m 10 -o /dev/null -X POST --data-urlencode "reason=REUPLOAD_FAILED" \
      -H "X-Record-Token: $REPORT_TOKEN" "$REPORT_URL" 2>>"$LOG" || true
  else
    curl -sS -m 10 -o /dev/null -X POST --data-urlencode "reason=REUPLOAD_FAILED" \
      "$REPORT_URL" 2>>"$LOG" || true
  fi
}

DRY_RUN=0
LIMIT=0
while [ $# -gt 0 ]; do
  case "$1" in
    --dry-run) DRY_RUN=1 ;;
    --limit) LIMIT="${2:-0}"; shift ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
  shift
done

mkdir -p "$STATE" 2>/dev/null || true
LOG="$STATE/reupload.log"
say() { echo "[$(date '+%F %T')] $*" | tee -a "$LOG"; }

# 口径自报：失败率指标 record_upload_fail_rate 的分母是「进过上传口的量」，
# 补传失败只有在配了 RECORD_FAIL_REPORT_URL 上报时才计入；没配就只反映实时回传失败。
# 这里打印出来，避免现场把「补传失败」误读成已被指标覆盖。
if [ -z "$REPORT_URL" ]; then
  say "失败计数上报：未开启（RECORD_FAIL_REPORT_URL 置空）——本次补传失败不计入 record_upload_fail_rate"
else
  say "失败计数上报：$REPORT_URL（补传失败计入 record_upload_fail_rate）"
fi

# 先确认后端可达，不通就直接退出，别把上千个文件白跑一遍（--dry-run 跳过检查）
if [ "$DRY_RUN" != "1" ]; then
  code=$(curl -s -m 5 -o /dev/null -w '%{http_code}' -X POST "$UPLOAD_URL" 2>/dev/null || echo 000)
  if [ "$code" = "000" ]; then
    say "后端不可达：$UPLOAD_URL（先确认服务是否启动、地址从本机是否可访问）"
    exit 1
  fi
fi

LIST="/tmp/itxinfei-callcenter-reupload-list.$$"
RIDS="/tmp/itxinfei-callcenter-reupload-rids.$$"
trap 'rm -f "$LIST" "$RIDS"' EXIT
: > "$LIST"

if [ "$DB_ONLY" = "1" ]; then
  # 只取库里仍是 objectId 占位的（24 位十六进制），这些才是"有通话、缺录音"
  docker exec -i "$DB_CONTAINER" /usr/bin/mysql -u"$MYSQL_USER" -p"$MYSQL_PWD" "$DB_NAME" -N -B \
    --default-character-set=utf8mb4 \
    -e "select distinct file_id from call_info where file_id regexp '^[0-9a-f]{24}\$'" 2>/dev/null \
    | tr -d '\r' | grep -E '^[0-9a-f]{24}$' | sort -u > "$RIDS"
  while read -r rid; do
    [ -z "$rid" ] && continue
    if docker exec "$CONTAINER" test -f "$DIR/file${rid}.wav" 2>/dev/null; then
      echo "$DIR/file${rid}.wav|$rid" >> "$LIST"
    else
      say "库里占位但容器内已无文件（历史录音已丢）：$rid"
    fi
  done < "$RIDS"
else
  for path in $(docker exec "$CONTAINER" sh -c "ls -1 $DIR/*.wav 2>/dev/null"); do
    name=$(basename "$path" .wav)
    case "$name" in
      file*) rid="${name#file}" ;;
      *)     rid="$name" ;;
    esac
    echo "$path|$rid" >> "$LIST"
  done
fi

total=0; sent=0; skipped=0; failed=0
while IFS='|' read -r path rid; do
  [ -z "${rid:-}" ] && continue
  total=$((total+1))
  marker="$STATE/$rid"

  if [ -f "$marker" ]; then
    skipped=$((skipped+1))
    continue
  fi

  if [ "$DRY_RUN" = "1" ]; then
    say "待补传：$path -> recordId=$rid"
    [ "$LIMIT" -gt 0 ] && [ "$total" -ge "$LIMIT" ] && break
    continue
  fi

  # 上传接口 HTTP 恒 200，成败看响应体 code
  resp=$(docker exec "$CONTAINER" cat "$path" \
    | curl -sS -m 120 -X POST \
        -F "recordId=$rid" \
        -F "file=@-;filename=$rid.wav" \
        -w '\n%{http_code}' \
        "$UPLOAD_URL" 2>>"$LOG" || printf '\n000')
  http=$(printf '%s' "$resp" | tail -1)
  body=$(printf '%s' "$resp" | sed '$d')

  if [ "$http" = "200" ] && printf '%s' "$body" | grep -q '"code" *: *200'; then
    echo "$(date '+%F %T')" > "$marker"
    sent=$((sent+1))
    say "已补传：$rid"
  else
    failed=$((failed+1))
    say "补传失败(http=$http)：$path -> $rid，$(printf '%s' "$body" | head -c 200)"
    report_fail
  fi

  [ "$LIMIT" -gt 0 ] && [ "$sent" -ge "$LIMIT" ] && break
done < "$LIST"

say "完成：共 $total 个，补传 $sent，跳过 $skipped，失败 $failed"
# exit 3 = 有补传失败；是否计入 record_upload_fail_rate 取决于上面的上报开关（见文件头 RECORD_FAIL_REPORT_URL）
[ "$failed" -gt 0 ] && exit 3
exit 0
