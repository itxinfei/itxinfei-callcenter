#!/usr/bin/env bash
# 下载 Asterisk 22.11.0 与 codec_g729 构建源码到 image/vendor，供 Dockerfile COPY。
# 默认走 ghproxy 加速；网络可用时可直接改为 GitHub 原始地址。
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p vendor

GITHUB_PROXY="${GITHUB_PROXY:-https://ghproxy.net/}"
ASTERISK_URL="${GITHUB_PROXY}https://github.com/asterisk/asterisk/archive/refs/tags/22.11.0.tar.gz"
G729_URL="${GITHUB_PROXY}https://github.com/ioanmario/asterisk-codec-g729/archive/refs/heads/master.tar.gz"
BCG729_URL="${GITHUB_PROXY}https://github.com/BelledonneCommunications/bcg729/archive/refs/heads/master.tar.gz"

curl -fL --retry 5 --retry-delay 3 --retry-all-errors \
  -o vendor/asterisk-22.11.0.tar.gz "${ASTERISK_URL}"
curl -fL --retry 5 --retry-delay 3 --retry-all-errors \
  -o vendor/asterisk-codec-g729.tar.gz "${G729_URL}"
curl -fL --retry 5 --retry-delay 3 --retry-all-errors \
  -o vendor/bcg729.tar.gz "${BCG729_URL}"

ls -lh vendor
