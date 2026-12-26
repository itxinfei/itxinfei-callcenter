param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '' }),
    [string]$BootBase = "http://127.0.0.1:9010",
    [long]$SeatId = 115000465890000105,
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    # 第二个租户账号，用于跨租户隔离验证（库中需存在该租户下的启用用户）
    [string]$SecondLoginId = "root_t1",
    [string]$SecondPassword = $env:ITXINFEI_CALLCENTER_SECOND_PASSWORD,
    [string]$SecondTenantCode = "000001",
    [int]$ReceiverPort = 8899,
    [string]$Secret = "itxinfei-callcenter-webhook-test"
)

# Webhook 边界验证（与 verify-webhook.ps1 互补）：
#   E1. 非法事件编码保存被拒；
#   E2. 停用订阅不再推送（同一条订阅启用→停用各触发一次真实呼叫）；
#   E3. 跨租户隔离：另一租户登录后看不到、也改不了本租户的订阅。
# 命令一律走 base64 脚本传输，绕开 Windows ssh 的嵌套引号剥除。
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_VM_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD', 'ITXINFEI_CALLCENTER_SECOND_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0
$script:token = $null
$script:token2 = $null
$script:receiverProc = $null
$script:lastTriggerOutput = ""

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$logDir = Join-Path $PSScriptRoot "logs"
if (!(Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }
$script:report = Join-Path $logDir "verify-webhook-edge-$stamp.md"
$receiverLog = Join-Path $logDir "webhook-receiver-edge.log"

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
    Add-Content -Path $script:report -Value "- $(if ($ok) {'[PASS]'} else {'[FAIL]'}) $name — $detail" -Encoding utf8
}

function Invoke-Ssh([string]$command) {
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=2 "$VmUser@$VmHost" $command 2>&1
    return ($output | Out-String).Trim()
}

function Login([string]$loginId, [string]$password, [string]$tenantCode) {
    $basic = $ClientBasic
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
    $body = @{ loginId = $loginId; passWord = $password; grantType = "password"; tenantCode = $tenantCode } | ConvertTo-Json
    $response = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 20
    $json = $response.Content | ConvertFrom-Json
    if ($response.StatusCode -ne 200 -or $json.code -ne 200 -or -not $json.data.accessToken) {
        throw "登录失败($loginId): status=$($response.StatusCode), body=$($response.Content)"
    }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null, [switch]$AsSecond) {
    $token = if ($AsSecond) { $script:token2 } else { $script:token }
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $token" }
    $params = @{ Uri = "$BootBase$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true; TimeoutSec = 30 }
    if ($body) { $params.Body = ($body | ConvertTo-Json -Depth 5) }
    $response = Invoke-WebRequest @params
    return $response.Content | ConvertFrom-Json
}

function Start-Receiver {
    if (Test-Path $receiverLog) { Remove-Item $receiverLog -Force }
    $script:receiverProc = Start-Process -FilePath "pwsh" -PassThru -WindowStyle Hidden -ArgumentList @(
        '-NoProfile', '-File', (Join-Path $PSScriptRoot 'webhook-receiver.ps1'),
        '-Port', "$ReceiverPort", '-LogPath', $receiverLog, '-Secret', $Secret)
    Start-Sleep -Seconds 2
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$ReceiverPort/ping" -Method Post -Body '{}' `
            -ContentType 'application/json' -SkipHttpErrorCheck -TimeoutSec 5
        return ($r.StatusCode -eq 200)
    } catch { return $false }
}

function Stop-Receiver {
    if ($script:receiverProc -and !$script:receiverProc.HasExited) { Stop-Process -Id $script:receiverProc.Id -Force -ErrorAction SilentlyContinue }
    Get-CimInstance Win32_Process -Filter "Name='pwsh.exe'" |
        Where-Object { $_.CommandLine -match 'webhook-receiver' -and $_.ProcessId -ne $PID } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
}

function ReceiverLines([string]$PathFilter = "") {
    if (Test-Path $receiverLog) {
        return @(Get-Content $receiverLog | Where-Object { $_ -match '\|POST\|' -and (!$PathFilter -or $_ -match [regex]::Escape($PathFilter)) })
    }
    return @()
}

function Trigger-Inbound {
    $uac = @'
#!/bin/sh
cd /tmp
nohup sipp -sf /tmp/inbound_uac.xml 127.0.0.1:5060 -p 5062 -l 1 -m 1 -timeout 60 -nostdin -trace_msg -message_file /tmp/sipp_uac_msgs.log >/tmp/sipp_uac.log 2>&1 </dev/null &
sleep 2
pgrep -x sipp | tail -1
'@
    $uac = $uac -replace "`r`n", "`n"
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($uac))
    # 注意：不能用 $pid 接结果，PID 是 PowerShell 只读自动变量
    $sippPid = Invoke-Ssh "echo $b64 | base64 -d > /tmp/uac_start.sh; sh /tmp/uac_start.sh"
    $script:lastTriggerOutput = $sippPid
    return ($sippPid.Trim() -match '^\d+$')
}

try {
    $script:token = Login $LoginId $Password $TenantCode
    Record "登录主租户（$TenantCode/$LoginId）" $true "token 已获取"
    if (-not (Start-Receiver)) { throw "接收端启动失败（端口 $ReceiverPort）" }
    Record "接收端就绪" $true "http://127.0.0.1:$ReceiverPort log=$receiverLog"

    # E1. 非法事件编码必须被拒（不能静默忽略，也不能落库）
    $bad = Api "Post" "/itxinfei-callcenter-aster/webhook/save" (@{
        name = "验收-边界-非法-$stamp"; url = "http://127.0.0.1:9/unreachable"; secret = $Secret
        events = @("call.begin", "bogus.event"); enabled = 1
    })
    $pageAfterBad = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=50"
    $leaked = @($pageAfterBad.data.list | Where-Object { $_.name -eq "验收-边界-非法-$stamp" }).Count
    Record "非法事件编码保存被拒" (($bad.code -ne 200) -and ($bad.message -match "不合法")) (
        "code=$($bad.code) msg=$($bad.message)")

    # E2 目标订阅（先建成启用状态，E3 拿它做跨租户越权目标，随后 E2 复用它做停用验证）
    $targetName = "验收-边界-$stamp"
    $save = Api "Post" "/itxinfei-callcenter-aster/webhook/save" (@{
        name = $targetName; url = "http://127.0.0.1:$ReceiverPort/hook_edge"; secret = $Secret
        events = @("call.begin", "call.hangup"); enabled = 1
    })
    $page = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=5"
    $record = $page.data.list | Where-Object { $_.name -eq $targetName } | Select-Object -First 1
    $script:targetId = $record.id
    Record "建立边界目标订阅" ($save.code -eq 200 -and $null -ne $script:targetId) "id=$script:targetId"

    # E3. 跨租户隔离：另一租户看不到、读不到、改不了主租户订阅
    $script:token2 = Login $SecondLoginId $SecondPassword $SecondTenantCode
    Record "登录第二租户（$SecondTenantCode/$SecondLoginId）" $true "token 已获取"
    $secondPage = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=50" -AsSecond
    $visible = @($secondPage.data.list | Where-Object { $_.name -eq $targetName }).Count
    Record "跨租户列表隔离（第二租户看不到主租户订阅）" ($visible -eq 0) "第二租户命中 $visible 条"
    $secondDetail = Api "Get" "/itxinfei-callcenter-aster/webhook/$script:targetId" -AsSecond
    Record "跨租户详情隔离（读不到）" ($secondDetail.code -ne 200) "code=$($secondDetail.code) msg=$($secondDetail.message)"
    $secondUpdate = Api "Put" "/itxinfei-callcenter-aster/webhook/update" (@{
        id = $script:targetId; name = $targetName; url = "http://127.0.0.1:9/hack"
        secret = $Secret; events = @("call.begin"); enabled = 1
    }) -AsSecond
    Record "跨租户修改隔离（改不了）" ($secondUpdate.code -ne 200) "code=$($secondUpdate.code) msg=$($secondUpdate.message)"

    # E2a. 启用状态：真实呼入应投递到 /hook_edge
    $checkIn = Api "Post" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-in"
    Record "坐席签入（$SeatId）" (($checkIn.code -eq 200) -or ($checkIn.message -match "无需|空闲|已签入")) ($checkIn.message)
    Write-Host "等待坐席话后处理回收（35 秒）..."
    Start-Sleep -Seconds 35
    Record "触发呼入（启用路径）" (Trigger-Inbound) "raw=$script:lastTriggerOutput"
    $deadline = (Get-Date).AddSeconds(110)
    $firstCount = 0
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 5
        $lines = @(ReceiverLines '/hook_edge')
        $firstCount = $lines.Count
        $events = @($lines | ForEach-Object { if ($_ -match 'X-ITXINFEI-Event=(\S+?);') { $Matches[1] } })
        if ($events -contains 'call.hangup') { break }
    }
    Record "启用订阅收到真实事件" ($firstCount -ge 2) "收到 $firstCount 条"

    # E2b. 停用后：再触发一次不应有新增
    $disable = Api "Put" "/itxinfei-callcenter-aster/webhook/update" (@{
        id = $script:targetId; name = $targetName; url = "http://127.0.0.1:$ReceiverPort/hook_edge"
        secret = $Secret; events = @("call.begin", "call.hangup"); enabled = 0
    })
    Record "订阅停用" ($disable.code -eq 200) "enabled=0"
    Write-Host "等待坐席话后处理回收（40 秒）..."
    Start-Sleep -Seconds 40
    Record "触发呼入（停用路径）" (Trigger-Inbound) "raw=$script:lastTriggerOutput"
    Start-Sleep -Seconds 60
    $secondCount = @(ReceiverLines '/hook_edge').Count
    Record "停用订阅不再推送" ($secondCount -eq $firstCount) "停用前 $firstCount 条，停用后 $secondCount 条"

    # D. 清理
    $delete = Api "Delete" "/itxinfei-callcenter-aster/webhook/$script:targetId"
    Record "删除边界订阅" ($delete.code -eq 200) "id=$script:targetId"
    $checkOut = Api "Post" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-out"
    Record "坐席签出" ($checkOut.code -eq 200) ($checkOut.message)
    Invoke-Ssh "pkill -x sipp 2>/dev/null; echo done" | Out-Null
}
finally {
    Stop-Receiver
    $summary = "边界验收完成: $($script:checks) 项, 失败 $($script:failures)"
    Write-Host $summary
    Add-Content -Path $script:report -Value "`n$summary`n报告: $script:report" -Encoding utf8
    if ($script:failures -gt 0) { exit 1 }
}
