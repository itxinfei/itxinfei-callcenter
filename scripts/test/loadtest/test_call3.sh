#!/usr/bin/env bash

# 测试话机口令我（不再写死）：export ITXINFEI_CALLCENTER_SIP_PASSWORD=... 后使用
: "${ITXINFEI_CALLCENTER_SIP_PASSWORD:?need ITXINFEI_CALLCENTER_SIP_PASSWORD}"

A() { docker exec asterisk asterisk -rx "$1" 2>&1; }
SC=/tmp/sipp-3.7.3/sipp_scenarios

echo "== 自带场景 =="
ls "$SC" 2>/dev/null | head -15

echo "== 带 auth 的场景 =="
grep -l '401' "$SC"/*.xml 2>/dev/null | head -5

echo "== 用 uac_auth 单路呼叫 =="
sipp 192.168.20.88:5060 -sf "$SC"/uac_auth.xml -s 4000 -au 9000 -ap ${ITXINFEI_CALLCENTER_SIP_PASSWORD} -m 1 \
  2>&1 | grep -E 'Successful|Failed|Call Length' | head -4

echo "== 通道 =="
A "core show channels count"
