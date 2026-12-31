# 外呼守卫（合规拦截）回归：DNC 名单 / 月度预算停呼
#
# 思路：守卫只在「发起那一刻」判定，所以号码必须先进任务、再改守卫条件，才能测到调度侧拦截；
# 导入接口自带 DNC 剔除，先拉黑再导入只会得到 blocked 计数，测不到守卫。
#
# 覆盖：调度器 -> OutboundCallGuard -> markIntercepted（intercept_rule）-> call_intercept_log
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/guard-matrix.ps1
#   pwsh -NoProfile -File scripts/e2e/guard-matrix.ps1 -KeepData   # 测完不还原 DNC/预算/费率
#
# 前置：后端已起、仿真线路「UAS 矩阵仿真线路」存在（outbound-matrix.ps1 会建）、
#      可编程被叫在 Asterisk 机器上跑（13900000001 会打通，用来证明守卫没有误伤正常号码）。
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$TrunkName = "UAS 矩阵仿真线路",
    [string]$DncPhone = "13900000002",
    [string]$OkPhone = "13900000001",
    [string]$BudgetPhoneA = "13900000006",
    [string]$BudgetPhoneB = "13900000007",
    [int]$WaitSeconds = 90,
    [switch]$KeepData
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$script:token = $null

function Step([string]$text) { Write-Host "`n== $text" -ForegroundColor Cyan }
function Ok([string]$name, [string]$detail) { $script:pass++; Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
function Bad([string]$name, [string]$detail) { $script:fail++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }

function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $r = Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck
    $json = $r.Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录失败: code=$($json.code) msg=$($json.message)" }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null, [switch]$Raw) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 6) }
    $r = Invoke-WebRequest @params
    $json = $r.Content | ConvertFrom-Json
    if ($Raw) { return $json }
    if ($json.code -ne 200) { throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

function PageList($data) {
    if ($null -eq $data) { return @() }
    if ($data.list) { return $data.list }
    if ($data.records) { return $data.records }
    return @()
}

# 建一个只含指定号码的任务，返回任务对象；同名旧任务先删掉，保证每次都是干净起点
function New-GuardTask([string]$name, [string[]]$phoneList, [long]$routeId, [string]$endpoint) {
    $existing = (PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) |
        Where-Object { $_.name -eq $name }
    foreach ($old in $existing) {
        $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($old.id)/pause" -Raw
        $null = Api "DELETE" "/itxinfei-callcenter-aster/outbound/$($old.id)" -Raw
    }
    $body = @{
        name         = $name
        priorities   = 1
        restSeconds  = 0
        startWay     = 1
        times        = @("00:00-23:59")
        weeks        = @(1, 2, 3, 4, 5, 6, 7)
        isWeekend    = $false
        robotNum     = $phoneList.Count
        agentRouteId = $routeId
        lineId       = $endpoint
        isReCall     = $false
        isDuplicates = $true
    }
    $null = Api "POST" "/itxinfei-callcenter-aster/outbound" $body
    $task = (PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100")) |
        Where-Object { $_.name -eq $name } | Select-Object -First 1
    if (-not $task) { throw "任务已提交但查不到 $name" }
    $import = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones" @{ phones = ($phoneList -join "`n") }
    Write-Host "任务 $name id=$($task.id) 导入 新增=$($import.imported) 重复=$($import.duplicated) 禁呼剔除=$($import.blocked)"
    return $task
}

# 轮询号码记录直到每个号码都有结论（有结果码或被拦截），超时就返回当前快照
function Wait-Calls([long]$taskId, [int]$expectCount) {
    $deadline = (Get-Date).AddSeconds($WaitSeconds)
    while ((Get-Date) -lt $deadline) {
        $rows = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$taskId/phones?pageNum=1&pageSize=500")
        $done = @($rows | Where-Object { $_.status -ne 0 -and $_.status -ne 2 }).Count
        if ($done -ge $expectCount) { return $rows }
        Start-Sleep -Seconds 5
    }
    Write-Host "[WARN] 等待超时，返回当前快照" -ForegroundColor Yellow
    return PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$taskId/phones?pageNum=1&pageSize=500")
}

function Phone-Row($rows, [string]$phone) {
    return @($rows | Where-Object { $_.phone -eq $phone }) | Select-Object -First 1
}

if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }

$month = Get-Date -Format "yyyy-MM"
$today = Get-Date -Format "yyyy-MM-dd"
$cleanupDncId = 0
$cleanupRateId = 0

Step "1. 预检：登录 / 仿真线路 / 呼出流程"
$script:token = Login
Ok "后台登录" "token 已获取"

$trunk = (PageList (Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100")) |
    Where-Object { $_.name -eq $TrunkName } | Select-Object -First 1
if (-not $trunk) { throw "找不到仿真线路「$TrunkName」，先跑一次 outbound-matrix.ps1" }
$endpoint = "trunk_$($trunk.id)"
$null = Api "POST" "/itxinfei-callcenter-aster/trunk/$($trunk.id)/sync"
Ok "仿真线路" "id=$($trunk.id) endpoint=$endpoint 对端=$($trunk.host):$($trunk.port)"

# 流程必须带开始节点 + 放音节点，否则 AGI 取不到流程会立刻挂断（通话 0 秒），
# 这样「拦截有没有生效」会被 0 秒通话掩盖。复用专门的测试流程，没有就建一条；
# 建出来的流程由本脚本收尾删除，不动环境里既有的业务流程。
$flowName = "呼出测试-放音10秒"
$flow = (PageList (Api "GET" "/itxinfei-callcenter-aster/ivr-flow/page?pageNum=1&pageSize=200")) |
    Where-Object { $_.routeName -eq $flowName } | Select-Object -First 1
$createdFlowId = 0
if ($flow) {
    $routeId = [long]$flow.id
    Write-Host "复用测试流程 id=$routeId（$flowName）"
} else {
    $flowScript = Join-Path (Split-Path -Parent $PSCommandPath) "make-test-flow.ps1"
    $out = & pwsh -NoProfile -File $flowScript -BaseUrl $BaseUrl -ClientBasic $ClientBasic -Password $Password
    $m = [regex]::Match($out, "id=(\d+)")
    if (-not $m.Success) { throw "建测试流程失败：$out" }
    $routeId = [long]$m.Groups[1].Value
    $createdFlowId = $routeId
    Write-Host "已建测试流程 id=$routeId（收尾会删除）"
}
Ok "呼出流程" "id=$routeId 名称=$flowName"

# ---------------------------------------------------------------- 段A：禁呼名单
Step "2. 禁呼名单拦截（DNC）"
# 导入接口自带 DNC 剔除：名单还开着的话号码根本进不了任务，测到的是「导入剔除」而不是守卫。
# 所以先确保该号在名单里但停用，导入后再启用，模拟「外呼过程中名单被更新」。
$dncPage = PageList (Api "GET" "/itxinfei-callcenter-aster/dnc/page?pageNum=1&pageSize=500")
$old = @($dncPage | Where-Object { $_.phone -eq $DncPhone }) | Select-Object -First 1
if ($old) {
    $cleanupDncId = [long]$old.id
    $null = Api "POST" "/itxinfei-callcenter-aster/dnc/$cleanupDncId/enabled?enabled=false"
    Write-Host "名单已存在 id=$cleanupDncId，先停用再导入"
} else {
    $created = Api "POST" "/itxinfei-callcenter-aster/dnc" @{ phone = $DncPhone; remark = "e2e 守卫验证临时" } -Raw
    if ($created.code -ne 200) { throw "加禁呼名单失败: $($created.message)" }
    $dncPage = PageList (Api "GET" "/itxinfei-callcenter-aster/dnc/page?pageNum=1&pageSize=500")
    $cleanupDncId = [long](@($dncPage | Where-Object { $_.phone -eq $DncPhone }) | Select-Object -First 1).id
    $null = Api "POST" "/itxinfei-callcenter-aster/dnc/$cleanupDncId/enabled?enabled=false"
}

$taskA = New-GuardTask "UAS 守卫验证-DNC" @($OkPhone, $DncPhone) $routeId $endpoint
if (@(PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($taskA.id)/phones?pageNum=1&pageSize=500")).Count -lt 2) {
    throw "两个号码没有都进任务，检查禁呼名单是否仍然启用"
}

# 号码已进任务后再拉黑：这才是「外呼过程中名单被更新」的真实场景
$null = Api "POST" "/itxinfei-callcenter-aster/dnc/$cleanupDncId/enabled?enabled=true"
Ok "禁呼名单就绪" "phone=$DncPhone id=$cleanupDncId（导入后启用）"

$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($taskA.id)/start"
$rowsA = Wait-Calls $taskA.id 2
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($taskA.id)/pause" -Raw

$okRow = Phone-Row $rowsA $OkPhone
$dncRow = Phone-Row $rowsA $DncPhone
if ($okRow -and "$($okRow.callResult)" -eq "1000") {
    Ok "正常号码照常打通" "$OkPhone callResult=1000（守卫没有误伤）"
} else {
    Bad "正常号码照常打通" "$OkPhone callResult=$($okRow.callResult) status=$($okRow.status)"
}
if ($dncRow -and $dncRow.interceptRule -eq "DNC" -and -not $dncRow.callResult) {
    Ok "DNC 号码被拦在发起前" "$DncPhone interceptRule=DNC callResult=空 callTime=$($dncRow.callTime)"
} else {
    Bad "DNC 号码被拦在发起前" "$DncPhone interceptRule=$($dncRow.interceptRule) callResult=$($dncRow.callResult)"
}

# ---------------------------------------------------------------- 段B：预算停呼
Step "3. 月度预算停呼（BUDGET_STOP）"
$rateId = 0
$rateList = Api "GET" "/itxinfei-callcenter-aster/billing/rate/list?dimension=TRUNK"
$existingRate = @($rateList | Where-Object { [long]$_.targetId -eq [long]$trunk.id }) | Select-Object -First 1
if ($existingRate) {
    $rateId = [long]$existingRate.id
    Write-Host "线路已有费率 id=$rateId（验证不改它）"
} else {
    $res = Api "POST" "/itxinfei-callcenter-aster/billing/rate" @{
        dimension = "TRUNK"; targetId = [long]$trunk.id; connectFeeFen = 10; perMinuteFeeFen = 10
        minSeconds = 6; roundSeconds = 60; enabled = $true
    } -Raw
    if ($res.code -ne 200) { throw "建费率失败: $($res.message)" }
    $rateList = Api "GET" "/itxinfei-callcenter-aster/billing/rate/list?dimension=TRUNK"
    $rateId = [long](@($rateList | Where-Object { [long]$_.targetId -eq [long]$trunk.id }) | Select-Object -First 1).id
    $cleanupRateId = $rateId
    Ok "临时费率" "TRUNK/targetId=$($trunk.id) 0.1元/通+0.1元/分钟 id=$rateId"
}

$rebuilt = Api "POST" "/itxinfei-callcenter-aster/billing/rebuild?date=$today"
Write-Host "重算当日账单：写入 $rebuilt 行"
$overview = Api "GET" "/itxinfei-callcenter-aster/billing/budget/overview?month=$month"
Write-Host "预算概览：budgetFen=$($overview.budgetFen) spentFen=$($overview.spentFen) (%$($overview.usedPercent)) status=$($overview.status)"
if ([long]$overview.spentFen -le 0) { throw "今日账单仍为 0，费率没生效，无法造出「预算耗尽」场景" }

# 预算压到 1 分：已花费必然 >= 预算，且 stopEnabled=true 才会拦
$null = Api "PUT" "/itxinfei-callcenter-aster/billing/budget" @{ month = $month; budgetFen = 1; warnPercent = 80; stopEnabled = $true }
$overview = Api "GET" "/itxinfei-callcenter-aster/billing/budget/overview?month=$month"
if ($overview.status -eq "STOP") {
    Ok "预算判定为停呼" "budgetFen=$($overview.budgetFen) spentFen=$($overview.spentFen) status=STOP"
} else {
    Bad "预算判定为停呼" "status=$($overview.status) spentFen=$($overview.spentFen)"
}

$taskB = New-GuardTask "UAS 守卫验证-预算" @($BudgetPhoneA, $BudgetPhoneB) $routeId $endpoint
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($taskB.id)/start"
$rowsB = Wait-Calls $taskB.id 2
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($taskB.id)/pause" -Raw
foreach ($phone in @($BudgetPhoneA, $BudgetPhoneB)) {
    $row = Phone-Row $rowsB $phone
    if ($row -and $row.interceptRule -eq "BUDGET_STOP") {
        Ok "预算耗尽被拦" "$phone interceptRule=BUDGET_STOP callResult=空"
    } else {
        Bad "预算耗尽被拦" "$phone interceptRule=$($row.interceptRule) callResult=$($row.callResult) status=$($row.status)"
    }
}

# ---------------------------------------------------------------- 收尾
Step "4. 收尾"
if ($KeepData) {
    Write-Host "保留现场：DNC id=$cleanupDncId 费率 id=$cleanupRateId 预算 budgetFen=1"
} else {
    if ($cleanupDncId -gt 0) { $null = Api "POST" "/itxinfei-callcenter-aster/dnc/$cleanupDncId/enabled?enabled=false"; Write-Host "禁呼名单已停用 id=$cleanupDncId" }
    # 预算金额回到 0 = 未设预算口径，守卫即放行；比删行更稳（接口里没有删预算）
    $null = Api "PUT" "/itxinfei-callcenter-aster/billing/budget" @{ month = $month; budgetFen = 0; warnPercent = 80; stopEnabled = $true }
    Write-Host "预算已还原 budgetFen=0"
    if ($cleanupRateId -gt 0) { $null = Api "DELETE" "/itxinfei-callcenter-aster/billing/rate?id=$cleanupRateId"; Write-Host "临时费率已删 id=$cleanupRateId" }
    foreach ($t in @($taskA, $taskB)) {
        $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($t.id)/pause" -Raw
        $null = Api "DELETE" "/itxinfei-callcenter-aster/outbound/$($t.id)" -Raw
        Write-Host "任务已删 id=$($t.id)"
    }
    if ($createdFlowId -gt 0) {
        $null = Api "DELETE" "/itxinfei-callcenter-aster/ivr-flow/$createdFlowId" -Raw
        Write-Host "本次新建的测试流程已删 id=$createdFlowId"
    }
}

Step "5. 汇总"
Write-Host "PASS=$($script:pass) FAIL=$($script:fail)"
if ($script:fail -gt 0) { exit 1 } else { exit 0 }
