param(
    [string]$BootBase = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    [int]$ReceiverPort = 8899,
    [string]$Secret = "itxinfei-callcenter-webhook-test",
    [long]$SummaryCallId = 115295412103000123,
    [switch]$DoTranscript,
    [long]$TranscriptCallId = 0,
    [string]$TranscriptRecordId = "",
    [string]$WavPath = ""
)

# Webhook 新增事件（call.summary.ready / call.transcript.ready）真机验收：
#   1. 建订阅（两个新事件）→ 本机接收端；
#   2. 摘要：调 POST /summary/regenerate/{callId} 用一通有对话文本的历史通话真实生成 → 收到 call.summary.ready；
#   3. 转写（-DoTranscript）：把录音 wav 通过 POST /record/upload 按 recordId 回传（与 Asterisk curl 同一入口）
#      → 服务端关联通话并触发 ASR → 收到 call.transcript.ready；
#   4. 校验签名（接收端对原始报文即时验签）、data 关键字段、投递日志，清理订阅。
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
$script:report = Join-Path $logDir "verify-webhook-events-$stamp.md"
$receiverLog = Join-Path $logDir "webhook-receiver-events.log"

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
    Add-Content -Path $script:report -Value "- $(if ($ok) {'[PASS]'} else {'[FAIL]'}) $name — $detail" -Encoding utf8
}

# 前置条件不满足（如本机未配置大模型 Key）时记 SKIP：不计失败、不中断，避免环境缺口误报为缺陷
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

function ReceiverLines([string]$PathFilter = '/hook') {
    if (Test-Path $receiverLog) {
        return @(Get-Content $receiverLog | Where-Object { $_ -match '\|POST\|' -and (!$PathFilter -or $_ -match [regex]::Escape($PathFilter)) })
    }
    return @()
}

# 解析接收端日志行：正文 + 签名头 + 事件 + 接收端对原始报文的即时验签结论。
function Parse-ReceiverLine([string]$line) {
    $verify = ''
    $m = [regex]::Match($line, '\|verify=(OK|FAIL)\|hdrSig=([^|]*)\|localSign=sha256=[0-9a-f]+\s*$')
    if ($m.Success) {
        $verify = $m.Groups[1].Value
        $line = $line.Substring(0, $m.Index)
    }
    $parts = $line -split '(?<!\\)\|'
    if ($parts.Count -lt 5) { return $null }
    $body = ($parts[4..($parts.Count - 1)] -join '|')
    $body = $body -replace '\\\|', '|' -replace '\\n', "`n" -replace '\\r', "`r"
    $sig = ($parts[3] -split '; ' | Where-Object { $_.StartsWith('X-ITXINFEI-Signature=') }) -replace 'X-ITXINFEI-Signature=', ''
    $event = ($parts[3] -split '; ' | Where-Object { $_.StartsWith('X-ITXINFEI-Event=') }) -replace 'X-ITXINFEI-Event=', ''
    return [pscustomobject]@{ Body = $body; Signature = ($sig -join ''); Event = ($event -join ''); Verify = $verify }
}

try {
    $script:token = Login
    Record "登录" $true "token 已获取"
    if (-not (Start-Receiver)) { throw "接收端启动失败（端口 $ReceiverPort）" }
    Record "接收端就绪" $true "http://127.0.0.1:$ReceiverPort log=$receiverLog"

    # 清残留 + 建订阅（两个新事件一起订，便于一次接收）
    for ($round = 0; $round -lt 10; $round++) {
        $oldPage = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=50"
        $old = @($oldPage.data.list | Where-Object { $_.name -like "验收-新事件-*" })
        if ($old.Count -eq 0) { break }
        foreach ($item in $old) { Api "Delete" "/itxinfei-callcenter-aster/webhook/$($item.id)" | Out-Null }
    }
    $save = Api "Post" "/itxinfei-callcenter-aster/webhook/save" (@{
        name = "验收-新事件-$stamp"; url = "http://127.0.0.1:$ReceiverPort/hook"; secret = $Secret
        events = @("call.summary.ready", "call.transcript.ready"); enabled = 1
    })
    $page = Api "Get" "/itxinfei-callcenter-aster/webhook/page?pageNum=1&pageSize=5"
    $record = $page.data.list | Where-Object { $_.name -eq "验收-新事件-$stamp" } | Select-Object -First 1
    $script:webhookId = $record.id
    Record "保存订阅（call.summary.ready + call.transcript.ready）" ($save.code -eq 200 -and $null -ne $script:webhookId) "id=$script:webhookId"

    # 1. 摘要事件
    $regen = Api "Post" "/itxinfei-callcenter-aster/summary/regenerate/$SummaryCallId"
    Record "触发生成摘要" ($regen.code -eq 200) "code=$($regen.code) callId=$SummaryCallId"

    $deadline = (Get-Date).AddSeconds(120)
    $summaryLine = $null
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 5
        foreach ($line in ReceiverLines) {
            $item = Parse-ReceiverLine $line
            if ($item -and $item.Event -eq 'call.summary.ready') { $summaryLine = $item; break }
        }
        if ($summaryLine) { break }
    }
    # 本机没有配置任何大模型 Key 时，服务端会跳过摘要生成（连 ChatClient 都不装载），
    # 此时收不到 call.summary.ready 属预期环境缺口，记 SKIP 而不是 FAIL。
    $hasLlmKey = (-not [string]::IsNullOrWhiteSpace($env:DASHSCOPE_API_KEY)) -or `
        (-not [string]::IsNullOrWhiteSpace($env:DEEPSEEK_API_KEY))
    if ($null -eq $summaryLine -and -not $hasLlmKey) {
        RecordReach "收到 call.summary.ready" $false "本机无 LLM Key（DASHSCOPE/DEEPSEEK），服务端跳过摘要生成" $true
        RecordReach "摘要 payload data 校验" $false "同上，缺 LLM Key 前置" $true
        RecordReach "摘要报文签名（接收端即时验签）" $false "同上，缺 LLM Key 前置" $true
    } else {
        Record "收到 call.summary.ready" ($null -ne $summaryLine) "等待至 $(if ($summaryLine) { '已收到' } else { '超时' })"
        if ($summaryLine) {
            $payload = $summaryLine.Body | ConvertFrom-Json
            $dataOk = $payload.data.callId -eq "$SummaryCallId" -and -not [string]::IsNullOrWhiteSpace([string]$payload.data.summary)
            Record "摘要 payload data 校验" $dataOk (
                "callId=$($payload.data.callId) intentLevel=$($payload.data.intentLevel) intentLabel=$($payload.data.intentLabel) summaryLen=$($payload.data.summary.ToString().Length)")
            Record "摘要报文签名（接收端即时验签）" ($summaryLine.Verify -eq 'OK') (
                "event=$($summaryLine.Event) sig=$($summaryLine.Signature)")
        }
    }

    # 2. 转写事件（可选）
    if ($DoTranscript) {
        if ($TranscriptCallId -le 0 -or [string]::IsNullOrWhiteSpace($TranscriptRecordId) -or !(Test-Path $WavPath)) {
            Record "转写前置检查" $false "需要 -TranscriptCallId / -TranscriptRecordId / -WavPath（存在的 wav）"
        } else {
            $upload = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-aster/record/upload?recordId=$TranscriptRecordId" `
                -Method Post -Headers @{ "Authorization" = "itxinfei-callcenter $script:token" } `
                -Form @{ file = Get-Item $WavPath } -SkipHttpErrorCheck -TimeoutSec 120
            $uploadJson = $upload.Content | ConvertFrom-Json
            Record "录音回传（/record/upload）" ($upload.StatusCode -eq 200 -and $uploadJson.code -eq 200) (
                "status=$($upload.StatusCode) code=$($uploadJson.code) msg=$($uploadJson.message)")

            $deadline = (Get-Date).AddSeconds(180)
            $transcriptLine = $null
            while ((Get-Date) -lt $deadline) {
                Start-Sleep -Seconds 5
                foreach ($line in ReceiverLines) {
                    $item = Parse-ReceiverLine $line
                    if ($item -and $item.Event -eq 'call.transcript.ready') { $transcriptLine = $item; break }
                }
                if ($transcriptLine) { break }
            }
            Record "收到 call.transcript.ready" ($null -ne $transcriptLine) "等待至 $(if ($transcriptLine) { '已收到' } else { '超时' })"
            if ($transcriptLine) {
                $payload = $transcriptLine.Body | ConvertFrom-Json
                $dataOk = $payload.data.callId -eq "$TranscriptCallId" -and $payload.data.fileId
                Record "转写 payload data 校验" $dataOk (
                    "callId=$($payload.data.callId) fileId=$($payload.data.fileId) engine=$($payload.data.engine) sentenceCount=$($payload.data.sentenceCount)")
                Record "转写报文签名（接收端即时验签）" ($transcriptLine.Verify -eq 'OK') (
                    "event=$($transcriptLine.Event) sig=$($transcriptLine.Signature)")
            }
        }
    }

    # 投递日志
    $logPage = Api "Get" "/itxinfei-callcenter-aster/webhook/log/page?webhookId=$script:webhookId&pageNum=1&pageSize=20"
    $successCount = @($logPage.data.list | Where-Object { $_.success -eq 1 }).Count
    $received = @(ReceiverLines).Count
    Record "投递记录落库且成功" ($logPage.data.total -eq $received -and $successCount -eq $logPage.data.total) (
        "total=$($logPage.data.total) success=$successCount 实收=$received")

    $delete = Api "Delete" "/itxinfei-callcenter-aster/webhook/$script:webhookId"
    Record "删除测试订阅" ($delete.code -eq 200) "id=$script:webhookId"
}
catch {
    Record "验收中断" $false $_.Exception.Message
}
finally {
    Stop-Receiver
    Add-Content -Path $script:report -Value "`n验收完成: $script:checks 项, 失败 $script:failures" -Encoding utf8
    if ($script:failures -gt 0) { exit 1 }
    Write-Host "Webhook 新事件验收通过: $script:checks 项" -ForegroundColor Green
    exit 0
}
