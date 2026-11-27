#!/usr/bin/env bash
# 语音物料下发：从业务后端拉取启用语音清单，下载到 PBX 本地 /data/voice
#
# 用法（在 PBX 主机执行）：
#   bash sync-voice.sh                          # 默认 http://192.168.20.1:8080，已是最新的文件跳过
#   API=http://x.x.x.x:8080 bash sync-voice.sh  # 指定后端地址
#   FORCE=1 bash sync-voice.sh                  # 不比对，全部覆盖重下
#   RELOAD=1 bash sync-voice.sh                 # 拉到新文件后自动重载队列，新 announce 立即生效
#
# 为什么是拉取而不是后端推送：后端和 PBX 可能不在同一台机，让 PBX 主动拉，
# 后端换机器、加节点都不用改代码，只需要改这里的 API 地址。
#
# 定时执行用 install-cron.sh 装一次，之后不用人管。

set -euo pipefail

API="${API:-http://192.168.20.1:8080}"
TARGET_DIR="${TARGET_DIR:-/data/voice}"
FORCE="${FORCE:-0}"
RELOAD="${RELOAD:-0}"

if ! command -v jq >/dev/null 2>&1; then
    echo "需要 jq，先装：apt-get install -y jq" >&2
    exit 1
fi

echo "拉取清单：${API}/voice/dispatch"
PLAN="$(curl -fsS "${API}/voice/dispatch")" || {
    echo "拉取清单失败，检查后端地址与网络" >&2
    exit 1
}

CHANGED=0

# 本地文件是否已经是最新的一份。
# 只看"文件存在就跳过"会把后端换过音频的旧文件一直留在 PBX 上（fileId 没变、内容变了），
# 坐席听到的还是旧话术，而且没有任何提示。这里用远端头做两次比对：
#   1. Content-Length 与本地大小不一致 → 一定重下；
#   2. ETag 是 32 位十六进制（RustFS 单次上传的 ETag 就是内容的 MD5）→ 和本地 md5 比。
# 拿不到响应头（预签名 URL 只签了 GET、HEAD 返 403）时退回原行为，不误删也不误覆盖。
# 返回 0 = 需要下（或覆盖），1 = 本地已是最新。
need_update() {
    local url="$1" path="$2" local_size head remote_len remote_etag local_md5
    if [ "$FORCE" = "1" ]; then
        return 0
    fi
    if [ ! -f "$path" ]; then
        return 0
    fi
    head="$(curl -fsSI "$url" 2>/dev/null | tr -d '\r')" || true
    if [ -z "$head" ]; then
        return 1
    fi
    remote_len="$(echo "$head" | awk 'tolower($1)=="content-length:"{print $2; exit}')"
    local_size="$(stat -c%s "$path" 2>/dev/null || echo 0)"
    if [ -n "$remote_len" ] && [ "$remote_len" != "$local_size" ]; then
        echo "大小变了（本地 ${local_size} / 远端 ${remote_len}）" >&2
        return 0
    fi
    remote_etag="$(echo "$head" | awk 'tolower($1)=="etag:"{print $2; exit}' | tr -d '"' | tr 'A-Z' 'a-z')"
    if [[ "$remote_etag" =~ ^[0-9a-f]{32}$ ]]; then
        local_md5="$(md5sum "$path" | awk '{print $1}')"
        if [ "$local_md5" != "$remote_etag" ]; then
            echo "内容变了（本地 md5 ${local_md5:0:8} / 远端 ${remote_etag:0:8}）" >&2
            return 0
        fi
    fi
    return 1
}

# 用进程替换而不是管道：管道会开子 shell，循环里的 CHANGED 传不回主进程。
while read -r row; do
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
    if ! need_update "$url" "$path"; then
        echo "已是最新 ${path}，跳过"
        continue
    fi

    mkdir -p "$(dirname "$path")"
    if curl -fsSL "$url" -o "$path.part" && mv "$path.part" "$path"; then
        echo "下载 ${name} -> ${path}"
        CHANGED=1
    else
        rm -f "$path.part"
        echo "下载失败 ${name}：${url}" >&2
    fi
done < <(echo "$PLAN" | jq -r '.[] | @base64')

if [ "$RELOAD" = "1" ] && [ "$CHANGED" = "1" ]; then
    echo "有文件更新，重载队列"
    if command -v asterisk >/dev/null 2>&1; then
        asterisk -rx "queue reload all" && echo "queue reload 完成"
    elif command -v docker >/dev/null 2>&1 && docker ps --format '{{.Names}}' | grep -qx asterisk; then
        docker exec asterisk asterisk -rx "queue reload all" && echo "queue reload 完成（容器 asterisk）"
    else
        echo "找不到 asterisk 命令或容器，队列未重载；需手动 reload 或重推队列" >&2
    fi
fi

echo "完成。清单文件在 ${TARGET_DIR}，Asterisk 播放时用不带扩展名的路径。"
