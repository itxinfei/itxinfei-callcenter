#!/usr/bin/env bash
# =============================================================================
# 补传 Asterisk 未上传的通话录音
#
# 背景：Asterisk 用 MixMonitor 录音，落盘在 voice-root-dir（默认 /data）。
#       录音结束（或按 MixMonitor 的 command 参数）回调后端 /record/upload，
#       后端把文件存进文件服务后，把 call_info.file_id 从 MixMonitor 的
#       objectId 占位换成真实文件 ID。
#       后端不在线 / 地址不通的那段时间，录音只留在容器 /data 里，
#       call_info.file_id 一直是 objectId 占位 —— 这就是「录音列有值但点开没声音」。
#
# 本脚本：扫 /data 下的 wav，按文件名还原 recordId，POST 到后端补传。
#         后端 saveFile 是按 recordId 匹配 call_info.file_id 再回写，幂等；
#         已经补过的用本地 marker 跳过，不重复上传。
#
# 用法：
#   bash reupload-record.sh                          # 全量补传
#   bash reupload-record.sh --dry-run                # 只看要传多少个
#   bash reupload-record.sh --limit 5                # 只传 5 个，验证链路
#   BACKEND=http://192.168.20.88:9999 bash reupload-record.sh
#
# 环境变量：
#   BACKEND   后端地址，默认 http://192.168.20.1:9999
#             host 取 asterisk.media.stream.host（本机 VMware VMnet8 地址，Asterisk 容器可直达）
#             port 取 server.port（不是 stream.port，上传地址由 RecordUtil 用 jpowerProperties.getPort() 拼）
#   CONTAINER Asterisk 容器名，默认 asterisk
#   DIR       容器内录音目录，默认 /data
#   STATE     已传记录目录，默认 /var/lib/xfhj-record
#   PATH_PREFIX 后端 context-path，默认 /xfhj-aster
# =============================================================================
set -uo pipefail

BACKEND="${BACKEND:-http://192.168.20.1:9999}"
CONTAINER="${CONTAINER:-asterisk}"
DIR="${DIR:-/data}"
STATE="${STATE:-/var/lib/xfhj-record}"
PATH_PREFIX="${PATH_PREFIX:-/xfhj-aster}"
UPLOAD_URL="${BACKEND}${PATH_PREFIX}/record/upload"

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

# 先确认后端可达，不通就直接退出，别把上千个文件白跑一遍（--dry-run 不做真实上传，跳过检查）
if [ "$DRY_RUN" != "1" ]; then
  code=$(curl -s -m 5 -o /dev/null -w '%{http_code}' -X POST "$UPLOAD_URL" 2>/dev/null || echo 000)
  if [ "$code" = "000" ]; then
    say "后端不可达：$UPLOAD_URL（先确认服务是否启动、地址从本机是否可访问）"
    exit 1
  fi
fi

total=0; sent=0; skipped=0; failed=0
for path in $(docker exec "$CONTAINER" sh -c "ls -1 $DIR/*.wav 2>/dev/null"); do
  total=$((total+1))
  name=$(basename "$path" .wav)
  case "$name" in
    file*) rid="${name#file}" ;;
    *)     rid="$name" ;;
  esac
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

  http=$(docker exec "$CONTAINER" cat "$path" \
    | curl -sS -m 120 -X POST \
        -F "recordId=$rid" \
        -F "file=@-;filename=$rid.wav" \
        -o /tmp/xfhj-upload.body -w '%{http_code}' \
        "$UPLOAD_URL" 2>>"$LOG" || echo 000)

  if [ "$http" = "200" ]; then
    echo "$(date '+%F %T')" > "$marker"
    sent=$((sent+1))
    say "已补传：$rid"
  else
    failed=$((failed+1))
    say "补传失败($http)：$path -> $rid，$(head -c 200 /tmp/xfhj-upload.body 2>/dev/null)"
  fi

  [ "$LIMIT" -gt 0 ] && [ "$sent" -ge "$LIMIT" ] && break
done

say "完成：共 $total 个，补传 $sent，跳过 $skipped，失败 $failed"
[ "$failed" -gt 0 ] && exit 3
exit 0
