param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '123456' }),
    [string]$Container = "asterisk",
    [string]$MySql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe",
    [string]$DbUser = "xf",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '123456' }),
    [string]$Database = "itxinfei_callcenter_asterisk",
    [string[]]$Endpoints = @("2002", "3001"),
    [int]$UasPort = 5080,
    [switch]$Cleanup
)

# 为无真机验收准备 SIPp UAS 与模拟分机联系人。
# 只用于 192.168.20.88 测试环境；-Cleanup 会删除 ;sim 联系人并把静态 contact 置空。
$ErrorActionPreference = "Stop"
$script:checks = 0
$script:failures = 0

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}

function Invoke-Ssh([string]$command) {
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    if (-not $sshpass) { throw "找不到 sshpass.exe" }
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" $command 2>&1
    if ($LASTEXITCODE -ne 0) { throw "SSH 失败($LASTEXITCODE): $command`n$output" }
    return ($output | Out-String).Trim()
}

function Invoke-Mysql([string]$sql) {
    if (-not (Test-Path -LiteralPath $MySql)) { throw "找不到 mysql 客户端: $MySql" }
    $output = & $MySql -h $VmHost -u $DbUser "-p$DbPassword" $Database -N -B -e $sql 2>&1
    if ($LASTEXITCODE -ne 0) { throw "MySQL 执行失败: $sql`n$output" }
    return ($output | Out-String).Trim()
}

try {
    $sippPath = Invoke-Ssh "command -v sipp"
    Record "SIPp 已安装" ([bool]$sippPath) $sippPath

    if ($Cleanup) {
        $sql = "DELETE FROM ps_contacts WHERE id LIKE '%;sim';"
        foreach ($ep in $Endpoints) {
            $sql += "UPDATE ps_aors SET contact=NULL WHERE id='$ep';"
        }
        Invoke-Mysql $sql | Out-Null
        Invoke-Ssh "docker exec $Container asterisk -rx 'pjsip reload'" | Out-Null
        Record "清理模拟联系人" $true "已删除 ;sim 行，contact 置空: $($Endpoints -join ',')"
        exit 0
    }

    $running = Invoke-Ssh "pgrep -x sipp || true"
    if (-not $running) {
        # nohup 后台进程会持有 ssh 的 stdout 句柄，把会话挂到超时（实测 3 分钟无返回，进程其实已起）；
        # 与 verify-inbound-sim.ps1 同一套路：base64 落盘后 sh 执行，ssh 立即可返回。
        $startScript = @'
#!/bin/sh
cd /tmp
nohup sipp -sn uas -p UAS_PORT_PLACEHOLDER -l 20 -trace_msg -message_file /tmp/sipp_uas_msgs.log >/tmp/sipp_uas.log 2>&1 </dev/null &
sleep 2
pgrep -x sipp | head -1
'@
        $startScript = $startScript -replace 'UAS_PORT_PLACEHOLDER', $UasPort -replace "`r`n", "`n"
        $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($startScript))
        $start = Invoke-Ssh "echo $b64 | base64 -d > /tmp/uas_start.sh; sh /tmp/uas_start.sh"
        $running = Invoke-Ssh "pgrep -x sipp || true"
        if (-not $running) { throw "SIPp UAS 启动失败: $start" }
    }
    Record "SIPp UAS 运行中" ([bool]$running) "pid=$($running -replace '\n', ',')"

    $portLine = Invoke-Ssh "ss -lun | grep ':$UasPort ' || true"
    Record "UAS 监听 $UasPort" ([bool]$portLine) $portLine

    $sql = "DELETE FROM ps_contacts WHERE id LIKE '%;sim';"
    foreach ($ep in $Endpoints) {
        $uri = "sip:${ep}@${VmHost}:${UasPort}"
        $sql += "UPDATE ps_aors SET contact='$uri' WHERE id='$ep';"
    }
    Invoke-Mysql $sql | Out-Null
    Invoke-Ssh "docker exec $Container asterisk -rx 'pjsip reload'" | Out-Null

    foreach ($ep in $Endpoints) {
        $aor = Invoke-Ssh "docker exec $Container asterisk -rx 'pjsip show aor $ep'"
        $contactLine = ($aor -split "`n" | Where-Object { $_ -match "Contact:\s+$ep/sip:" } | Select-Object -First 1)
        $hasContact = [bool]$contactLine
        $detail = if ($contactLine) { $contactLine.Trim() } else { "无 Contact" }
        Record "AOR $ep 有静态 Contact" $hasContact $detail
        if (-not $hasContact) { throw "AOR $ep 没有可用 Contact" }
    }

    Write-Host "模拟器已就绪，可运行 scripts/verify-call-control-sim.ps1" -ForegroundColor Cyan
}
catch {
    Record "准备失败" $false $_.Exception.Message
    exit 1
}

if ($script:failures -gt 0) { exit 1 }
Write-Host "准备完成: $($script:checks) 项" -ForegroundColor Green
exit 0
