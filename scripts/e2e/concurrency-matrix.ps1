# 外呼并发回归（没有真实外呼线路也能跑）
#
# 验证两件事：
#   1. 线路并发上限（任务上配的 lineConcurrency）真的卡得住 —— 任务并发 6、线路只给 2，同时在跑的不超过 2 路
#   2. 任务并发（robotNum）真的卡得住 —— 线路不限、任务并发 3，同时在跑的不超过 3 路
# 顺带验证多路同时通话时号码不串（每个号都各自回写 1000），以及打完能自己收尾。
#
# 号码后两位决定 UAS 结局：01=接听 15 秒（并发测试用这个，通话期能稳定采样到「拨打中」）
#
# 前置：后端 boot（默认 9010）、Asterisk + UAS 在跑、仿真线路「UAS 矩阵仿真线路」存在
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/concurrency-matrix.ps1
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$TrunkName = "UAS 矩阵仿真线路",
    [string]$RouteName = "呼出测试",
    [int]$WaitSeconds = 300,
    [switch]$KeepTasks
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-concurrency"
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
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 8) }
    $json = (Invoke-WebRequest @params).Content | ConvertFrom-Json
    if ($json.code -ne 200) { if ($AllowFail) { return $null }; throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

function PageList($d) { if ($null -eq $d) { return @() }; if ($d.list) { return $d.list }; if ($d.records) { return $d.records }; return @() }

function Pause-Task([long]$id) {
    try { $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$id/pause" -AllowFail; return }
    catch { }
}

# 造一批末两位 01（接听 15 秒）的号码
function New-Phones([int]$count, [int]$seed) {
    return @(1..$count | ForEach-Object { "139" + ("{0:D6}" -f ($seed + $_)) + "01" })
}

# ------------------------------------------------------------ 0. 前置
Step "0. 登录与前置校验"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Ok "后台登录" $BaseUrl

$trunk = (PageList (Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100")) | Where-Object { $_.name -eq $TrunkName } | Select-Object -First 1
if (-not $trunk) { throw "找不到线路「$TrunkName」" }
$endpoint = "trunk_$($trunk.id)"
Ok "仿真线路" "$endpoint 对端=$($trunk.host):$($trunk.port)"

$route = @(Api "GET" "/itxinfei-callcenter-aster/outbound/route/list") | Where-Object { $_.routeName -like "*$RouteName*" } | Select-Object -First 1
if (-not $route) { throw "找不到呼出流程「$RouteName」" }
Ok "呼出流程" "id=$($route.id)"

$running = @((PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) | Where-Object { $_.status -eq 1 })
if ($running.Count -gt 0) {
    Info "有 $($running.Count) 个任务在跑（会干扰线路占用统计）：$($running.name -join ', ')"
}

# 两组场景：先压线路上限，再压任务并发
$groups = @(
    @{ Tag = "线路并发2"; Robot = 6; LineLimit = 2; Count = 12; Seed = 100; Desc = "任务并发6 + 线路并发2 → 同时最多 2 路" },
    @{ Tag = "任务并发3"; Robot = 3; LineLimit = $null; Count = 9; Seed = 200; Desc = "线路不限 + 任务并发3 → 同时最多 3 路" }
)

$evidence = @()

foreach ($g in $groups) {
    $taskName = "并发回归-$($g.Tag)-" + (Get-Date -Format "HHmmss")
    Step "【$($g.Tag)】$($g.Desc)"

    $body = @{
        name            = $taskName
        priorities      = 1
        restSeconds     = 0
        startWay        = 1
        times           = @("00:00-23:59")
        weeks           = @(1, 2, 3, 4, 5, 6, 7)
        isWeekend       = $false
        robotNum        = $g.Robot
        agentRouteId    = $route.id
        lineId          = $endpoint
        isReCall        = $false
        isDuplicates    = $true
        lineConcurrency = if ($g.LineLimit) { @{ $endpoint = $g.LineLimit } } else { $null }
    }
    $null = Api "POST" "/itxinfei-callcenter-aster/outbound" $body
    $task = (PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) | Where-Object { $_.name -eq $taskName } | Select-Object -First 1
    if (-not $task) { throw "建任务失败：$taskName" }

    # 回读确认线路并发真的落库（lineConcurrency 是 Map<lineId,maxConcurrent>）
    $lc = $task.lineConcurrency
    if ($g.LineLimit) {
        $saved = if ($lc) { $lc.$endpoint } else { $null }
        if ($null -ne $saved -and [int]$saved -eq $g.LineLimit) { Ok "线路并发已保存" "$endpoint → $saved" }
        else { Bad "线路并发已保存" "期望 $($g.LineLimit)，实际 $saved" }
    } else {
        Info "线路并发未设置（不限）"
    }

    $phones = New-Phones $g.Count $g.Seed
    $import = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones" @{ phones = ($phones -join "`n") }
    Info "导入号码 新增=$($import.imported) 重复=$($import.duplicated)"
    $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/start"

    # 采样：每 2 秒统计「拨打中」的数量，取峰值
    $deadline = (Get-Date).AddSeconds($WaitSeconds)
    $peak = 0
    $samples = 0
    $timeline = @()
    while ((Get-Date) -lt $deadline) {
        $rows = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=200")
        $playing = @($rows | Where-Object { $_.status -eq 2 }).Count
        $done = @($rows | Where-Object { $null -ne $_.callResult }).Count
        $samples++
        if ($playing -gt $peak) { $peak = $playing }
        $timeline += [pscustomobject]@{ At = (Get-Date).ToString("HH:mm:ss"); Playing = $playing; Done = $done }
        if ($done -ge $g.Count) { break }
        Start-Sleep -Seconds 2
    }
    Pause-Task $task.id
    Info "采样 $samples 次，通话中峰值 $peak 路"

    $limit = if ($g.LineLimit) { [math]::Min($g.Robot, $g.LineLimit) } else { $g.Robot }
    if ($peak -le $limit) { Ok "并发上限" "峰值 $peak ≤ $limit" } else { Bad "并发上限" "峰值 $peak 超过上限 $limit" }
    if ($peak -ge 2) { Ok "并发确实发生" "峰值 $peak ≥ 2（不是串行拨打）" } else { Bad "并发确实发生" "峰值只有 $peak，等于串行" }

    $final = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=200")
    $answered = @($final | Where-Object { [int]"$($_.callResult)" -eq 1000 }).Count
    $noResult = @($final | Where-Object { $null -eq $_.callResult }).Count
    if ($answered -eq $g.Count) { Ok "号码各自回写" "$answered/$($g.Count) 个号码都是 1000（多路通话不串号）" }
    else { Bad "号码各自回写" "1000 的 $answered 个，无结果 $noResult 个（共 $($g.Count)）" }

    $evidence += @{ tag = $g.Tag; taskId = $task.id; robotNum = $g.Robot; lineLimit = $g.LineLimit; peak = $peak; answered = $answered; total = $g.Count; timeline = $timeline }

    if (-not $KeepTasks) {
        $null = Api "DELETE" "/itxinfei-callcenter-aster/outbound/$($task.id)" -AllowFail
        Info "任务已删除 id=$($task.id)"
    }
}

Step "证据"
$file = Join-Path $artifactDir ("concurrency-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
$evidence | ConvertTo-Json -Depth 6 | Set-Content -Path $file -Encoding utf8
Write-Host "证据已写入: $file"

Write-Host ""
Write-Host "汇总：PASS=$($script:pass) FAIL=$($script:fail)" -ForegroundColor $(if ($script:fail -eq 0) { "Green" } else { "Yellow" })
if ($script:fail -gt 0) { exit 1 }
