#!/bin/bash
set -e
# 把 inbound-dialer 的兜底号全部改成智能体直连，用于批量 AI 会话压测
docker exec asterisk asterisk -rx "dialplan remove extension _X.@inbound-dialer" >/dev/null 2>&1 || true
docker exec asterisk asterisk -rx "dialplan add extension _X.,1,Set(agentId=123132) into inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension _X.,2,AGI(agi://192.168.20.1/call.agi?type=1) into inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension _X.,3,Hangup() into inbound-dialer"
echo "--- inbound-dialer ---"
docker exec asterisk asterisk -rx "dialplan show inbound-dialer" | head -20
