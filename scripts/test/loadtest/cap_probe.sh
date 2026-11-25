#!/usr/bin/env bash
echo "== CPU/内存 =="
nproc
free -g | head -2
echo "== sipp 的 RTP 能力 =="
grep -inE 'rtp' /tmp/sipp_help.log 2>/dev/null | head -14
echo "== asterisk 音频文件 =="
docker exec asterisk ls /var/lib/asterisk/sounds/en 2>/dev/null | head -5
docker exec asterisk ls /usr/share/asterisk/sounds/en 2>/dev/null | head -5
