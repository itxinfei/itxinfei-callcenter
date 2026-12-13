# 监听（spy）端到端一次性验证：建通话 → 申请票据 → 发起监听 → 断言 ChanSpy 通道与票据核销 → 清理
#
# 背景：docs/63 遗留「监听端到端」只剩票据创建/核销 + ChanSpy 通道未实测。
# 链路：originate(坐席腿) → POST /call-control/monitor/ticket → POST /call-control/{callId}/monitor
#       → Asterisk Originate 振铃主管终端 → 主管 UAS 自动接听 → 进入 [itxinfei-callcenter-spy] 执行 ChanSpy。
#
# 前置：
#   - boot 在 BaseUrl 运行；主管坐席与被监听坐席同技能组（call_seat_skill）；
#   - 主管终端 UAS 在线且自动应答（uas.py），被叫 target 亦由 UAS 应答。
# 用法：pwsh -NoProfile -File scripts\e2e\spy-monitor-e2e.ps1 -BaseUrl http://127.0.0.1:9010
#
# 本脚本不自建 UAS：运行前需保证主管与被叫终端已注册且自动应答
# （docs/63 §4.2 的 scripts/e2e/uas.py）。缺终端时第 1 项即 FAIL，不会误判为链路问题。
# 脚本默认参数对应本机环境：被监听坐席 MT0004/t000001_3002、主管 MT0002/t000001_3001，
# 两者同属技能组 115000483595000157（call_seat_skill，MT0004 为临时行）。

param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "root_t1",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '123456' }),
    [string]$TenantCode = "000001",
    [long]$AgentSeat = 115001224538000151,      # MT0004 / t000001_3002（被监听坐席）
    [string]$Target = "3002",
    [long]$SupervisorSeat = 114999798196000101, # MT0002 / t000001_3001（主管，同技能组）
    [long]$Operator = 116569890002000166,        # 申请人用户ID（root_t1），仅用于审计
    # 监听模式：listen 用 bq，whisper 用 bwq，barge 用 bBq
    [string]$Mode = "listen",
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '123456' }),
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '123456' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { 'YWRtaW46U0Nld21t' })
)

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
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=2 "$VmUser@$VmHost" $command 2>&1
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
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $response = Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 20
    $json = $response.Content | ConvertFrom-Json
    if ($response.StatusCode -ne 200 -or $json.code -ne 200 -or -not $json.data.accessToken) {
        throw "登录失败: status=$($response.StatusCode), body=$($response.Content)"
    }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true; TimeoutSec = 40 }
    if ($body) { $params.Body = ($body | ConvertTo-Json -Depth 5) }
    $response = Invoke-WebRequest @params
    return $response.Content | ConvertFrom-Json
}

try {
    # 0. 前置核对：双终端 contact 在线 + 同技能组
    $contacts = Invoke-ContainerScript "asterisk -rx `"pjsip show contacts`" 2>/dev/null | grep -aE 't000001_3001|t000001_3002' | grep -a Avail"
    Record "主管/被监听终端在线" ([bool]$contacts) ($contacts -replace "`n", ' | ')

    $skills = Invoke-MysqlScript "/usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter -N -B -e `"SELECT seat_id,skill_id FROM call_seat_skill WHERE delete_time=0 AND seat_id IN ($AgentSeat,$SupervisorSeat)`" 2>/dev/null"
    $shared = @{}
    foreach ($line in ($skills -split "`n")) {
        if ($line -match '^\s*(\d+)\s+(\d+)\s*$') { $shared[$Matches[2]] = $true }
    }
    $common = @(); foreach ($k in $shared.Keys) { $common += $k }
    $sameGroup = ($common.Count -gt 0)
    Record "坐席同技能组" $sameGroup "共同技能组数=$($common.Count)"

    $script:token = Login
    Record "登录" $true "token 已获取"

    # 1. 建立被监听通话
    $orig = Api "Post" "/itxinfei-callcenter-aster/call-control/originate" @{ seatId = $AgentSeat; target = $Target; device = "auto" }
    $callId = $orig.data.callId
    Record "建立被监听通话" (($orig.code -eq 200) -and $callId) ("code=$($orig.code), callId=$callId")

    $answered = $false
    for ($i = 0; $i -lt 12; $i++) {
        Start-Sleep -Seconds 3
        $cur = Api "Get" "/itxinfei-callcenter-aster/call-control/calls"
        $mine = $cur.data | Where-Object { $_.callId -eq $callId }
        if ($mine -and $mine.status -eq "ANSWERED") { $answered = $true; break }
    }
    Record "坐席腿接通(ANSWERED)" $answered "callId=$callId"

    # 2. 申请监听票据
    $ticket = Api "Post" "/itxinfei-callcenter-aster/call-control/monitor/ticket" @{ callId = $callId; mode = $Mode; supervisorSeat = $SupervisorSeat; operator = $Operator }
    $ticketCode = $ticket.data.code
    Record "申请监听票据" (($ticket.code -eq 200) -and $ticketCode) ("code=$($ticket.code), ticket=$ticketCode, expire=$($ticket.data.expireTime)")

    # 3. 发起监听（Originate 振铃主管终端，UAS 自动接听后进入 spy context）
    # spyChannel 由 OriginateResponse 事件异步回填，同步响应里必为空，不能作为判据
    # （见 CallControlServiceImpl 的 actionId 前缀注释）；以 code=200 + message=成功为准。
    $mon = Api "Post" "/itxinfei-callcenter-aster/call-control/$callId/monitor?mode=$Mode&supervisorSeat=$SupervisorSeat&ticket=$ticketCode"
    $spyChannel = $mon.data.spyChannel
    Record "发起监听($Mode)" (($mon.code -eq 200) -and ($mon.message -match "成功")) ("code=$($mon.code), msg=$($mon.message), spyChannel(异步)=$spyChannel")

    # 4. ChanSpy 通道出现（等主管终端接听并进入 spy context），并核对模式选项
    #    CallControlServiceImpl: listen→bq / whisper→bwq / barge→bBq
    $spyOpt = switch ($Mode) { "whisper" { "bwq" } "barge" { "bBq" } default { "bq" } }
    $chanSpy = $null
    for ($i = 0; $i -lt 12; $i++) {
        Start-Sleep -Seconds 3
        $ch = Invoke-ContainerScript "asterisk -rx `"core show channels concise`" | grep -a 'ChanSpy' | head -2"
        if ($ch) { $chanSpy = $ch; break }
    }
    Record "ChanSpy 通道建立($Mode/$spyOpt)" (([bool]$chanSpy) -and ($chanSpy -match [regex]::Escape(",$spyOpt!"))) ($chanSpy -replace "`n", ' | ')

    # 5. 票据核销（status=1 且 use_time 非空）
    $used = Invoke-MysqlScript "/usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter -N -B -e `"SELECT status,IF(use_time IS NULL,'NULL','SET') FROM call_monitor_ticket WHERE code='$ticketCode'`" 2>/dev/null"
    Record "票据已核销" ($used -match '^1\s+SET') $used

    # 6. 清理：挂断，确认监听腿回收
    $hangup = Api "Post" "/itxinfei-callcenter-aster/call-control/$callId/hangup"
    Record "挂断被监听通话" ($hangup.code -eq 200) "code=$($hangup.code)"
    Start-Sleep -Seconds 5
    $after = Invoke-ContainerScript "asterisk -rx `"core show channels concise`" | grep -ac 'ChanSpy'"
    Record "ChanSpy 通道已回收" ($after.Trim() -eq '0') "剩余 ChanSpy=$($after.Trim())"
}
catch {
    Record "验证中断" $false $_.Exception.Message
    if ($callId) { Api "Post" "/itxinfei-callcenter-aster/call-control/$callId/hangup" | Out-Null }
    exit 1
}

if ($script:failures -gt 0) { exit 1 }
Write-Host "监听端到端验收通过: $($script:checks) 项" -ForegroundColor Green
exit 0
