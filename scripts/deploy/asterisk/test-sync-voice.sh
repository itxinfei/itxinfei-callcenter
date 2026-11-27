#!/usr/bin/env bash
# 单测 sync-voice.sh 里的 need_update：从脚本里抽出函数，用真实 HEAD 响应验各分支
#
# 跑法（开发机需要 node + curl + md5sum，PBX 上没有 node 就不用在这跑）：
#   node tests/voice-head-server.cjs &            # 正常 HEAD
#   bash test-sync-voice.sh                       # 5 条：一致跳过 / 长度变 / 等长换内容 / 不存在 / FORCE
#   DENY_HEAD=1 node tests/voice-head-server.cjs & # 预签名 URL 只签 GET 的情况
#   DENY_HEAD=1 bash test-sync-voice.sh           # 2 条：拿不到头不误覆盖，缺文件照下
set -uo pipefail

SCRIPT="${1:-$(dirname "$0")/sync-voice.sh}"
BASE="${2:-$(mktemp -d)}"
awk '/^need_update\(\) \{/{f=1} f{print} f&&/^\}/{exit}' "$SCRIPT" > "$BASE/funcs.sh"
# shellcheck disable=SC1091
source "$BASE/funcs.sh"

API="http://127.0.0.1:18888"
pass=0
fail=0

check() { # $1 期望 0=重下 / 1=跳过  $2 用例名  $3 url  $4 path
    local want="$1" name="$2" url="$3" path="$4" got
    FORCE=0
    need_update "$url" "$path" >/dev/null 2>&1
    got=$?
    if [ "$got" = "$want" ]; then
        echo "PASS  $name => $got"
        pass=$((pass + 1))
    else
        echo "FAIL  $name => 期望 $want 实际 $got"
        fail=$((fail + 1))
    fi
}

T="$BASE/t"
rm -rf "$T"
mkdir -p "$T"

printf 'ID3 same content 0001' > "$T/same.wav"                       # 与远端同内容
printf 'ID3 stale content 0009 different-length' > "$T/changed.wav"  # 长度不同
printf 'ID3 same content 0003' > "$T/samesize.wav"                   # 与远端等长、内容不同

if [ "${DENY_HEAD:-0}" = "1" ]; then
    echo '----- HEAD 返回 403（预签名 URL 只签了 GET）-----'
    check 1 '拿不到响应头 → 保持原行为，不误覆盖' "$API/same.wav" "$T/same.wav"
    check 0 '本地不存在时仍然下载'                "$API/same.wav" "$T/nothere2.wav"
else
    check 1 '内容完全一致 → 跳过'      "$API/same.wav"     "$T/same.wav"
    check 0 '长度不同 → 重下'          "$API/changed.wav"  "$T/changed.wav"
    check 0 '等长但 md5 不同 → 重下'   "$API/samesize.wav" "$T/samesize.wav"
    check 0 '本地不存在 → 下载'        "$API/same.wav"     "$T/nothere.wav"

    FORCE=1
    need_update "$API/same.wav" "$T/same.wav" >/dev/null 2>&1
    if [ $? = 0 ]; then
        echo 'PASS  FORCE=1 → 无条件重下'
        pass=$((pass + 1))
    else
        echo 'FAIL  FORCE=1 没有强制重下'
        fail=$((fail + 1))
    fi
fi

echo "结果：通过 $pass，失败 $fail"
[ "$fail" = 0 ]
