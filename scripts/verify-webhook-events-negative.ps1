param(
    [string]$BootBase = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    [int]$ReceiverPort = 8899,
    [string]$Secret = "itxinfei-callcenter-webhook-test",
    # 未接通通话：摘要服务应提前 return，不发 call.summary.ready
    [long]$SummaryCallId = 2037581317971955713,
    # 占位录音（hex recordId、无明细、无转写行）：回传静音 wav 触发 ASR
    [long]$TranscriptCallId = 116066982193000184,
    [string]$TranscriptRecordId = "6b1416b108036255427757e7",
    [string]$WavPath = ""
)

# Webhook 新事件负路径验收：事件「不该发的时候不能发」。
#   1. 未接通通话调 /summary/regenerate → 服务跳过生成，接收端不得收到 call.summary.ready；
#   2. 把静音 wav 通过 /record/upload 回传到占位录音通话 → ASR 空文本/失败，接收端不得收到 call.transcript.ready；
#   3. 两条路径都不应产生任何成功投递（call_webhook_log 零新增）。
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0
$script:token = $null
$script:receiverProc = $null
$script:webhookId = $null
$script:skips = 0

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$logDir = Join-Path $PSScriptRoot "logs"
if (!(Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }
$script:report = Join-Path $logDir "verify-webhook-events-negative-$stamp.md"
$receiverLog = Join-Path $logDir "webhook-receiver-events-neg.log"

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
    Add-Content -Path $script:report -Value "- $(if ($ok) {'[PASS]'} else {'[FAIL]'}) $name — $detail" -Encoding utf8
}

# 前置条件不满足（如未提供静音 wav 素材）时记 SKIP：不计失败、不中断，避免环境缺口误报为缺陷
function RecordReach([string]$name, [bool]$ok, [string]$detail, [bool]$unreachable) {
    if ($unreachable) {
        $script:skips++
        Write-Host "[SKIP] $name — $detail" -ForegroundColor Yellow
        Add-Content -Path $script:report -Value "- [SKIP] $name — $detail" -Encoding utf8
    } else {
        Record $name $ok $detail
    }
}

function Login {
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
    $params = @{ Uri = "$BootBase$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true; TimeoutSec = 60 }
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

function HookLines {
    if (Test-Path $receiverLog) {
        return @(Get-Content $receiverLog | Where-Object { $_ -match '\|POST\|.*\|/hook\|' })
    }
    return @()
}

function Count-Event([string]$event) {
    $n = 0
    foreach ($line in HookLines) {
        if ($line -match [regex]::Escape("|X-ITXINFEI-Event=$event;")) { $n++ }
    }
    return $n
}

try {
    $script:token = Login
    Record "登录" $true "token 已获取"
    if (-not (Start-Receiver)) { throw "接收端启动失败（端口 $ReceiverPort）" }
    Record "接收端就绪" $true "http://127.0.0.1:$ReceiverPort log=$receiverLog"

    for ($round = 0; $round -lt 10; $round++) {
        $oldPage = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=50"
        $old = @($oldPage.data.list | Where-Object { $_.name -like "验收-新事件负路径-*" })
        if ($old.Count -eq 0) { break }
        foreach ($item in $old) { Api "Delete" "/itxinfei-callcenter-aster/webhook/$($item.id)" | Out-Null }
    }
    $save = Api "Post" "/itxinfei-callcenter-aster/webhook/save" (@{
        name = "验收-新事件负路径-$stamp"; url = "http://127.0.0.1:$ReceiverPort/hook"; secret = $Secret
        events = @("call.summary.ready", "call.transcript.ready"); enabled = 1
    })
    $page = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=5"
    $record = $page.data.list | Where-Object { $_.name -eq "验收-新事件负路径-$stamp" } | Select-Object -First 1
    $script:webhookId = $record.id
    Record "保存订阅（call.summary.ready + call.transcript.ready）" ($save.code -eq 200 -and $null -ne $script:webhookId) "id=$script:webhookId"

    # 1. 摘要负路径：未接通 → 不发布
    $before = @(HookLines).Count
    $regen = Api "Post" "/itxinfei-callcenter-aster/summary/regenerate/$SummaryCallId"
    Record "对未接通通话触发 regenerate（接口应返回 200）" ($regen.code -eq 200) "code=$($regen.code) callId=$SummaryCallId"
    Start-Sleep -Seconds 30
    $negSummary = Count-Event 'call.summary.ready'
    Record "未接通不发布 call.summary.ready" ($negSummary -eq 0) "收到 $negSummary 条（应为 0），期间 hook 行总数 $(@(HookLines).Count)"

    # 2. 转写负路径：静音 → ASR 空/失败 → 不发布
    if ([string]::IsNullOrWhiteSpace($WavPath) -or !(Test-Path $WavPath)) {
        # 没有静音 wav 素材就无法构造 ASR 空结果场景，记 SKIP 而不是 FAIL
        RecordReach "转写负路径前置检查" $false "缺少 -WavPath（静音 wav）" $true
        RecordReach "静音录音回传（/record/upload）" $false "缺 -WavPath 前置" $true
        RecordReach "静音不发布 call.transcript.ready" $false "缺 -WavPath 前置" $true
    } else {
        $upload = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-aster/record/upload?recordId=$TranscriptRecordId" `
            -Method Post -Headers @{ "Authorization" = "itxinfei-callcenter $script:token" } `
            -Form @{ file = Get-Item $WavPath } -SkipHttpErrorCheck -TimeoutSec 120
        $uploadJson = $upload.Content | ConvertFrom-Json
        Record "静音录音回传（/record/upload）" ($upload.StatusCode -eq 200 -and $uploadJson.code -eq 200) (
            "status=$($upload.StatusCode) code=$($uploadJson.code)")
        Start-Sleep -Seconds 120
        $negTranscript = Count-Event 'call.transcript.ready'
        Record "静音不发布 call.transcript.ready" ($negTranscript -eq 0) "收到 $negTranscript 条（应为 0），期间 hook 行总数 $(@(HookLines).Count)"
    }

    $total = @(HookLines).Count - $before
    $logPage = Api "Get" "/itxinfei-callcenter-aster/webhook/log/page?webhookId=$script:webhookId&pageNum=1&pageSize=20"
    Record "负路径全程零投递" ($logPage.data.total -eq 0 -and $total -eq 0) (
        "订阅日志 total=$($logPage.data.total) 实收 hook=$total")

    $delete = Api "Delete" "/itxinfei-callcenter-aster/webhook/$script:webhookId"
    Record "删除测试订阅" ($delete.code -eq 200) "id=$script:webhookId"
}
catch {
    Record "负路径验收中断" $false $_.Exception.Message
}
finally {
    Stop-Receiver
    Add-Content -Path $script:report -Value "`n验收完成: $script:checks 项, 失败 $script:failures, 跳过 $script:skips" -Encoding utf8
    if ($script:failures -gt 0) { exit 1 }
    Write-Host "Webhook 新事件负路径验收通过: $script:checks 项, 跳过 $script:skips 项" -ForegroundColor Green
    exit 0
}
