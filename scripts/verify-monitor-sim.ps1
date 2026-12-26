param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$Container = "asterisk",
    # 目标通话：坐席 MT0002(租户一 3001) 拨 3002(->t000001_3002)
    [long]$SeatId = 114999798196000101,
    [string]$Target = "3002",
    # 主管：MT0004(租户一 3002)，绑定用户 root_t1
    [long]$SupervisorSeat = 115001224538000151,
    [long]$Operator = 202611230000000002,
    # 监听模式：listen(ChanSpy bq) / whisper(bwq) / barge(bBq)，由服务端映射为 Asterisk ChanSpy 选项
    [string]$Mode = "listen",
    [string]$LoginId = "root_t1",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000001"
)

# 监听（spy）端到端：建两方通话 -> 取一次性票据 -> 主管进入监听 -> 断言 ChanSpy 通道真实存在
# -> 挂断 -> 断言监听腿被回收。只调 API + Asterisk 只读探测，不改配置。
#
# 三种模式对应的 Asterisk ChanSpy 选项（CallControlServiceImpl 服务端映射）：
#   listen → bq / whisper → bwq / barge → bBq；下方断言会核对通道描述里的实际选项。
# 用法：pwsh -NoProfile -File scripts\verify-monitor-sim.ps1 -BaseUrl http://127.0.0.1:9010 [-Mode whisper]
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0
$script:callId = $null
# ChanSpy 选项期望值，与 -Mode 对应；非法 Mode 直接失败，避免拿错选项误判
$spyOpt = switch ($Mode) { "whisper" { "bwq" } "barge" { "bBq" } "listen" { "bq" } default { throw "不支持的 -Mode: $Mode（仅 listen/whisper/barge）" } }

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}
function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $r = Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 20
    $j = $r.Content | ConvertFrom-Json
    if ($r.StatusCode -ne 200 -or $j.code -ne 200 -or -not $j.data.accessToken) { throw "登录失败: $($r.Content)" }
    return $j.data.accessToken
}
function Api([string]$method, [string]$path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $p = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true; TimeoutSec = 30 }
    if ($null -ne $body) { $p.Body = ($body | ConvertTo-Json -Depth 6 -Compress) }
    $json = (Invoke-WebRequest @p).Content | ConvertFrom-Json
    return ($json | Select-Object -ExpandProperty data)
}
function Invoke-Ssh([string]$command) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($command))
    $remote = "echo $b64 | base64 -d > /tmp/itxinfei-ssh-cmd.sh && sh /tmp/itxinfei-ssh-cmd.sh"
    return (ssh -o BatchMode=yes -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" $remote 2>&1 | Out-String).Trim()
}
function Wait-Call([string]$expected, [scriptblock]$condition = $null, [int]$seconds = 25) {
    $deadline = (Get-Date).AddSeconds($seconds); $last = $null
    while ((Get-Date) -lt $deadline) {
        $last = Api "GET" "/itxinfei-callcenter-aster/call-control/calls/$script:callId"
        if ($last.status -eq $expected -and ($null -eq $condition -or (& $condition $last))) { return $last }
        Start-Sleep -Milliseconds 500
    }
    $d = if ($last) { "status=$($last.status), detail=$($last.detail)" } else { "无响应" }
    throw "等待 $expected 超时: $d"
}

try {
    $script:token = Login
    Record "登录" $true "$LoginId/$TenantCode"

    $orig = Api "POST" "/itxinfei-callcenter-aster/call-control/originate" @{
        seatId = $SeatId; target = $Target; device = "auto"; timeout = 30
    }
    $script:callId = $orig.callId
    if (-not $script:callId) { throw "外呼未返回 callId" }
    Record "发起外呼" $true "callId=$script:callId, target=$Target"

    $call = Wait-Call "ANSWERED" { param($c) $c.targetChannel }
    Record "两方接通" $true "agent=$($call.agentChannel), target=$($call.targetChannel)"

    $ticket = Api "POST" "/itxinfei-callcenter-aster/call-control/monitor/ticket" @{
        callId = $script:callId; mode = $Mode; supervisorSeat = $SupervisorSeat; operator = $Operator
    }
    Record "监听票据" ([bool]$ticket.code) "code=$($ticket.code), mode=$($ticket.mode)"

    $mon = Api "Post" "/itxinfei-callcenter-aster/call-control/$script:callId/monitor?mode=$Mode&supervisorSeat=$SupervisorSeat&ticket=$($ticket.code)"
    Record "监听下发" ($mon.monitorMode -eq $Mode) "monitorMode=$($mon.monitorMode), detail=$($mon.detail)"

    Start-Sleep -Seconds 4
    # concise 输出里 ChanSpy 目标形如 PJSIP/...,<选项>!<ext>，据此校验模式真的生效
    $chans = Invoke-Ssh "docker exec $Container asterisk -rx 'core show channels concise' | grep -ai chanspy | head -3"
    Record "ChanSpy 通道存在($Mode/$spyOpt)" (([bool]$chans) -and ($chans -match [regex]::Escape(",$spyOpt!"))) ($chans -replace "`n", ' | ')
    $log = Invoke-Ssh "docker logs $Container 2>&1 | grep -a 'ChanSpy' | tail -2"
    Record "ChanSpy 日志" ([bool]$log) ($log -replace "`n", ' | ')

    $hung = Api "Post" "/itxinfei-callcenter-aster/call-control/$script:callId/hangup"
    Record "挂断" ($hung.status -in @('HUNGUP', 'FAILED')) "status=$($hung.status)"

    Start-Sleep -Seconds 4
    $after = Invoke-Ssh "docker exec $Container asterisk -rx 'core show channels' | grep -ai chanspy | head -3"
    Record "监听腿已回收" ($after -notmatch '(?i)chanspy') "剩余: $("$after".Trim())"
}
catch {
    Record "验收中断" $false $_.Exception.Message
    if ($script:callId) { Api "Post" "/itxinfei-callcenter-aster/call-control/$script:callId/hangup" | Out-Null }
    exit 1
}
if ($script:failures -gt 0) { exit 1 }
Write-Host "监听仿真验收通过: $($script:checks) 项" -ForegroundColor Green
exit 0
