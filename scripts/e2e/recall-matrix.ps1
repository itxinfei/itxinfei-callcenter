# 失败重呼策略回归（没有真实外呼线路也能跑）
#
# 验证的是调度器的「按结果分级重呼」：reCallPolicy = [{result,times,minutes}]
#   - times   总拨打次数上限（含首次），count 达到即不再拨
#   - minutes 距上次拨打的最小间隔
#   - 只对配置过的结果码生效，没配的结果绝不重呼
#
# 号码后两位决定 UAS 结局（见 uas_matrix.py）：
#   01 接听   02 486 忙   03 只振铃   04 404 空号   05 503   06 183 后接听   07 短通话   08 无 RTP
#
# 前置：后端 boot（默认 9010）、Asterisk + UAS 在跑、仿真线路「UAS 矩阵仿真线路」存在
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/recall-matrix.ps1
#   pwsh -NoProfile -File scripts/e2e/recall-matrix.ps1 -Times 3 -Minutes 1 -WaitSeconds 300
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$TrunkName = "UAS 矩阵仿真线路",
    [string]$RouteName = "呼出测试",
    [string]$TaskName = "UAS 重呼策略回归",
    [int]$Times = 2,
    [int]$Minutes = 1,
    [int]$RobotNum = 4,
    [int]$WaitSeconds = 300
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-recall"
$null = New-Item -ItemType Directory -Path $artifactDir -Force

function Step([string]$t) { Write-Host "`n== $t" -ForegroundColor Cyan }
function Ok([string]$n, [string]$d) { $script:pass++; Write-Host "[PASS] $n — $d" -ForegroundColor Green }
function Bad([string]$n, [string]$d) { $script:fail++; Write-Host "[FAIL] $n — $d" -ForegroundColor Red }
function Info([string]$d) { Write-Host "       $d" -ForegroundColor Gray }

# 期望：02(486忙) 走重呼到 -Times 次；01(接听)、04(空号) 各一次且不重呼
$matrix = @(
    @{ Phone = "13900000102"; Expect = 1017; Max = $Times; Desc = "486 忙 → 重呼" },
    @{ Phone = "13900000202"; Expect = 1017; Max = $Times; Desc = "486 忙 → 重呼（样本2）" },
    @{ Phone = "13900000101"; Expect = 1000; Max = 1;      Desc = "接听 → 不重呼" },
    @{ Phone = "13900000104"; Expect = 1001; Max = 1;      Desc = "404 空号 → 未配置不重呼" }
)

function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $json = (Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck).Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录失败: code=$($json.code) msg=$($json.message)" }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 8) }
    $json = (Invoke-WebRequest @params).Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

function PageList($d) { if ($null -eq $d) { return @() }; if ($d.list) { return $d.list }; if ($d.records) { return $d.records }; return @() }

function Pause-Task([long]$id) {
    try { $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$id/pause"; return $true }
    catch { if ("$($_.Exception.Message)" -like "*已结束*") { return $false }; throw }
}

# ------------------------------------------------------------ 0. 登录
Step "0. 登录与前置校验"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Ok "后台登录" $BaseUrl

$trunk = (PageList (Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100")) | Where-Object { $_.name -eq $TrunkName } | Select-Object -First 1
if (-not $trunk) { throw "找不到线路「$TrunkName」，先跑 scripts/e2e/outbound-matrix.ps1 建好仿真线路" }
$endpoint = "trunk_$($trunk.id)"
Ok "仿真线路" "id=$($trunk.id) 对端=$($trunk.host):$($trunk.port) endpoint=$endpoint"

$routes = @(Api "GET" "/itxinfei-callcenter-aster/outbound/route/list")
$route = $routes | Where-Object { $_.routeName -like "*$RouteName*" } | Select-Object -First 1
if (-not $route) { $route = $routes | Select-Object -First 1 }
if (-not $route) { throw "没有可用呼出流程" }
Ok "呼出流程" "id=$($route.id) name=$($route.routeName)"

# ------------------------------------------------------------ 1. 建任务（带分级重呼策略）
Step "1. 外呼任务（重呼策略 result=1017 times=$Times minutes=$Minutes）"
$tasks = Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100"
$task = (PageList $tasks) | Where-Object { $_.name -eq $TaskName } | Select-Object -First 1
if ($task) {
    $null = Pause-Task $task.id
    $pending = @((PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=500")) | Where-Object { $_.status -eq 0 }).Count
    if ($pending -eq 0) {
        $TaskName = "$TaskName-" + (Get-Date -Format "HHmmss")
        Info "同名任务已跑完，改用 $TaskName"
        $task = $null
    }
}

$policy = @(@{ result = 1017; times = $Times; minutes = $Minutes })
$saveBody = @{
    name         = $TaskName
    priorities   = 1
    restSeconds  = 0
    startWay     = 1
    times        = @("00:00-23:59")
    weeks        = @(1, 2, 3, 4, 5, 6, 7)
    isWeekend    = $false
    robotNum     = $RobotNum
    agentRouteId = $route.id
    lineId       = $endpoint
    isReCall     = $true
    reCallPolicy = $policy
    isDuplicates = $true
}

if (-not $task) {
    $null = Api "POST" "/itxinfei-callcenter-aster/outbound" $saveBody
    $task = (PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) | Where-Object { $_.name -eq $TaskName } | Select-Object -First 1
    if (-not $task) { throw "任务已提交但查不到 $TaskName" }
    Ok "建任务" "id=$($task.id) 并发=$RobotNum"
} else {
    $saveBody.id = $task.id
    $null = Api "PUT" "/itxinfei-callcenter-aster/outbound" $saveBody
    Ok "复用任务并对齐参数" "id=$($task.id) 并发=$RobotNum"
}

# 回读确认策略真的落库了（VO 会回显解析后的 rules，便于判断序列化是否丢字段）
$saved = (PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) | Where-Object { $_.id -eq $task.id } | Select-Object -First 1
if ($saved.reCallPolicy) {
    $shown = ($saved.reCallPolicy | ForEach-Object { "result=$($_.result)/times=$($_.times)/min=$($_.minutes)" }) -join " "
    Ok "重呼策略已保存" $shown
} else {
    Bad "重呼策略已保存" "接口回读为空，策略没落库"
}

# ------------------------------------------------------------ 2. 导号并启动
Step "2. 导入号码并启动"
$import = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones" @{ phones = (($matrix | ForEach-Object { $_.Phone }) -join "`n") }
Ok "导入号码" "新增=$($import.imported) 重复=$($import.duplicated) 禁呼剔除=$($import.blocked)"
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/start"
Ok "任务已启动" "id=$($task.id)"

# ------------------------------------------------------------ 3. 轮询观察拨打次数
Step "3. 观察拨打次数（最多 $WaitSeconds 秒）"
$board = @{}
foreach ($m in $matrix) { $board[$m.Phone] = @{ Hits = @(); LastCount = 0 } }

$deadline = (Get-Date).AddSeconds($WaitSeconds)
$settledRounds = 0
while ((Get-Date) -lt $deadline) {
    $rows = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=100")
    $allDone = $true
    foreach ($m in $matrix) {
        $row = $rows | Where-Object { $_.phone -eq $m.Phone } | Select-Object -First 1
        if (-not $row) { $allDone = $false; continue }
        $b = $board[$m.Phone]
        $c = if ($null -ne $row.count) { [int]$row.count } else { 0 }
        if ($c -gt $b.LastCount) {
            $b.Hits += [pscustomobject]@{ At = (Get-Date); Count = $c; Result = $row.callResult; CallTime = $row.callTime; LinkedId = $row.linkedId }
            $b.LastCount = $c
            Info "$($m.Phone) 第 $c 次拨打 结果=$($row.callResult) callTime=$($row.callTime)"
        }
        if ($c -lt $m.Max -or $null -eq $row.callResult) { $allDone = $false }
    }
    if ($allDone) {
        # 再观察一轮，确认次数不再上涨（防「达到上限还在拨」）
        $settledRounds++
        if ($settledRounds -ge 2) { break }
    } else {
        $settledRounds = 0
    }
    Start-Sleep -Seconds 5
}

$null = Pause-Task $task.id

# ------------------------------------------------------------ 4. 判定
Step "4. 判定"
$finalRows = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=100")

foreach ($m in $matrix) {
    $row = $finalRows | Where-Object { $_.phone -eq $m.Phone } | Select-Object -First 1
    $b = $board[$m.Phone]
    $count = if ($row -and $null -ne $row.count) { [int]$row.count } else { 0 }
    $result = if ($row) { $row.callResult } else { $null }

    # 结果码
    if ([int]"$result" -eq $m.Expect) { Ok "$($m.Phone) 结果码" "$result（$($m.Desc)）" }
    else { Bad "$($m.Phone) 结果码" "期望 $($m.Expect) 实际 $result" }

    # 次数上限
    if ($count -eq $m.Max) { Ok "$($m.Phone) 拨打次数" "$count 次，符合上限 $($m.Max)" }
    else { Bad "$($m.Phone) 拨打次数" "期望 $($m.Max) 实际 $count" }

    # 重呼间隔
    if ($b.Hits.Count -ge 2) {
        $gap = [math]::Round((($b.Hits[-1].At) - ($b.Hits[0].At)).TotalSeconds)
        if ($gap -ge ($Minutes * 60) - 15) { Ok "$($m.Phone) 重呼间隔" "$gap 秒 ≥ $Minutes 分钟（留 15 秒调度抖动）" }
        else { Bad "$($m.Phone) 重呼间隔" "$gap 秒，短于配置的 $Minutes 分钟" }
    } elseif ($m.Max -eq 1) {
        Info "$($m.Phone) 只拨 1 次，无重呼间隔可验（符合预期）"
    }
}

# ------------------------------------------------------------ 5. 证据
Step "5. 证据"
$cdrPage = PageList (Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=100")
$phoneset = $matrix | ForEach-Object { $_.Phone }
$linkedIds = @($finalRows | Where-Object { $_.phone -in $phoneset -and $_.linkedId } | ForEach-Object { $_.linkedId })
$cdrs = @($cdrPage | Where-Object { $_.linkedId -and ($linkedIds -contains $_.linkedId) })
Info "本次命中的话单 $($cdrs.Count) 条"
$evidence = Join-Path $artifactDir ("recall-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
@{
    generatedAt = (Get-Date).ToString("s")
    taskId      = $task.id
    policy      = $policy
    hits        = $board
    final       = $finalRows | Where-Object { $_.phone -in $phoneset }
} | ConvertTo-Json -Depth 8 | Set-Content -Path $evidence -Encoding utf8
Write-Host "证据已写入: $evidence"

Write-Host ""
Write-Host "汇总：PASS=$($script:pass) FAIL=$($script:fail)" -ForegroundColor $(if ($script:fail -eq 0) { "Green" } else { "Yellow" })
if ($script:fail -gt 0) { exit 1 }
