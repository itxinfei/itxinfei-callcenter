param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '123456' }),
    [string]$Container = "asterisk"
)

$ErrorActionPreference = "Stop"

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh; docker exec $Container sh /tmp/probe.sh" 2>&1
    return ($output | Out-String).Trim()
}

Invoke-ContainerScript @'
echo "=== pjsip logger: 来自 5062 的包（messages 文件）==="
grep -a "5062" /var/log/asterisk/messages 2>/dev/null | tail -3
echo "=== docker logs 里来自 5062 的包 ==="
'@
$d2 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("docker logs asterisk --tail 500 2>&1 | grep -a 5062 | tail -5"))
$sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
& $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" "echo $d2 | base64 -d > /tmp/d2.sh; sh /tmp/d2.sh"
