#!/usr/bin/env bash
sipp -h > /tmp/sipp_help.log 2>&1
echo "== 并发相关 =="
grep -inE 'concurr|simultan|calls|rate' /tmp/sipp_help.log | head -14
echo "== 前 40 行参数 =="
sed -n '1,60p' /tmp/sipp_help.log
