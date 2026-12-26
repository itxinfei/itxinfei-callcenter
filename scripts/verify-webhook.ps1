param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '' }),
    [string]$Container = "asterisk",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '' }),
    [string]$BootBase = "http://127.0.0.1:9010",
    [long]$SeatId = 115000465890000105,
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    [int]$ReceiverPort = 8899,
    [string]$Secret = "itxinfei-callcenter-webhook-test"
)

# Webhook 事件订阅真机验收：
#   A. 测试推送接口直推一条 → 校验响应与签名；
#   B. 保存订阅指向本机接收端 → 真实呼入产生 queue.join/leave、call.begin/hangup → 校验投递、签名、日志页；
#   C. 对端不可达 → 日志页出现 success=0；
#   D. 删除测试订阅，清理接收端进程。
# 命令一律走 base64 脚本传输，绕开 Windows ssh 的嵌套引号剥除。
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_VM_PASSWORD', 'ITXINFEI_CALLCENTER_DB_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0
$script:token = $null
$script:receiverProc = $null
$script:webhookId = $null

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$logDir = Join-Path $PSScriptRoot "logs"
if (!(Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }
$script:report = Join-Path $logDir "verify-webhook-$stamp.md"
$receiverLog = Join-Path $logDir "webhook-receiver-verify.log"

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

function Invoke-MysqlScript([string]$sql) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sh; docker cp /tmp/q.sh mysql:/tmp/q.sh; docker exec mysql sh /tmp/q.sh"
}

function Login {
    # 认证客户端头：按当前工作区/新构建 jar 的口径用 itxinfei-callcenter-auth
    # （master 旧 jar 曾认 jpower-auth，20:31 重编后已统一到 itxinfei-callcenter-auth）
    $basic = $ClientBasic
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $response = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 20
    $json = $response.Content | ConvertFrom-Json
    if ($response.StatusCode -ne 200 -or $json.code -ne 200 -or -not $json.data.accessToken) {
        throw "登录失败: status=$($response.StatusCode), body=$($response.Content)"
    }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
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
    } catch {
        return $false
    }
}

function Stop-Receiver {
    if ($script:receiverProc -and !$script:receiverProc.HasExited) {
        Stop-Process -Id $script:receiverProc.Id -Force -ErrorAction SilentlyContinue
    }
}

function ReceiverLines([string]$PathFilter = "") {
    if (Test-Path $receiverLog) {
        return @(Get-Content $receiverLog | Where-Object { $_ -match '\|POST\|' -and (!$PathFilter -or $_ -match [regex]::Escape($PathFilter)) })
    }
    return @()
}

function Verify-Sign([string]$body, [string]$signatureHeader) {
    if (!$signatureHeader -or !$signatureHeader.StartsWith("sha256=")) { return $false }
    $expected = $signatureHeader.Substring(7)
    $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($Secret))
    $actual = ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($body)) | ForEach-Object { $_.ToString('x2') }) -join ''
    return $actual -eq $expected
}

# 从接收端日志行取 正文（最后一段）、签名头、接收端即时验签结论。
# 正文里的 \| \n \r 是接收端写入时的转义，这里还原成原始字节文本；
# 行尾的 |verify=OK/FAIL|hdrSig=...|localSign=... 由接收端对原始 body 直接验签后追加。
function Parse-ReceiverLine([string]$line) {
    $verify = ''
    $m = [regex]::Match($line, '\|verify=(OK|FAIL)\|hdrSig=([^|]*)\|localSign=sha256=[0-9a-f]+\s*$')
    if ($m.Success) {
        $verify = $m.Groups[1].Value
        $line = $line.Substring(0, $m.Index)
    }
    # 只按「未转义」的竖线切分，body 内部的 \| 不参与分段
    $parts = $line -split '(?<!\\)\|'
    if ($parts.Count -lt 5) { return $null }
    $body = ($parts[4..($parts.Count - 1)] -join '|')
    $body = $body -replace '\\\|', '|' -replace '\\n', "`n" -replace '\\r', "`r"
    $sig = ($parts[3] -split '; ' | Where-Object { $_.StartsWith('X-ITXINFEI-Signature=') }) -replace 'X-ITXINFEI-Signature=', ''
    $event = ($parts[3] -split '; ' | Where-Object { $_.StartsWith('X-ITXINFEI-Event=') }) -replace 'X-ITXINFEI-Event=', ''
    return [pscustomobject]@{ Body = $body; Signature = ($sig -join ''); Event = ($event -join ''); Verify = $verify }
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
    # 0. 前置
    $script:token = Login
    Record "登录" $true "token 已获取"
    if (-not (Start-Receiver)) { throw "接收端启动失败（端口 $ReceiverPort）" }
    Record "接收端就绪" $true "http://127.0.0.1:$ReceiverPort log=$receiverLog"

    # A. 测试推送：不依赖订阅，直接推一条
    $test = Api "Post" "/itxinfei-callcenter-aster/webhook/test" (@{
        url = "http://127.0.0.1:$ReceiverPort/test"; secret = $Secret; event = "test"
    })
    Start-Sleep -Seconds 2
    $testLines = @(ReceiverLines | Where-Object { $_ -match '\|/test\|' })
    Record "试推接口返回成功" ($test.code -eq 200 -and $test.data.success -eq $true) (
        "code=$($test.code) success=$($test.data.success) status=$($test.data.statusCode) costMs=$($test.data.costMs)")
    Record "试推报文被接收" ($testLines.Count -ge 1) "收到 $($testLines.Count) 条"
    $parsed = Parse-ReceiverLine $testLines[-1]
    Record "试推签名校验（HmacSHA256）" (Verify-Sign $parsed.Body $parsed.Signature) ("event=$($parsed.Event) sig=$($parsed.Signature)")

    # B. 保存订阅 + 真实事件
    # 先清掉历次中断残留的验收订阅（按名字前缀），保证可重复运行
    $cleaned = 0
    for ($round = 0; $round -lt 10; $round++) {
        $oldPage = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=50"
        $old = @($oldPage.data.list | Where-Object { $_.name -like "验收-回调-*" })
        if ($old.Count -eq 0) { break }
        foreach ($item in $old) { Api "Delete" "/itxinfei-callcenter-aster/webhook/$($item.id)" | Out-Null; $cleaned++ }
    }
    Record "清理历史验收订阅" $true "删除 $cleaned 条"

    $save = Api "Post" "/itxinfei-callcenter-aster/webhook/save" (@{
        name = "验收-回调-$stamp"; url = "http://127.0.0.1:$ReceiverPort/hook"; secret = $Secret
        events = @("queue.join", "queue.leave", "call.begin", "call.hangup"); enabled = 1
    })
    $page = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=5"
    $record = $page.data.list | Where-Object { $_.name -eq "验收-回调-$stamp" } | Select-Object -First 1
    $script:webhookId = $record.id
    Record "保存订阅" ($save.code -eq 200 -and $null -ne $script:webhookId) "id=$script:webhookId"

    $checkIn = Api "Post" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-in"
    Record "坐席签入（$SeatId）" (($checkIn.code -eq 200) -or ($checkIn.message -match "无需|空闲|已签入")) ($checkIn.message)

    # 上一通话后处理回收（acw 30s），否则坐席不空闲会导致本次呼入无人接
    Write-Host "等待坐席话后处理回收（35 秒）..."
    Start-Sleep -Seconds 35

    Record "触发真实呼入" (Trigger-Inbound) "raw=$script:lastTriggerOutput"

    # 等投递：AGI 全流程 ~64s，投递异步，最多等 100s 看到 call.hangup。只看 /hook，避免混入试推的 /test。
    $deadline = (Get-Date).AddSeconds(110)
    $eventsSeen = @{}
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 5
        foreach ($line in ReceiverLines '/hook') {
            $item = Parse-ReceiverLine $line
            if ($item -and $item.Event -and !$eventsSeen.ContainsKey($item.Event)) {
                $eventsSeen[$item.Event] = $item
            }
        }
        if ($eventsSeen.ContainsKey('call.hangup')) { break }
    }
    # 坐席直达路由不会产生 queue.*，这里以必有事件为准，queue.* 仅作展示
    $hasBegin = $eventsSeen.ContainsKey('call.begin')
    $hasHangup = $eventsSeen.ContainsKey('call.hangup')
    Record "真实事件投递（call.begin + call.hangup）" ($hasBegin -and $hasHangup) ("收到 " + ($eventsSeen.Keys -join ','))
# 判据只用「接收端对原始报文的即时验签」——它不受日志转义/还原影响，是金标准。
# 本地复算读的是转义后文本，存在已知伪影，仅作参考展示，不作为通过条件。
$noTag = @($eventsSeen.Values | Where-Object { -not $_.Verify })
$badPeer = @($eventsSeen.Values | Where-Object { $_.Verify -and $_.Verify -ne 'OK' })
$badLocal = @($eventsSeen.Values | Where-Object { !(Verify-Sign $_.Body $_.Signature) })
Record "真实事件签名全部通过（接收端对原始报文验签）" ($eventsSeen.Count -gt 0 -and $noTag.Count -eq 0 -and $badPeer.Count -eq 0) ("共 $($eventsSeen.Count) 条；接收端验签失败 $($badPeer.Count) 条（本地复算差异 $($badLocal.Count) 条系日志转义还原伪影，不作判据）")

    # 日志页：条数与收到的一致，且全部成功
    $logPage = Api "Get" "/itxinfei-callcenter-aster/webhook/log/page?webhookId=$script:webhookId&pageNum=1&pageSize=20"
    $successCount = @($logPage.data.list | Where-Object { $_.success -eq 1 }).Count
    Record "投递记录落库且成功" ($logPage.data.total -eq $eventsSeen.Count -and $successCount -eq $logPage.data.total) (
        "total=$($logPage.data.total) success=$successCount 实收=$($eventsSeen.Count)")

    # C. 对端不可达 → 失败也要留痕
    $update = Api "Put" "/itxinfei-callcenter-aster/webhook/update" (@{
        id = $script:webhookId; name = "验收-回调-$stamp"; url = "http://127.0.0.1:9/unreachable"
        secret = $Secret; events = @("call.begin", "call.hangup"); enabled = 1
    })
    Record "改订阅为不可达地址" ($update.code -eq 200) "url=http://127.0.0.1:9/unreachable"
    $linesBeforeC = (ReceiverLines).Count
    Record "再次触发呼入（失败路径）" (Trigger-Inbound) "raw=$script:lastTriggerOutput"
    $deadline = (Get-Date).AddSeconds(100)
    $failTotal = 0
    $diagDone = $false
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 5
        $logPage = Api "Get" "/itxinfei-callcenter-aster/webhook/log/page?webhookId=$script:webhookId&pageNum=1&pageSize=20"
        $failTotal = @($logPage.data.list | Where-Object { $_.success -eq 0 }).Count
        if ($failTotal -ge 1) { break }
        # 不可达地址却仍收到报文，说明 url 更新没生效，及时打印诊断
        if (!$diagDone -and (@(ReceiverLines '/hook').Count -gt $linesBeforeC)) {
            Write-Host "[diag] 不可达地址仍收到报文，url 更新可能未生效"
            $diagDone = $true
        }
    }
    Record "失败投递留痕（success=0）" ($failTotal -ge 1) (
        "success=0 记录 $failTotal 条, total=$($logPage.data.total), 接收端新增=$(@(ReceiverLines '/hook').Count - $linesBeforeC)")

    # D. 清理：删除订阅 + 签出坐席 + 杀 sipp
    $delete = Api "Delete" "/itxinfei-callcenter-aster/webhook/$script:webhookId"
    Record "删除测试订阅" ($delete.code -eq 200) "id=$script:webhookId"
    for ($i = 0; $i -lt 12; $i++) {
        $checkOut = Api "Post" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-out"
        if ($checkOut.code -eq 200) { break }
        Start-Sleep -Seconds 5
    }
    Record "坐席签出" ($checkOut.code -eq 200) ($checkOut.message)
    Invoke-Ssh "pkill -f inbound_uac.xml || true" | Out-Null
}
catch {
    Record "验收中断" $false $_.Exception.Message
}
finally {
    Stop-Receiver
    Add-Content -Path $script:report -Value "`n验收完成: $script:checks 项, 失败 $script:failures" -Encoding utf8
    if ($script:failures -gt 0) { exit 1 }
    Write-Host "Webhook 验收通过: $script:checks 项" -ForegroundColor Green
    exit 0
}
