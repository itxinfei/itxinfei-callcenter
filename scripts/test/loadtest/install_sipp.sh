#!/usr/bin/env bash
# 在 192.168.20.88 上源码编译安装 SIPp 3.7.3
# 要点：
#   1) Debian/Ubuntu 官方源都没有 sipp 包，只能源码编译
#   2) github.com 直连会被 reset，改用 codeload.github.com 下 tarball
#   3) codeload 的 tarball 里 include/version.h 是带 #error 的 stub，必须覆写
set -uo pipefail

s() { : "${ITXINFEI_CALLCENTER_SUDO_PASSWORD:?need ITXINFEI_CALLCENTER_SUDO_PASSWORD}"; echo "$ITXINFEI_CALLCENTER_SUDO_PASSWORD" | sudo -S "$@" 2>&1 | grep -v '^\[sudo\]'; }

echo "== 1. 编译依赖 =="
s env DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
  build-essential cmake libpcap-dev libncurses-dev libssl-dev \
  || { echo "依赖安装失败"; exit 1; }

echo "== 2. 源码（已存在则复用）=="
if [ ! -d /tmp/sipp-3.7.3 ]; then
  curl -s -m 90 https://codeload.github.com/SIPp/sipp/tar.gz/refs/tags/v3.7.3 -o /tmp/sipp.tar.gz \
    || { echo "下载失败"; exit 1; }
  tar xzf /tmp/sipp.tar.gz -C /tmp || { echo "解压失败"; exit 1; }
fi

echo "== 3. 覆写 version.h（去掉 stub 的 #error）=="
cat > /tmp/sipp-3.7.3/include/version.h <<'EOF'
#define SIPP_VERSION "v3.7.3"
EOF
cat /tmp/sipp-3.7.3/include/version.h

echo "== 4. cmake + make =="
cd /tmp/sipp-3.7.3 || exit 1
mkdir -p build && cd build || exit 1
cmake .. -DCMAKE_BUILD_TYPE=Release > /tmp/sipp-cmake.log 2>&1 \
  || { echo "cmake 失败"; tail -25 /tmp/sipp-cmake.log; exit 1; }
make -j"$(nproc)" > /tmp/sipp-make.log 2>&1 \
  || { echo "make 失败"; grep -E "error:" /tmp/sipp-make.log | head -10; exit 1; }

echo "== 5. 安装 =="
s install -m 0755 ./sipp /usr/local/bin/sipp || { echo "install 失败"; exit 1; }

echo "== 6. 验证 =="
/usr/local/bin/sipp -v 2>&1 | head -3
