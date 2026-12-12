#!/usr/bin/env bash

# 测试话机口令我（不再写死）：export ITXINFEI_CALLCENTER_SIP_PASSWORD=... 后使用
: "${ITXINFEI_CALLCENTER_SIP_PASSWORD:?need ITXINFEI_CALLCENTER_SIP_PASSWORD}"

A() { docker exec asterisk asterisk -rx "$1" 2>&1; }

echo "== 带认证单路呼叫 =="
sipp 192.168.20.88:5060 -sn uac -s 4000 -au 9000 -ap ${ITXINFEI_CALLCENTER_SIP_PASSWORD} -m 1 -d 5000 \
  -trace_msg -message_file /tmp/call_msg.log 2>&1 | grep -E 'Successful|Failed|Call Length|Test Terminated' | head -6

echo "== 消息摘要 =="
grep -E '^(INVITE|SIP/2.0|ACK|BYE)|^CSeq' /tmp/call_msg.log 2>/dev/null | head -20

echo "== 通道 =="
A "core show channels count"
