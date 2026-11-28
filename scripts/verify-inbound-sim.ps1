param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = "123456",
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = "123456",
    [string]$BootBase = "http://127.0.0.1:9999",
    [long]$SeatId = 115000465890000105,
    [string]$SimDid = "027123456",
    [string]$LoginId = "root",
    [string]$Password = "123456",
    [string]$TenantCode = "000000"
)

# 呼入方向仿真回归：sipp UAC 经 sim-carrier 发 INVITE → inbound-dialer → AGI/call_route
# → 坐席签入 → 断言：AGI 路由命中日志、SIP 200、CDR 落库 ANSWERED、坐席签出清理。
# 命令一律走 base64 脚本传输，绕开 Windows ssh 的嵌套引号剥除。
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
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" $command 2>&1
    return ($output | Out-String).Trim()
}

function Invoke-MysqlScript([string]$sql) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sh; docker cp /tmp/q.sh mysql:/tmp/q.sh; docker exec mysql sh /tmp/q.sh"
}

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh; docker exec $Container sh /tmp/probe.sh"
}

function Login {
    $basic = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("admin:SCewmm"))
    $headers = @{ "Content-Type" = "application/json"; "jpower-auth" = "Basic $basic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $response = Invoke-WebRequest -Uri "$BootBase/xfhj-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 20
    $json = $response.Content | ConvertFrom-Json
    if ($response.StatusCode -ne 200 -or $json.code -ne 200 -or -not $json.data.accessToken) {
        throw "登录失败: status=$($response.StatusCode), body=$($response.Content)"
    }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "jpower $script:token" }
    $params = @{ Uri = "$BootBase$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true; TimeoutSec = 30 }
    if ($body) { $params.Body = ($body | ConvertTo-Json -Depth 5) }
    $response = Invoke-WebRequest @params
    return $response.Content | ConvertFrom-Json
}

try {
    # 1. 登录 + 坐席签入
    $script:token = Login
    Record "登录" $true "token 已获取"
    $checkIn = Api "Post" "/xfhj-aster/seat/workbench/$SeatId/check-in"
    $alreadyIn = $checkIn.message -match "无需|空闲|已签入"
    Record "坐席签入（$SeatId）" (($checkIn.code -eq 200) -or $alreadyIn) ($checkIn.message)

    # 2. 呼入前 CDR 基线
    $before = Invoke-MysqlScript "mysql -uxf -p$DbPassword smartaster_asterisk -N -B -e `"SELECT COUNT(*) FROM cdr WHERE dcontext='inbound-dialer'`" 2>/dev/null"
    Record "CDR 基线" ($before -match '^\d+$') "呼入 CDR 现有 $before 条"

    # 2b. 等待坐席话后处理回收（上一通电话后 30s 自动回空闲；首跑无此状态，等待无害）
    Write-Host "等待坐席话后处理回收（35 秒）..."
    Start-Sleep -Seconds 35

    # 3. 发起模拟呼入（sipp UAC 后台，保持 15s）
    $start = Invoke-Ssh "cd /tmp && nohup sipp -sf /tmp/inbound_uac.xml 127.0.0.1:5060 -p 5062 -l 1 -trace_msg -message_file /tmp/sipp_uac_msgs.log >/tmp/sipp_uac.log 2>&1 </dev/null & echo started"
    Record "模拟呼入已发起" ($start -match 'started') "sipp pid=$(Invoke-Ssh 'pgrep -x sipp | tail -1')"

    # 4. 通话中通道检查（应见 inbound-dialer 与 3001 坐席腿）
    Start-Sleep -Seconds 5
    $channels = Invoke-ContainerScript "asterisk -rx `"core show channels concise`" | grep -aE 'inbound-dialer|3001' | head -3"
    Record "呼入通道与坐席腿" ([bool]$channels) ($channels -replace "`n", ' | ')

    # 5. 等待通话结束（15s 保持 + BYE）
    Start-Sleep -Seconds 14

    # 6. CDR 断言：呼入话单落库且接通
    $after = Invoke-MysqlScript "mysql -uxf -p$DbPassword smartaster_asterisk -N -B -e `"SELECT COUNT(*) FROM cdr WHERE dcontext='inbound-dialer'`" 2>/dev/null"
    $answered = Invoke-MysqlScript "mysql -uxf -p$DbPassword smartaster_asterisk -N -B -e `"SELECT src,dst,disposition,lastapp FROM cdr WHERE dcontext='inbound-dialer' ORDER BY start DESC LIMIT 1`" 2>/dev/null"
    Record "呼入 CDR 落库" ($after -gt $before) "$before → $after"
    Record "呼入话单接通" ($answered -match 'ANSWERED') $answered

    # 7. AGI 路由命中证据
    $agiHit = Invoke-ContainerScript "grep -a '呼入 PSTN' /var/log/asterisk/messages 2>/dev/null | tail -1; docker logs $Container 2>&1 | grep -a '呼入 PSTN' | tail -1" | Select-Object -Last 1
    Record "AGI 路由命中日志" ([bool]$agiHit) ($agiHit -replace "`n", ' ')

    # 8. sipp 结果统计
    $sippStat = Invoke-Ssh "tail -20 /tmp/sipp_uac.log 2>/dev/null | grep -aE 'Successful|Failed|Calls' | head -3"
    Record "sipp 呼入统计" ($sippStat -match 'Successful|1 calls') ($sippStat -replace "`n", ' ')

    # 9. 清理：签出坐席 + 结束 sipp
    $checkOut = Api "Post" "/xfhj-aster/seat/workbench/$SeatId/check-out"
    Record "坐席签出" ($checkOut.code -eq 200) ($checkOut.message)
    Invoke-Ssh "pkill -f inbound_uac.xml || true" | Out-Null
    Record "清理 sipp 进程" $true "已结束"
}
catch {
    Record "验收中断" $false $_.Exception.Message
    Invoke-Ssh "pkill -f inbound_uac.xml || true" | Out-Null
    exit 1
}

if ($script:failures -gt 0) { exit 1 }
Write-Host "呼入仿真验收通过: $($script:checks) 项" -ForegroundColor Green
exit 0

