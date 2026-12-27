param(
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$RootLogin = "admin",
    [string]$RootPassword = $env:ITXINFEI_CALLCENTER_ROOT_PASSWORD,
    [string]$TenantLogin = "root_t1",
    [string]$TenantPassword = $env:ITXINFEI_CALLCENTER_TENANT_PASSWORD
)

$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_ROOT_PASSWORD', 'ITXINFEI_CALLCENTER_TENANT_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:failures = 0
$script:checks = 0

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) {
        Write-Host "[PASS] $name — $detail" -ForegroundColor Green
    } else {
        $script:failures++
        Write-Host "[FAIL] $name — $detail" -ForegroundColor Red
    }
}

function Login([string]$loginId, [string]$password, [string]$tenantCode) {
    $basic = $ClientBasic
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
    $body = @{ loginId = $loginId; passWord = $password; tenantCode = $tenantCode; grantType = "password" } |
        ConvertTo-Json
    $response = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body
    if ($response.code -ne 200 -or -not $response.data.accessToken) {
        throw "登录失败：$loginId / $tenantCode"
    }
    return $response.data.accessToken
}

# client 头（itxinfei-callcenter-auth）必须带：@Function 切面靠它取 client 与 Menu-Code 比对，
# 缺失会被判「非法访问」而 500（实测：只带 Authorization 时 /core/role/tree 报 GeneralSecurityException）。
$script:ClientBasic = $ClientBasic

function Call($method, $path, $token, $body = $null, $menuCode = $null) {
    $headers = @{ Authorization = "itxinfei-callcenter $token"; "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $script:ClientBasic" }
    if ($menuCode) { $headers["Menu-Code"] = $menuCode }
    $params = @{
        Uri = "$BaseUrl$path"
        Method = $method
        Headers = $headers
        UseBasicParsing = $true
    }
    if ($null -ne $body) {
        $params.Body = ($body | ConvertTo-Json -Depth 6)
    }
    try {
        $response = Invoke-WebRequest @params
        return [pscustomobject]@{
            Status = [int]$response.StatusCode
            Body = $response.Content
            Json = ($response.Content | ConvertFrom-Json)
        }
    } catch {
        $status = 0
        if ($_.Exception.Response) {
            $status = [int]$_.Exception.Response.StatusCode.value__
        }
        $text = $_.ErrorDetails.Message
        if (-not $text -and $_.Exception.Response) {
            try { $text = $_.Exception.Response.Content.ReadAsStringAsync().Result } catch { }
        }
        if (-not $text -and $_.Exception.Message) {
            $text = $_.Exception.Message
        }
        $json = $null
        try { $json = $text | ConvertFrom-Json } catch { }
        return [pscustomobject]@{ Status = $status; Body = $text; Json = $json }
    }
}

# DEC-17 起 /seat/page 出参是 SeatVO，不再带 tenantCode（基类内部字段不外泄），
# 因此隔离性改用 endpointId 命名空间判定：默认租户端点不带前缀，其他租户为 t{租户码}_ 前缀。
function Test-TenantIsolation($result, $tenantCode) {
    if ($result.Status -ne 200 -or $null -eq $result.Json.data.list) {
        return @($false, "status=$($result.Status)")
    }
    $list = @($result.Json.data.list)
    if ($list.Count -eq 0) {
        return @($false, "列表为空")
    }
    if ($tenantCode -eq '000000') {
        $bad = @($list | Where-Object { $_.endpointId -match '^t[0-9]+_' })
        if ($bad.Count -gt 0) {
            return @($false, "混入其他租户端点：$(($bad.endpointId | Sort-Object -Unique) -join ',')")
        }
    } else {
        $bad = @($list | Where-Object { $_.endpointId -notmatch ('^t' + $tenantCode + '_') })
        if ($bad.Count -gt 0) {
            return @($false, "混入非本租户端点：$(($bad.endpointId | Sort-Object -Unique) -join ',')")
        }
    }
    return @($true, "count=$($list.Count), endpoints=$(($list.endpointId | Sort-Object -Unique) -join ',')")
}

$rootToken = Login $RootLogin $RootPassword "000000"
$tenantToken = Login $TenantLogin $TenantPassword "000001"

$rootCurrent = Call GET "/itxinfei-callcenter-aster/tenant/current" $rootToken
Record "root 当前租户" ($rootCurrent.Status -eq 200 -and $rootCurrent.Json.data.tenantCode -eq "000000" -and $rootCurrent.Json.data.platform -eq $true) "tenant=$($rootCurrent.Json.data.tenantCode), platform=$($rootCurrent.Json.data.platform)"

$tenantCurrent = Call GET "/itxinfei-callcenter-aster/tenant/current" $tenantToken
Record "租户一当前租户" ($tenantCurrent.Status -eq 200 -and $tenantCurrent.Json.data.tenantCode -eq "000001" -and $tenantCurrent.Json.data.platform -eq $false) "tenant=$($tenantCurrent.Json.data.tenantCode), platform=$($tenantCurrent.Json.data.platform)"

$tenantBoard = Call GET "/itxinfei-callcenter-aster/cdr/stats?date=$([DateTime]::Now.ToString('yyyy-MM-dd'))" $tenantToken
Record "租户账号工作台取数" ($tenantBoard.Status -eq 200 -and $tenantBoard.Json.code -eq 200) "status=$($tenantBoard.Status)"

$tenantRoleTree = Call GET "/itxinfei-callcenter-system/core/role/tree" $tenantToken $null "SYSTEM_ROLE"
$tenantRoleAliases = @($tenantRoleTree.Json.data | ForEach-Object { $_.alias })
Record "租户账号角色树" ($tenantRoleTree.Status -eq 200 -and $tenantRoleAliases -contains "tenant_admin") "roles=$($tenantRoleAliases -join ',')"

$rootSeat = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=50" $rootToken
$rootIso = Test-TenantIsolation $rootSeat "000000"
Record "root 业务查询只看默认租户" $rootIso[0] $rootIso[1]

$tenantSeat = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=50" $tenantToken
$tenantIso = Test-TenantIsolation $tenantSeat "000001"
Record "租户一业务查询只看本租户" $tenantIso[0] $tenantIso[1]

$platformPage = Call GET "/itxinfei-callcenter-aster/platform/tenant/page?pageNum=1&pageSize=20" $rootToken
Record "平台租户分页" ($platformPage.Status -eq 200 -and $platformPage.Json.data.total -ge 2) "total=$($platformPage.Json.data.total)"

$tenantPlatform = Call GET "/itxinfei-callcenter-aster/platform/tenant/page?pageNum=1&pageSize=20" $tenantToken
Record "租户账号禁止平台后台" ($tenantPlatform.Status -in 401,403) "status=$($tenantPlatform.Status)"

$tenantCross = Call POST "/itxinfei-callcenter-aster/trunk" $tenantToken @{ name = "B7越权"; host = "127.0.0.9"; trunkType = 1; tenantCode = "000000" }
Record "租户一不能写默认租户" ($tenantCross.Status -in 401,403) "status=$($tenantCross.Status)"

$rootCross = Call POST "/itxinfei-callcenter-aster/trunk" $rootToken @{ name = "B7越权"; host = "127.0.0.9"; trunkType = 1; tenantCode = "000001" }
Record "root 业务令牌不能越租户写入" ($rootCross.Status -in 401,403) "status=$($rootCross.Status)"

$enter = Call POST "/itxinfei-callcenter-aster/platform/tenant/000001/enter" $rootToken @{ reason = "B7隔离验收：进入租户一"; minutes = 10 }
$scopeToken = $enter.Json.data.accessToken
Record "平台进入租户签发作用域令牌" ($enter.Status -eq 200 -and $enter.Json.data.tenantCode -eq "000001" -and $enter.Json.data.expiresIn -eq 600 -and $scopeToken) "ttl=$($enter.Json.data.expiresIn)"

$scopeCurrent = Call GET "/itxinfei-callcenter-aster/tenant/current" $scopeToken
Record "作用域令牌租户" ($scopeCurrent.Status -eq 200 -and $scopeCurrent.Json.data.tenantCode -eq "000001" -and $scopeCurrent.Json.data.platform -eq $false) "tenant=$($scopeCurrent.Json.data.tenantCode)"

$scopeRoleTree = Call GET "/itxinfei-callcenter-system/core/role/tree" $scopeToken $null "SYSTEM_ROLE"
Record "作用域令牌角色树" ($scopeRoleTree.Status -eq 200 -and $scopeRoleTree.Json.code -eq 200) "status=$($scopeRoleTree.Status)"

$scopeSeat = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=50" $scopeToken
$scopeIso = Test-TenantIsolation $scopeSeat "000001"
Record "作用域令牌业务隔离" $scopeIso[0] $scopeIso[1]

$scopePlatform = Call GET "/itxinfei-callcenter-aster/platform/tenant/page?pageNum=1&pageSize=20" $scopeToken
Record "作用域令牌禁止平台后台" ($scopePlatform.Status -eq 401) "status=$($scopePlatform.Status)"

$scopeCross = Call POST "/itxinfei-callcenter-aster/trunk" $scopeToken @{ name = "B7作用域越权"; host = "127.0.0.9"; trunkType = 1; tenantCode = "000000" }
Record "作用域令牌不能写其他租户" ($scopeCross.Status -eq 401) "status=$($scopeCross.Status)"

$disable = Call POST "/itxinfei-callcenter-aster/platform/tenant/000001/status?enabled=false&reason=B7-test-disable" $rootToken
Record "停用租户一" ($disable.Status -eq 200 -and $disable.Json.data -eq $true) "status=$($disable.Status)"

$disabledBusiness = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10" $tenantToken
Record "停用后业务接口 403" ($disabledBusiness.Status -eq 403) "status=$($disabledBusiness.Status)"

$disabledInfo = Call GET "/itxinfei-callcenter-aster/tenant/current" $tenantToken
Record "停用后仍可读自身状态" ($disabledInfo.Status -eq 200 -and $disabledInfo.Json.data.enabled -eq 0) "enabled=$($disabledInfo.Json.data.enabled)"

$disabledScope = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10" $scopeToken
Record "停用后作用域令牌也 403" ($disabledScope.Status -eq 403) "status=$($disabledScope.Status)"

$enable = Call POST "/itxinfei-callcenter-aster/platform/tenant/000001/status?enabled=true&reason=B7-test-enable" $rootToken
Record "恢复租户一" ($enable.Status -eq 200 -and $enable.Json.data -eq $true) "status=$($enable.Status)"

$enabledOld = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10" $tenantToken
Record "恢复后旧令牌恢复访问" ($enabledOld.Status -eq 200) "status=$($enabledOld.Status)"

$tenantToken2 = Login $TenantLogin $TenantPassword "000001"
$enabledBusiness = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10" $tenantToken2
Record "恢复后重新登录业务 200" ($enabledBusiness.Status -eq 200) "status=$($enabledBusiness.Status)"

$enabledRoleTree = Call GET "/itxinfei-callcenter-system/core/role/tree" $tenantToken2 $null "SYSTEM_ROLE"
Record "恢复后重新登录角色树 200" ($enabledRoleTree.Status -eq 200 -and $enabledRoleTree.Json.code -eq 200) "status=$($enabledRoleTree.Status)"

$defaultDisable = Call POST "/itxinfei-callcenter-aster/platform/tenant/000000/status?enabled=false&reason=B7" $rootToken
Record "默认租户禁止停用" ($defaultDisable.Body.Contains("平台默认租户不能停用")) "body=$($defaultDisable.Json.message)"

$audit = Call GET "/itxinfei-callcenter-aster/platform/tenant/audit/page?pageNum=1&pageSize=50&targetTenant=000001" $rootToken
$actions = @($audit.Json.data.list | ForEach-Object { $_.action } | Sort-Object -Unique)
Record "平台操作审计" ($audit.Status -eq 200 -and $actions -contains "ENTER_TENANT" -and $actions -contains "DISABLE_TENANT" -and $actions -contains "ENABLE_TENANT") "actions=$($actions -join ',')"

Write-Host ""
Write-Host "验收结果：$($script:checks - $script:failures)/$($script:checks) 通过" -ForegroundColor Cyan
if ($script:failures -gt 0) {
    exit 1
}
exit 0
