#!/usr/bin/env bash
# 语音物料下发：从业务后端拉取启用语音清单，下载到 PBX 本地 /data/voice
#
# 用法（在 PBX 主机执行）：
#   bash sync-voice.sh                          # 默认 http://192.168.20.1:8080，跳过已存在文件
#   API=http://x.x.x.x:8080 bash sync-voice.sh  # 指定后端地址
#   FORCE=1 bash sync-voice.sh                  # 覆盖重下（换了音频文件后用）
#
# 为什么是拉取而不是后端推送：后端和 PBX 可能不在同一台机，让 PBX 主动拉，
# 后端换机器、加节点都不用改代码，只需要改这里的 API 地址。
#
# 注意：文件落地后再让 QueueProvisioner 重推队列，announce 才会指向存在的文件。

set -euo pipefail

API="${API:-http://192.168.20.1:8080}"
TARGET_DIR="${TARGET_DIR:-/data/voice}"
FORCE="${FORCE:-0}"

if ! command -v jq >/dev/null 2>&1; then
    echo "需要 jq，先装：apt-get install -y jq" >&2
    exit 1
fi

echo "拉取清单：${API}/voice/dispatch"
PLAN="$(curl -fsS "${API}/voice/dispatch")" || {
    echo "拉取清单失败，检查后端地址与网络" >&2
    exit 1
}

echo "$PLAN" | jq -r '.[] | @base64' | while read -r row; do
    item="$(echo "$row" | base64 -d)"
    name="$(echo "$item" | jq -r '.name // "未命名"')"
    url="$(echo "$item" | jq -r '.url // empty')"
    path="$(echo "$item" | jq -r '.targetPath // empty')"
    err="$(echo "$item" | jq -r '.error // empty')"

    if [ -z "$path" ]; then
        echo "跳过 ${name}：清单里没有落地路径"
        continue
    fi
    if [ -n "$err" ] || [ -z "$url" ]; then
        echo "跳过 ${name}：${err:-没有外链}"
        continue
    fi
    if [ -f "$path" ] && [ "$FORCE" != "1" ]; then
        echo "已存在 ${path}，跳过（要覆盖用 FORCE=1）"
        continue
    fi

    mkdir -p "$(dirname "$path")"
    if curl -fsSL "$url" -o "$path.part" && mv "$path.part" "$path"; then
        echo "下载 ${name} -> ${path}"
    else
        rm -f "$path.part"
        echo "下载失败 ${name}：${url}" >&2
    fi
done

echo "完成。清单文件在 ${TARGET_DIR}，Asterisk 播放时用不带扩展名的路径。"
