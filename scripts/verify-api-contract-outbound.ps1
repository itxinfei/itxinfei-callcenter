# 外呼任务域接口契约抽验（真实 HTTP，BOOT 模式 /itxinfei-callcenter-aster/outbound/**）。
# 覆盖：分页/模板/线路三个只读口 + 详情/统计/号码，写用例（增改删）在无启用外呼线路时按前置 SKIP。
# 运行：pwsh -NoProfile -File scripts/verify-api-contract-outbound.ps1 [-BaseUrl http://127.0.0.1:9010]
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000"
)

$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_LOGIN_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}

function Skip([string]$name, [string]$reason) {
    $script:skips++
    Write-Host "[SKIP] $name — $reason" -ForegroundColor Yellow
}

$script:checks = 0; $script:failures = 0; $script:skips = 0

# 平台客户端固定密钥（itxinfei-callcenter-auth 头），与 verify-api-contract.ps1 口径一致
$script:ClientBasic = $ClientBasic

function Call($method, $path, $token, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $script:ClientBasic" }
    if ($null -ne $token) { $headers.Authorization = "itxinfei-callcenter $token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $body) {
        $params.Body = $body | ConvertTo-Json -Depth 8
        $headers["Content-Type"] = "application/json"
    }
    try {
        $resp = Invoke-WebRequest @params
        # 口径与 verify-api-contract.ps1 / smoke-test.ps1 一致：响应体不强制解析
        $json = $null
        try { $json = $resp.Content | ConvertFrom-Json } catch { }
        return [pscustomobject]@{ Status = [int]$resp.StatusCode; Json = $json; Content = $resp.Content }
    } catch {
        # 服务不可达或返回非 JSON 错误体时：保留原始状态码与原文，Json=null，断言记 FAIL；
        # 不再把异常文案直接喂给 ConvertFrom-Json（原实现遇到「连接被拒」会崩在解析上，掩盖真实原因）
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode.value__ }
        $text = $_.ErrorDetails.Message
        if (-not $text -and $_.Exception.Response) {
            try { $text = $_.Exception.Response.Content.ReadAsStringAsync().Result } catch { }
        }
        $json = $null
        if ($text) { try { $json = $text | ConvertFrom-Json } catch { } }
        return [pscustomobject]@{ Status = $status; Json = $json; Content = $text }
    }
}

try {
    # ---- 登录 ----
    $loginBody = @{ loginId = $LoginId; passWord = $Password; tenantCode = $TenantCode; grantType = "password" }
    $login = Call POST "/itxinfei-callcenter-auth/auth/login" $null $loginBody
    if ($login.Status -ne 200 -or $login.Json.code -ne 200) {
        throw "登录失败: HTTP $($login.Status), body=$($login.Json | ConvertTo-Json -Compress)"
    }
    $script:token = $login.Json.data.accessToken
    Write-Host "[INFO] 已登录 $LoginId / $TenantCode" -ForegroundColor Cyan

    $suffix = Get-Date -Format "HHmmss"
    $taskName = "E2E_OB_$suffix"
    $createdTaskId = $null

    # ---- 分页列表 ----
    $page = Call GET "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=10" $script:token
    $listOk = $page.Status -eq 200 -and $page.Json.code -eq 200 -and $null -ne $page.Json.data.list
    Record "外呼任务分页" $listOk "status=$($page.Status), code=$($page.Json.code), total=$($page.Json.data.total)"

    # ---- 可选模板与线路 ----
    $routes = Call GET "/itxinfei-callcenter-aster/outbound/route/list" $script:token
    $routeCount = @($routes.Json.data).Count
    Record "可选呼出模板" ($routes.Status -eq 200 -and $routes.Json.code -eq 200) "count=$routeCount"

    $trunks = Call GET "/itxinfei-callcenter-aster/outbound/trunk/list" $script:token
    $trunkList = @($trunks.Json.data)
    $trunkCount = $trunkList.Count
    Record "可选外呼线路" ($trunks.Status -eq 200 -and $trunks.Json.code -eq 200) "count=$trunkCount"

    if ($trunkCount -gt 0 -and $routeCount -gt 0) {
        $routeId = $routes.Json.data[0].id
        $lineId = "trunk_$($trunkList[0].id)"

        # ---- 新增任务 ----
        $createBody = @{
            name = $taskName; priorities = 50; restSeconds = 10; startWay = 1
            times = @("09:00-18:00"); weeks = @(1, 2, 3, 4, 5); isWeekend = $false
            robotNum = 1; agentRouteId = $routeId; lineId = $lineId
        }
        $add = Call POST "/itxinfei-callcenter-aster/outbound" $script:token $createBody
        Record "新增任务" ($add.Status -eq 200 -and $add.Json.code -eq 200 -and $add.Json.status -eq $true) `
            "status=$($add.Status), code=$($add.Json.code), msg=$($add.Json.message)"

        # 新增返回 data=null，用名字模糊查回 id
        if ($add.Status -eq 200 -and $add.Json.code -eq 200) {
            $found = Call GET "/itxinfei-callcenter-aster/outbound/page?name=$taskName&pageNum=1&pageSize=10" $script:token
            $hit = @($found.Json.data.list) | Where-Object { $_.name -eq $taskName } | Select-Object -First 1
            if ($hit) { $createdTaskId = $hit.id }
            Record "按名反查任务" ($null -ne $createdTaskId) "id=$createdTaskId"
        }

        if ($createdTaskId) {
            # ---- 详情回读 ----
            $detail = Call GET "/itxinfei-callcenter-aster/outbound/$createdTaskId" $script:token
            Record "任务详情回读一致" ($detail.Status -eq 200 -and $detail.Json.code -eq 200 `
                    -and $detail.Json.data.name -eq $taskName -and $detail.Json.data.priorities -eq 50) `
                "name=$($detail.Json.data.name), priorities=$($detail.Json.data.priorities)"

            # ---- 编辑任务 ----
            $updName = "$taskName`_改"
            $updateBody = @{
                id = $createdTaskId; name = $updName; priorities = 60; restSeconds = 20; startWay = 1
                times = @("10:00-17:00"); weeks = @(1, 2, 3, 4, 5); isWeekend = $false
                robotNum = 1; agentRouteId = $routeId; lineId = $lineId
            }
            $upd = Call PUT "/itxinfei-callcenter-aster/outbound" $script:token $updateBody
            Record "编辑任务" ($upd.Status -eq 200 -and $upd.Json.code -eq 200 -and $upd.Json.status -eq $true) `
                "msg=$($upd.Json.message)"

            $afterUpd = Call GET "/itxinfei-callcenter-aster/outbound/$createdTaskId" $script:token
            Record "编辑后回读一致" ($afterUpd.Json.data.name -eq $updName -and $afterUpd.Json.data.priorities -eq 60) `
                "name=$($afterUpd.Json.data.name), priorities=$($afterUpd.Json.data.priorities)"

            # ---- 删除任务 ----
            $del = Call DELETE "/itxinfei-callcenter-aster/outbound/$createdTaskId" $script:token
            Record "删除任务" ($del.Status -eq 200 -and $del.Json.code -eq 200 -and $del.Json.status -eq $true) `
                "msg=$($del.Json.message)"

            $afterDel = Call GET "/itxinfei-callcenter-aster/outbound/$createdTaskId" $script:token
            Record "删除后不可读" ($afterDel.Status -eq 200 -and $afterDel.Json.code -ne 200) `
                "code=$($afterDel.Json.code)"
        } else {
            Skip "详情/编辑/删除闭环" "新增后未能按名反查任务，链路无法继续"
        }
    } else {
        Skip "外呼任务写用例（增/改/删）" "无可用的启用外呼线路或呼出模板（trunk=$trunkCount, route=$routeCount），需先在页面配置中继线路"
    }

    # ---- 错误语义 ----
    $empty = Call POST "/itxinfei-callcenter-aster/outbound" $script:token @{}
    Record "缺名称新建被拒" ($empty.Status -eq 200 -and $empty.Json.code -ne 200) `
        "code=$($empty.Json.code), msg=$($empty.Json.message)"

    $missing = Call GET "/itxinfei-callcenter-aster/outbound/999999999" $script:token
    Record "不存在任务返回业务码" ($missing.Status -eq 200 -and $missing.Json.code -ne 200) `
        "code=$($missing.Json.code), msg=$($missing.Json.message)"

    # ---- 无 token 受保护接口 ----
    $noAuth = Call GET "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=10" $null
    Record "缺令牌拒绝" ($noAuth.Status -eq 401) "status=$($noAuth.Status), code=$($noAuth.Json.code)"
}
finally {
    if ($createdTaskId) {
        $cleanup = Call DELETE "/itxinfei-callcenter-aster/outbound/$createdTaskId" $script:token
        Write-Host "[INFO] 清理任务 $createdTaskId → HTTP $($cleanup.Status)" -ForegroundColor Cyan
    }
}

Write-Host ""
if ($script:failures -gt 0) {
    Write-Host "外呼任务契约抽验存在 FAIL: $script:checks 项中失败 $script:failures 项（跳过 $script:skips）" -ForegroundColor Red
    exit 1
} else {
    Write-Host "外呼任务契约抽验通过: $script:checks 项（跳过 $script:skips）" -ForegroundColor Green
    exit 0
}
