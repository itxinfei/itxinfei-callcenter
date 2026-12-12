#!/bin/bash
# =============================================================================
# 清理 Asterisk 录音目录里没有通话记录的孤儿录音
#
# 保留原则（宁可留、不可错删）：
#   1. call_info 里仍是 objectId 占位、等着补传的 —— 这些补完就进对象存储
#   2. 最近 KEEP_MIN 分钟内改过的 —— 防误删正在录制/刚落盘的文件
# 其余一律删除，删前把文件名+大小+时间清单留在宿主 ~ 下便于追溯。
#
# 用法：
#   bash clean-orphan-wav.sh --dry     # 只统计，不删
#   bash clean-orphan-wav.sh           # 真删
#   KEEP_MIN=2880 bash clean-orphan-wav.sh   # 保留最近 48 小时
# =============================================================================
set -uo pipefail
CONTAINER="${CONTAINER:-asterisk}"
DIR="${DIR:-/data}"
KEEP_MIN="${KEEP_MIN:-1440}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PWD="${MYSQL_PWD:?need MYSQL_PWD}"
DB_NAME="${DB_NAME:-itxinfei_callcenter}"
DB_CONTAINER="${DB_CONTAINER:-mysql}"
STAMP=$(date +%Y%m%d-%H%M%S)
MANIFEST="$HOME/itxinfei-callcenter-wav-removed-$STAMP.txt"
LIST_HOST="/tmp/itxinfei-callcenter-wav-del-$STAMP.txt"
LIST_CTR="/tmp/itxinfei-callcenter-wav-del-list.txt"

echo "== 删前 =="
docker exec "$CONTAINER" sh -c "ls -1 $DIR/*.wav 2>/dev/null | wc -l"
docker exec "$CONTAINER" sh -c "du -sh $DIR 2>/dev/null | tail -1"

# 待补传的 recordId（库里还是 24 位十六进制占位的）
docker exec -i "$DB_CONTAINER" /usr/bin/mysql -u"$MYSQL_USER" -p"$MYSQL_PWD" "$DB_NAME" -N -B \
  --default-character-set=utf8mb4 \
  -e "select distinct file_id from call_info where file_id regexp '^[0-9a-f]{24}\$'" 2>/dev/null \
  | tr -d '\r' | grep -E '^[0-9a-f]{24}$' | sort -u > /tmp/itxinfei-callcenter-keep-rids.txt
echo "库里待补传: $(wc -l < /tmp/itxinfei-callcenter-keep-rids.txt) 个"

# 清单
docker exec "$CONTAINER" sh -c "cd $DIR && ls -l --time-style=long-iso *.wav 2>/dev/null" > "$MANIFEST"

# 生成待删清单：只处理「早于 KEEP_MIN 分钟」的文件，再剔除库里待补传的
: > "$LIST_HOST"
docker exec "$CONTAINER" find "$DIR" -maxdepth 1 -type f -name '*.wav' -mmin +"$KEEP_MIN" 2>/dev/null \
  | while read -r path; do
    [ -z "$path" ] && continue
    f=$(basename "$path")
    name="${f%.wav}"
    rid="${name#file}"
    # 保留 1：库里待补传
    if grep -qx "$rid" /tmp/itxinfei-callcenter-keep-rids.txt; then
      continue
    fi
    echo "$f" >> "$LIST_HOST"
  done

echo "待删: $(wc -l < "$LIST_HOST") 个（保留库里待补传 + 最近 ${KEEP_MIN} 分钟）"
head -3 "$LIST_HOST"

if [ "${1:-}" = "--dry" ]; then
  echo "== dry-run，未删除 =="
  exit 0
fi

docker cp "$LIST_HOST" "$CONTAINER:$LIST_CTR" >/dev/null
docker exec "$CONTAINER" sh -c "cd $DIR && cat $LIST_CTR | xargs -r -n 100 rm -f"

echo "== 删后 =="
docker exec "$CONTAINER" sh -c "ls -1 $DIR/*.wav 2>/dev/null | wc -l"
docker exec "$CONTAINER" sh -c "du -sh $DIR 2>/dev/null | tail -1"
echo "清单 -> $MANIFEST"
