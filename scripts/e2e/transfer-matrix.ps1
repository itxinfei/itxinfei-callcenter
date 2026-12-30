# 转人工（transfer 节点）回归 —— 没有真实坐席也能验
#
# 原理：IVR 流程里放一个 transfer 节点（queue=<真实队列>, ringTime=N），外呼号码走 01（UAS 接听 15 秒），
# 机器人接通后进队列排队。队列里坐席是否在线决定两条分支：
#   - 坐席不在线 → 排队 ringTime 秒后 ABANDONED=TRUE → 走 unThrough，落会话消息「转接人工：失败」，话单 is_transfer=0
#   - 坐席在线接听 → ABANDONED 非 TRUE  → 走 through，落「转接人工：成功」+ 坐席腿记录（call_transfer_info）+ 评价
#
# 号码后两位决定 UAS 结局：01=接听 15 秒
# 前置：后端 boot（默认 9010）、Asterisk 在跑、仿真线路存在、队列已配置且坐席未签入
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/transfer-matrix.ps1                     # 验未接通分支
#   pwsh -NoProfile -File scripts/e2e/transfer-matrix.ps1 -SeatOnline         # 坐席已在 MicroSIP 注册签入后，验接通分支
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$TrunkName = "UAS 矩阵仿真线路",
    [string]$QueueName = "t000001_tenant1_queue",
    [int]$RingTime = 8,
    [switch]$SeatOnline,
    [switch]$KeepArtifacts
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-transfer"
$null = New-Item -ItemType Directory -Path $artifactDir -Force

function Step([string]$t) { Write-Host "`n== $t" -ForegroundColor Cyan }
function Ok([string]$n, [string]$d) { $script:pass++; Write-Host "[PASS] $n — $d" -ForegroundColor Green }
function Bad([string]$n, [string]$d) { $script:fail++; Write-Host "[FAIL] $n — $d" -ForegroundColor Red }
function Info([string]$d) { Write-Host "       $d" -ForegroundColor Gray }

function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $json = (Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck).Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录失败: code=$($json.code) msg=$($json.message)" }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null, [switch]$AllowFail) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 12) }
    $json = (Invoke-WebRequest @params).Content | ConvertFrom-Json
    if ($json.code -ne 200) { if ($AllowFail) { return $null }; throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

function PageList($d) { if ($null -eq $d) { return @() }; if ($d.list) { return $d.list }; if ($d.records) { return $d.records }; return @() }

# ------------------------------------------------------------ 0. 前置
Step "0. 登录与前置校验"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Info "登录成功"

$trunks = PageList (Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100")
$trunk = $trunks | Where-Object { $_.name -eq $TrunkName } | Select-Object -First 1
if (-not $trunk) { throw "找不到线路：$TrunkName" }
$endpoint = $trunk.endpoint
Info "线路：$($trunk.name) endpoint=$endpoint"

# ------------------------------------------------------------ 1. 建测试流程（start → transfer → end）
Step "1. 建转人工测试流程"
$stamp = Get-Date -Format "MMddHHmmss"
$routeCode = "tr-matrix-$stamp"
$flow = @(
    @{ code = "s1"; name = "开始"; type = "start"; nextNode = "tr1"; asr = "dashscope"; tts = "dashscope" },
    @{ code = "tr1"; name = "转人工"; type = "transfer"; queueName = $QueueName; ringTime = $RingTime;
        through = @{ nextNode = "end" }; unThrough = @{ nextNode = "end" } }
)
$routeId = Api "POST" "/itxinfei-callcenter-aster/ivr-flow" @{
    routeCode = $routeCode; routeName = "转人工回归$stamp"; process = 2; priority = 5; status = $true; type = 1; flow = $flow
}
Info "流程 id=$routeId queue=$QueueName ringTime=$RingTime"

# ------------------------------------------------------------ 2. 建任务并呼出
Step "2. 建任务并呼出"
$taskName = "转人工回归-" + (Get-Date -Format "MMddHHmmss")
$null = Api "POST" "/itxinfei-callcenter-aster/outbound" @{
    name = $taskName; priorities = 1; restSeconds = 0; startWay = 1; times = @("00:00-23:59");
    weeks = @(1, 2, 3, 4, 5, 6, 7); isWeekend = $false; robotNum = 1; agentRouteId = $routeId;
    lineId = $endpoint; isReCall = $false; isDuplicates = $true
}
$task = (PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) |
    Where-Object { $_.name -eq $taskName } | Select-Object -First 1
if (-not $task) { throw "任务创建后查不到：$taskName" }
Info "任务 id=$($task.id)"

$phone = "139" + (Get-Date -Format "HHmmss") + "01"
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones" @{ phones = $phone }
Info "导入号码 $phone（末两位 01 = UAS 接听 15 秒）"
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/start"

# ------------------------------------------------------------ 3. 等通话结束
Step "3. 等通话结束（最多 90 秒）"
$row = $null
$deadline = (Get-Date).AddSeconds(90)
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 5
    $rows = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=20")
    $row = $rows | Where-Object { $_.phone -eq $phone } | Select-Object -First 1
    if ($row -and $row.callResult) { Info ("状态=$($row.status) 结果=$($row.callResult) 次数=$($row.count)"); break }
}
if (-not $row -or -not $row.callResult) { throw "90 秒内没打通或没回写结果" }
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/pause" -AllowFail
Start-Sleep -Seconds 12   # 等话单回捞落库

# ------------------------------------------------------------ 4. 断言
Step "4. 断言"
if ($row.callResult -eq "1000") { Ok "接通结果码" "callResult=1000 正常挂断" } else { Bad "接通结果码" "期望 1000，实际 $($row.callResult)" }

$cdrs = PageList (Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=20&phone=$phone")
$cdr = $cdrs | Sort-Object { $_.answerTime } -Descending | Select-Object -First 1
if (-not $cdr) {
    Bad "话单落库" "按号码 $phone 查不到话单"
} else {
    Ok "话单落库" "id=$($cdr.id) answer=$($cdr.answerTime) hangup=$($cdr.hangupTime) isTransfer=$($cdr.isTransfer)"
    $detail = Api "GET" "/itxinfei-callcenter-aster/cdr/$($cdr.id)" -AllowFail
    $msgs = Api "GET" "/itxinfei-callcenter-aster/cdr/$($cdr.id)/messages" -AllowFail
    $transfers = Api "GET" "/itxinfei-callcenter-aster/cdr/$($cdr.id)/transfers" -AllowFail
    $msgText = (@($msgs) | ForEach-Object { $_.message }) -join " | "
    Info "会话消息：$msgText"
    Info "坐席腿记录：$(if ($transfers) { $transfers.Count } else { 0 }) 条"

    if ($SeatOnline) {
        if ($msgText -match "转接人工：成功") { Ok "接通分支消息" "落「转接人工：成功」" } else { Bad "接通分支消息" "没落成功消息，实际：$msgText" }
        if (@($transfers).Count -ge 1) { Ok "接通分支坐席腿" "call_transfer_info 有记录" } else { Bad "接通分支坐席腿" "call_transfer_info 没记录" }
        if ("$($cdr.isTransfer)" -eq "true" -or "$($cdr.isTransfer)" -eq "1") { Ok "is_transfer=1" "话单标记已转人工" } else { Bad "is_transfer=1" "实际 $($cdr.isTransfer)" }
    } else {
        if ($msgText -match "转接人工：失败") { Ok "未接通分支消息" "落「转接人工：失败」" } else { Bad "未接通分支消息" "没落失败消息，实际：$msgText" }
        if (@($transfers).Count -eq 0) { Ok "未接通分支无坐席腿" "call_transfer_info 空（符合预期）" } else { Bad "未接通分支无坐席腿" "多出 $(@($transfers).Count) 条坐席腿" }
        # 时长用 answerTime→hangupTime 算：话单刚落地时 CDR 还没被回捞关联，billsec 会是空的
        $b = $null
        if ($cdr.answerTime -and $cdr.hangupTime) {
            $b = [int](([datetime]$cdr.hangupTime) - ([datetime]$cdr.answerTime)).TotalSeconds
        }
        if ($null -eq $b) { Bad "排队时长≈ringTime" "话单缺 answerTime/hangupTime，无法算时长" }
        elseif ($b -ge ($RingTime - 2) -and $b -le ($RingTime + 6)) { Ok "排队时长≈ringTime" "通话 $b 秒（期望约 $RingTime 秒，说明真进了队列并等满）" }
        else { Bad "排队时长≈ringTime" "通话 $b 秒，期望约 $RingTime 秒（没在队列等满就挂了，transfer 节点可能没执行）" }
    }
}

# ------------------------------------------------------------ 5. 清理
Step "5. 清理"
if (-not $KeepArtifacts) {
    try { $null = Api "DELETE" "/itxinfei-callcenter-aster/outbound/$($task.id)" -AllowFail } catch { }
    try { $null = Api "DELETE" "/itxinfei-callcenter-aster/ivr-flow/$routeId" -AllowFail } catch { }
    Info "测试任务与流程已删"
}

$evidence = @{
    at = (Get-Date).ToString("s"); mode = $(if ($SeatOnline) { "seat-online" } else { "seat-offline" })
    queueName = $QueueName; ringTime = $RingTime; phone = $phone
    callResult = $row.callResult; cdrId = $cdr.id; durationSec = $b; isTransfer = $cdr.isTransfer
    pass = $script:pass; fail = $script:fail
}
$evidencePath = Join-Path $artifactDir ("transfer-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
$evidence | ConvertTo-Json -Depth 5 | Out-File -FilePath $evidencePath -Encoding utf8

Write-Host "`n=================================================="
Write-Host ("PASS={0} FAIL={1}  模式={2}" -f $script:pass, $script:fail, $evidence.mode) -ForegroundColor $(if ($script:fail -eq 0) { "Green" } else { "Red" })
Info "证据：$evidencePath"
if ($script:fail -gt 0) { exit 1 }
