param(
    [string]$BaseUrl = "http://127.0.0.1:9999",
    [string]$RootLogin = "root",
    [string]$RootPassword = "123456",
    [string]$TenantLogin = "root_t1",
    [string]$TenantPassword = "123456"
)

$ErrorActionPreference = "Stop"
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
    $basic = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("admin:SCewmm"))
    $headers = @{ "Content-Type" = "application/json"; "jpower-auth" = "Basic $basic" }
    $body = @{ loginId = $loginId; passWord = $password; tenantCode = $tenantCode; grantType = "password" } |
        ConvertTo-Json
    $response = Invoke-RestMethod -Uri "$BaseUrl/smart-auth/auth/login" -Method Post -Headers $headers -Body $body
    if ($response.code -ne 200 -or -not $response.data.accessToken) {
        throw "登录失败：$loginId / $tenantCode"
    }
    return $response.data.accessToken
}

function Call($method, $path, $token, $body = $null) {
    $params = @{
        Uri = "$BaseUrl$path"
        Method = $method
        Headers = @{ Authorization = "jpower $token"; "Content-Type" = "application/json" }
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

function GetTenantCodes($result) {
    $codes = @($result.Json.data.list | ForEach-Object { $_.tenantCode } | Sort-Object -Unique)
    return ,$codes
}

$rootToken = Login $RootLogin $RootPassword "000000"
$tenantToken = Login $TenantLogin $TenantPassword "000001"

$rootCurrent = Call GET "/smart-aster/tenant/current" $rootToken
Record "root 当前租户" ($rootCurrent.Status -eq 200 -and $rootCurrent.Json.data.tenantCode -eq "000000" -and $rootCurrent.Json.data.platform -eq $true) "tenant=$($rootCurrent.Json.data.tenantCode), platform=$($rootCurrent.Json.data.platform)"

$tenantCurrent = Call GET "/smart-aster/tenant/current" $tenantToken
Record "租户一当前租户" ($tenantCurrent.Status -eq 200 -and $tenantCurrent.Json.data.tenantCode -eq "000001" -and $tenantCurrent.Json.data.platform -eq $false) "tenant=$($tenantCurrent.Json.data.tenantCode), platform=$($tenantCurrent.Json.data.platform)"

$rootSeat = Call GET "/smart-aster/seat/page?pageNum=1&pageSize=50" $rootToken
$rootTenants = GetTenantCodes $rootSeat
Record "root 业务查询只看默认租户" ($rootSeat.Status -eq 200 -and $rootTenants.Count -eq 1 -and $rootTenants[0] -eq "000000") "tenants=$($rootTenants -join ',')"

$tenantSeat = Call GET "/smart-aster/seat/page?pageNum=1&pageSize=50" $tenantToken
$tenantTenants = GetTenantCodes $tenantSeat
Record "租户一业务查询只看本租户" ($tenantSeat.Status -eq 200 -and $tenantTenants.Count -eq 1 -and $tenantTenants[0] -eq "000001") "tenants=$($tenantTenants -join ',')"

$platformPage = Call GET "/smart-aster/platform/tenant/page?pageNum=1&pageSize=20" $rootToken
Record "平台租户分页" ($platformPage.Status -eq 200 -and $platformPage.Json.data.total -ge 2) "total=$($platformPage.Json.data.total)"

$tenantPlatform = Call GET "/smart-aster/platform/tenant/page?pageNum=1&pageSize=20" $tenantToken
Record "租户账号禁止平台后台" ($tenantPlatform.Status -eq 401 -and $tenantPlatform.Json.message -like "*仅平台管理员*") "status=$($tenantPlatform.Status)"

$tenantCross = Call POST "/smart-aster/trunk" $tenantToken @{ name = "B7越权"; host = "127.0.0.9"; trunkType = 1; tenantCode = "000000" }
Record "租户一不能写默认租户" ($tenantCross.Status -eq 401 -and $tenantCross.Json.message -like "*不能指定其他租户*") "status=$($tenantCross.Status)"

$rootCross = Call POST "/smart-aster/trunk" $rootToken @{ name = "B7越权"; host = "127.0.0.9"; trunkType = 1; tenantCode = "000001" }
Record "root 业务令牌不能越租户写入" ($rootCross.Status -eq 401 -and $rootCross.Json.message -like "*不能指定其他租户*") "status=$($rootCross.Status)"

$enter = Call POST "/smart-aster/platform/tenant/000001/enter" $rootToken @{ reason = "B7隔离验收：进入租户一"; minutes = 10 }
$scopeToken = $enter.Json.data.accessToken
Record "平台进入租户签发作用域令牌" ($enter.Status -eq 200 -and $enter.Json.data.tenantCode -eq "000001" -and $enter.Json.data.expiresIn -eq 600 -and $scopeToken) "ttl=$($enter.Json.data.expiresIn)"

$scopeCurrent = Call GET "/smart-aster/tenant/current" $scopeToken
Record "作用域令牌租户" ($scopeCurrent.Status -eq 200 -and $scopeCurrent.Json.data.tenantCode -eq "000001" -and $scopeCurrent.Json.data.platform -eq $false) "tenant=$($scopeCurrent.Json.data.tenantCode)"

$scopeSeat = Call GET "/smart-aster/seat/page?pageNum=1&pageSize=50" $scopeToken
$scopeTenants = GetTenantCodes $scopeSeat
Record "作用域令牌业务隔离" ($scopeSeat.Status -eq 200 -and $scopeTenants.Count -eq 1 -and $scopeTenants[0] -eq "000001") "tenants=$($scopeTenants -join ',')"

$scopePlatform = Call GET "/smart-aster/platform/tenant/page?pageNum=1&pageSize=20" $scopeToken
Record "作用域令牌禁止平台后台" ($scopePlatform.Status -eq 401) "status=$($scopePlatform.Status)"

$scopeCross = Call POST "/smart-aster/trunk" $scopeToken @{ name = "B7作用域越权"; host = "127.0.0.9"; trunkType = 1; tenantCode = "000000" }
Record "作用域令牌不能写其他租户" ($scopeCross.Status -eq 401) "status=$($scopeCross.Status)"

$disable = Call POST "/smart-aster/platform/tenant/000001/status?enabled=false&reason=B7-test-disable" $rootToken
Record "停用租户一" ($disable.Status -eq 200 -and $disable.Json.data -eq $true) "status=$($disable.Status)"

$disabledBusiness = Call GET "/smart-aster/seat/page?pageNum=1&pageSize=10" $tenantToken
Record "停用后业务接口 403" ($disabledBusiness.Status -eq 403) "status=$($disabledBusiness.Status)"

$disabledInfo = Call GET "/smart-aster/tenant/current" $tenantToken
Record "停用后仍可读自身状态" ($disabledInfo.Status -eq 200 -and $disabledInfo.Json.data.enabled -eq 0) "enabled=$($disabledInfo.Json.data.enabled)"

$disabledScope = Call GET "/smart-aster/seat/page?pageNum=1&pageSize=10" $scopeToken
Record "停用后作用域令牌也 403" ($disabledScope.Status -eq 403) "status=$($disabledScope.Status)"

$enable = Call POST "/smart-aster/platform/tenant/000001/status?enabled=true&reason=B7-test-enable" $rootToken
Record "恢复租户一" ($enable.Status -eq 200 -and $enable.Json.data -eq $true) "status=$($enable.Status)"

$enabledBusiness = Call GET "/smart-aster/seat/page?pageNum=1&pageSize=10" $tenantToken
Record "恢复后业务接口 200" ($enabledBusiness.Status -eq 200) "status=$($enabledBusiness.Status)"

$defaultDisable = Call POST "/smart-aster/platform/tenant/000000/status?enabled=false&reason=B7" $rootToken
Record "默认租户禁止停用" ($defaultDisable.Body.Contains("平台默认租户不能停用")) "body=$($defaultDisable.Json.message)"

$audit = Call GET "/smart-aster/platform/tenant/audit/page?pageNum=1&pageSize=50&targetTenant=000001" $rootToken
$actions = @($audit.Json.data.list | ForEach-Object { $_.action } | Sort-Object -Unique)
Record "平台操作审计" ($audit.Status -eq 200 -and $actions -contains "ENTER_TENANT" -and $actions -contains "DISABLE_TENANT" -and $actions -contains "ENABLE_TENANT") "actions=$($actions -join ',')"

Write-Host ""
Write-Host "验收结果：$($script:checks - $script:failures)/$($script:checks) 通过" -ForegroundColor Cyan
if ($script:failures -gt 0) {
    exit 1
}
exit 0
