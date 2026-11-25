#!/bin/sh
set -e
CONF=/etc/asterisk/extensions.conf

# 1. 清掉未渲染的占位符（entrypoint 因 mountpoint 判定跳过了替换）
perl -pi -e 's/\{\{AGI_HOST\}\}/192.168.20.1/g' $CONF
echo "placeholder_left=$(grep -c '{{AGI_HOST}}' $CONF || true)"

# 2. 写入压测专用号 8000：智能体直连，不依赖 IVR 流程
if ! grep -q '^exten = 8000,' $CONF; then
  sed -i '/^\[inbound-dialer\]/a exten = 8000,1,Set(agentId=123132)\nsame = n,AGI(agi://192.168.20.1/call.agi?type=1)\nsame = n,Hangup()' $CONF
  echo "added exten 8000"
else
  echo "exten 8000 exists"
fi

# 3. 重载并回显
asterisk -rx "dialplan reload" >/dev/null
asterisk -rx "dialplan show inbound-dialer"
