#!/bin/sh
set -e
CONF=/etc/asterisk/extensions.conf

# 坐席侧直连智能体测试号 8888（from-internal 内精确匹配，优先于 _[1-9]XXX 模式）
if grep -q '^exten = 8888,' $CONF; then
  echo "exten 8888 exists"
else
  sed -i '/^\[from-internal\]/a exten = 8888,1,Set(agentId=123132)\nsame = n,AGI(agi://192.168.20.1/call.agi?type=1)\nsame = n,Hangup()' $CONF
  echo "added exten 8888 into from-internal"
fi

asterisk -rx "dialplan reload" >/dev/null
asterisk -rx "dialplan show 8888@from-internal"
asterisk -rx "dialplan show 8000@inbound-dialer"
