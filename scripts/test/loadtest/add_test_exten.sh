#!/usr/bin/env bash
# 运行时给 from-internal 加一个 4000 回声测试号（Echo，不需要音频文件，可用于纯 Asterisk 媒体压测）
# 容器重启后失效，压测时重建即可
A() { docker exec asterisk asterisk -rx "$1" 2>&1; }

A "dialplan remove extension 4000@from-internal"
A "dialplan add extension 4000,1,Answer into from-internal"
A "dialplan add extension 4000,2,Echo into from-internal"
A "dialplan add extension 4000,3,Hangup into from-internal"
A "dialplan show 4000@from-internal"

echo "== 单路呼叫验证（SIPp UAC 1 路，保持 5s）=="
sipp 192.168.20.88:5060 -sn uac -s 4000 -m 1 -c 1 -d 5000 -t u1 2>&1 | tail -12

echo "== 通道状态 =="
A "core show channels count"
