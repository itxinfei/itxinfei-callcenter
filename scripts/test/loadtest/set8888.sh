#!/bin/bash
set -e
docker exec asterisk asterisk -rx "dialplan remove extension 8888@inbound-dialer" >/dev/null 2>&1 || true
docker exec asterisk asterisk -rx "dialplan add extension 8888,1,Set(agentId=123132) into inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension 8888,2,AGI(agi://192.168.20.1/call.agi?type=1) into inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension 8888,3,Hangup() into inbound-dialer"
echo "--- inbound-dialer ---"
docker exec asterisk asterisk -rx "dialplan show inbound-dialer" | head -20
