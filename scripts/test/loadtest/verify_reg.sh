#!/usr/bin/env bash
sipsak -U -u 9000 -s sip:9000@192.168.20.88 -a lt123456 > /tmp/reg.log 2>&1
echo "sipsak-rc=$?"
tail -8 /tmp/reg.log
echo "=== contacts ==="
docker exec asterisk asterisk -rx "pjsip show contacts" 2>&1 | grep -E '9000|Objects found' | head -6
echo "=== aor 9000 ==="
docker exec asterisk asterisk -rx "pjsip show aor 9000" 2>&1 | grep -Ei 'contact|status|max' | head -6
echo "=== endpoint state ==="
docker exec asterisk asterisk -rx "pjsip show endpoint 9000" 2>&1 | grep -E 'Endpoint:|Aor:' | head -3
