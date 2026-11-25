#!/usr/bin/env bash
A() { docker exec asterisk asterisk -rx "$1" 2>&1; }

echo "== 4000 是否已加 =="
A "dialplan show 4000@from-internal" | head -8

echo "== sipp 并发参数帮助 =="
sipp -h 2>&1 | grep -E '^(-c|  -c|-c |concurren)' | head -4

echo "== 单路呼叫（不带 -c/-t）=="
sipp 192.168.20.88:5060 -sn uac -s 4000 -m 1 -d 5000 2>&1 | tail -14

echo "== 通道 =="
A "core show channels count"
