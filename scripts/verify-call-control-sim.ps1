param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [long]$SeatId = 114999725355000111,
    [string]$Target = "3001",
    [string]$ConsultTarget = "2002",
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    [int]$CallTimeoutSeconds = 120,
    [int]$SseWaitSeconds = 45
)

# 无真机回归：SIPp UAS 模拟 2002/3001 后，跑通外呼 -> 咨询/取消 -> 会议/结束 -> 挂断，
# 并校验 SSE 事件与收尾状态。脚本只调用 API，不启动/重启应用。
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0
$script:callId = $null
$script:sseProcess = $null
$script:sseLog = Join-Path $env:TEMP ("itxinfei-callcenter-sse-" + [guid]::NewGuid().ToString("N") + ".log")
$script:sseErr = "$script:sseLog.err"

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) {
        Write-Host "[PASS] $name — $detail" -ForegroundColor Green
    } else {
        $script:failures++
        Write-Host "[FAIL] $name — $detail" -ForegroundColor Red
    }
}

function Login {
    $basic = $ClientBasic
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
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
    $params = @{
        Uri = "$BaseUrl$path"
        Method = $method
        Headers = $headers
        SkipHttpErrorCheck = $true
        TimeoutSec = 20
    }
    if ($null -ne $body) {
        $params.Body = ($body | ConvertTo-Json -Depth 6 -Compress)
    }
    $response = Invoke-WebRequest @params
    $json = $null
    try { $json = $response.Content | ConvertFrom-Json } catch { }
    if ($response.StatusCode -ne 200 -or $null -eq $json -or $json.code -ne 200) {
        throw "$method $path 失败: status=$($response.StatusCode), body=$($response.Content)"
    }
    return $json.data
}

function Wait-Call([string]$expectedStatus, [scriptblock]$condition = $null, [int]$seconds = 20) {
    $deadline = (Get-Date).AddSeconds($seconds)
    $last = $null
    while ((Get-Date) -lt $deadline) {
        $last = Api "GET" "/itxinfei-callcenter-aster/call-control/calls/$script:callId"
        if ($last.status -eq $expectedStatus -and ($null -eq $condition -or (& $condition $last))) {
            return $last
        }
        Start-Sleep -Milliseconds 500
    }
    $detail = if ($last) { "status=$($last.status), thirdJoined=$($last.thirdJoined), detail=$($last.detail)" } else { "无响应" }
    throw "等待 $expectedStatus 超时: $detail"
}

function Assert-Call([string]$name, [string]$expectedStatus, [scriptblock]$condition = $null) {
    $call = Api "GET" "/itxinfei-callcenter-aster/call-control/calls/$script:callId"
    $ok = $call.status -eq $expectedStatus -and ($null -eq $condition -or (& $condition $call))
    Record $name $ok "status=$($call.status), endedAt=$($call.endedAt), detail=$($call.detail)"
    if (-not $ok) { throw "$name 断言失败" }
    return $call
}

function Read-SseEvents {
    if (-not (Test-Path -LiteralPath $script:sseLog)) { return @() }
    $raw = Get-Content -LiteralPath $script:sseLog -Raw -ErrorAction SilentlyContinue
    if (-not $raw) { return @() }
    $events = @()
    foreach ($block in ($raw -split "(?:\r?\n){2,}")) {
        $eventName = $null
        $dataLines = @()
        foreach ($line in ($block -split "\r?\n")) {
            if ($line -match '^event:\s*(.+)$') { $eventName = $Matches[1].Trim() }
            elseif ($line -match '^data:(.*)$') { $dataLines += $Matches[1].TrimStart() }
        }
        if (-not $eventName) { continue }
        $data = $null
        if ($dataLines.Count -gt 0) {
            try { $data = (($dataLines -join "`n") | ConvertFrom-Json) } catch { }
        }
        $events += [pscustomobject]@{ Event = $eventName; Data = $data }
    }
    return $events
}

function Wait-SseReady {
    $deadline = (Get-Date).AddSeconds(10)
    while ((Get-Date) -lt $deadline) {
        $events = Read-SseEvents
        if ($events | Where-Object { $_.Event -eq "ready" }) { return }
        Start-Sleep -Milliseconds 500
    }
    $err = if (Test-Path -LiteralPath $script:sseErr) { Get-Content -LiteralPath $script:sseErr -Raw } else { "" }
    throw "SSE 未收到 ready: $err"
}

function Close-Sse {
    if ($script:sseProcess -and -not $script:sseProcess.HasExited) {
        Stop-Process -Id $script:sseProcess.Id -Force -ErrorAction SilentlyContinue
    }
}

try {
    $script:token = Login
    Record "登录" $true "token 已获取"

    $curl = (Get-Command curl.exe -ErrorAction SilentlyContinue).Source
    if (-not $curl) { $curl = (Get-Command curl -ErrorAction SilentlyContinue).Source }
    if (-not $curl) { throw "找不到 curl，无法订阅 SSE" }

    $maxSeconds = $SseWaitSeconds + 60
    # Start-Process 的 -ArgumentList 数组不会自动给含空格的参数补引号，这里拼成一条命令行。
    $curlArgs = "-N -sS --max-time $maxSeconds -H `"Accept: text/event-stream`" -H `"Authorization: itxinfei-callcenter $($script:token)`" `"$BaseUrl/itxinfei-callcenter-aster/call-control/stream`""
    $script:sseProcess = Start-Process -FilePath $curl -ArgumentList $curlArgs `
        -RedirectStandardOutput $script:sseLog -RedirectStandardError $script:sseErr -PassThru -NoNewWindow
    Wait-SseReady
    Record "SSE 已建立" $true "收到 ready，pid=$($script:sseProcess.Id)"

    $originate = Api "POST" "/itxinfei-callcenter-aster/call-control/originate" @{
        seatId = $SeatId; target = $Target; device = "auto"; timeout = $CallTimeoutSeconds
    }
    $script:callId = $originate.callId
    if (-not $script:callId) { throw "外呼未返回 callId" }
    Record "发起外呼" $true "callId=$($script:callId), target=$Target"

    $null = Wait-Call "ANSWERED" { param($c) $c.targetChannel } 20
    $null = Assert-Call "外呼接通" "ANSWERED" { param($c) $c.targetChannel }

    $null = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/consult" @{ target = $ConsultTarget }
    $consulted = Wait-Call "CONSULTING" { param($c) [bool]$c.thirdChannel } 20
    Record "咨询已发起" $true "third=$($consulted.thirdTarget), channel=$($consulted.thirdChannel)"

    $joined = Wait-Call "CONSULTING" { param($c) [bool]$c.thirdJoined } 20
    Record "第三方向咨询接通" $true "thirdJoined=$($joined.thirdJoined)"

    $cancel = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/consult/cancel"
    $okCancel = $cancel.status -eq "ANSWERED" -and $null -eq $cancel.endedAt
    Record "取消咨询恢复双方" $okCancel "status=$($cancel.status), endedAt=$($cancel.endedAt)"
    if (-not $okCancel) { throw "取消咨询后状态不正确" }

    Start-Sleep -Seconds 2
    $null = Assert-Call "取消咨询后仍保持通话" "ANSWERED" { param($c) $null -eq $c.endedAt }

    $null = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/conference" @{ target = $ConsultTarget }
    $null = Wait-Call "CONFERENCE" { param($c) [bool]$c.thirdChannel } 20
    $conferenced = Wait-Call "CONFERENCE" { param($c) [bool]$c.thirdJoined } 20
    Record "三方会议已建立" $true "room=$($conferenced.room), thirdJoined=$($conferenced.thirdJoined)"

    $end = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/conference/end"
    $okEnd = $end.status -eq "ANSWERED" -and $null -eq $end.endedAt
    Record "结束会议恢复双方" $okEnd "status=$($end.status), endedAt=$($end.endedAt)"
    if (-not $okEnd) { throw "结束会议后状态不正确" }

    Start-Sleep -Seconds 2
    $null = Assert-Call "结束会议后仍保持通话" "ANSWERED" { param($c) $null -eq $c.endedAt }

    $hung = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/hangup"
    $okHung = $hung.status -eq "HUNGUP" -and $null -ne $hung.endedAt
    Record "最终挂断" $okHung "status=$($hung.status), endedAt=$($hung.endedAt)"
    if (-not $okHung) { throw "最终挂断状态不正确" }

    Start-Sleep -Seconds 2
    $null = Assert-Call "挂断后状态不再回弹" "HUNGUP" { param($c) $null -ne $c.endedAt }

    Start-Sleep -Seconds 1
    $events = @(Read-SseEvents)
    $callEvents = @($events | Where-Object { $_.Event -eq "call" -and $_.Data.callId -eq $script:callId })
    $types = @($callEvents | ForEach-Object { $_.Data.type })
    $expected = @{
        ORIGINATE_RESPONSE = 1; ANSWERED = 1; CONSULT = 1; THIRD_ANSWERED = 2
        THIRD_JOINED = 2; RESTORED = 2; CONFERENCE = 1; HUNGUP = 1
    }
    foreach ($type in $expected.Keys) {
        $count = @($types | Where-Object { $_ -eq $type }).Count
        Record "SSE 事件 $type" ($count -eq $expected[$type]) "count=$count, expected=$($expected[$type])"
    }

    $hungupCount = @($types | Where-Object { $_ -eq "HUNGUP" }).Count
    Record "SSE 只有最终一次 HUNGUP" ($hungupCount -eq 1) "count=$hungupCount"
    Record "SSE 取消咨询后出现 RESTORED" (@($types | Where-Object { $_ -eq "RESTORED" }).Count -ge 2) "count=$(@($types | Where-Object { $_ -eq "RESTORED" }).Count)"

    # 第二通：咨询完成后坐席退出，客户与第三方留在会议；再按 callId 结束残留会议。
    $firstCallId = $script:callId
    $script:callId = $null
    $transferOriginate = Api "POST" "/itxinfei-callcenter-aster/call-control/originate" @{
        seatId = $SeatId; target = $Target; device = "auto"; timeout = $CallTimeoutSeconds
    }
    $script:callId = $transferOriginate.callId
    if (-not $script:callId) { throw "咨询完成场景外呼未返回 callId" }
    Record "咨询完成场景外呼" $true "callId=$($script:callId)"

    $null = Wait-Call "ANSWERED" { param($c) $c.targetChannel } 20
    $null = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/consult" @{ target = $ConsultTarget }
    $null = Wait-Call "CONSULTING" { param($c) [bool]$c.thirdChannel } 20
    $null = Wait-Call "CONSULTING" { param($c) [bool]$c.thirdJoined } 20

    $transferred = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/consult/complete"
    $okTransferred = $transferred.status -eq "TRANSFERRED"
    Record "咨询完成转接" $okTransferred "status=$($transferred.status), detail=$($transferred.detail)"
    if (-not $okTransferred) { throw "咨询完成后状态不是 TRANSFERRED" }

    Start-Sleep -Seconds 2
    $null = Assert-Call "转接后客户与第三方仍在会议" "TRANSFERRED"

    $hungTransfer = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/hangup"
    $okHungTransfer = $hungTransfer.status -eq "HUNGUP" -and $null -ne $hungTransfer.endedAt
    Record "结束转接残留会议" $okHungTransfer "status=$($hungTransfer.status), endedAt=$($hungTransfer.endedAt)"
    if (-not $okHungTransfer) { throw "转接后无法结束残留会议" }

    Start-Sleep -Seconds 2
    $null = Assert-Call "转接挂断后状态不再回弹" "HUNGUP" { param($c) $null -ne $c.endedAt }

    $transferEvents = @(Read-SseEvents | Where-Object { $_.Event -eq "call" -and $_.Data.callId -eq $script:callId })
    $transferTypes = @($transferEvents | ForEach-Object { $_.Data.type })
    foreach ($type in @("CONSULT", "THIRD_JOINED", "TRANSFERRED", "HUNGUP")) {
        Record "咨询完成 SSE $type" ($transferTypes -contains $type) "count=$(@($transferTypes | Where-Object { $_ -eq $type }).Count)"
    }
    $transferHungup = @($transferTypes | Where-Object { $_ -eq "HUNGUP" }).Count
    Record "咨询完成只有收尾一次 HUNGUP" ($transferHungup -eq 1) "count=$transferHungup"
    Record "咨询完成不应出现 RESTORED" (-not ($transferTypes -contains "RESTORED")) "count=$(@($transferTypes | Where-Object { $_ -eq "RESTORED" }).Count)"
}
catch {
    Record "验收中断" $false $_.Exception.Message
    if ($script:callId) {
        try {
            $null = Api "POST" "/itxinfei-callcenter-aster/call-control/$($script:callId)/hangup"
            Write-Host "[CLEAN] 已补挂断 callId=$($script:callId)" -ForegroundColor Yellow
        } catch {
            Write-Host "[CLEAN] 补挂断失败: $($_.Exception.Message)" -ForegroundColor Yellow
        }
    }
}
finally {
    Close-Sse
    if ($script:failures -gt 0) {
        if (Test-Path -LiteralPath $script:sseLog) { Write-Host "[SSE] 原始日志: $($script:sseLog)" }
        if (Test-Path -LiteralPath $script:sseErr) {
            $err = Get-Content -LiteralPath $script:sseErr -Raw
            if ($err) { Write-Host "[SSE] stderr: $err" }
        }
        exit 1
    }
    Remove-Item -LiteralPath $script:sseLog, $script:sseErr -Force -ErrorAction SilentlyContinue
    Write-Host "验收通过: $($script:checks) 项，callIds=$firstCallId,$($script:callId)"
    exit 0
}
