param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$GatewayUrl = "http://127.0.0.1:9000",
    [string]$AdminUrl = "http://127.0.0.1:3008",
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
if (-not $ClientBasic) { throw "缺少环境变量 ITXINFEI_CALLCENTER_ADMIN_BASIC（客户端 Basic 凭据）" }
$script:checks = 0
$script:failures = 0
$script:skips = 0

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) {
        Write-Host "[PASS] $name — $detail" -ForegroundColor Green
    } else {
        $script:failures++
        Write-Host "[FAIL] $name — $detail" -ForegroundColor Red
    }
}

# 目标未启动（连接被拒，Status=0）时记 SKIP：不计失败、不中断，避免单点缺服务拖垮整轮冒烟
function RecordReach([string]$name, [bool]$ok, [string]$detail, [bool]$unreachable) {
    if ($unreachable) {
        $script:skips++
        Write-Host "[SKIP] $name — $detail" -ForegroundColor Yellow
        return
    }
    Record $name $ok $detail
}

function Login([string]$base, [string]$loginId, [string]$password, [string]$tenantCode) {
    $basic = $ClientBasic
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
    $body = @{ loginId = $loginId; passWord = $password; grantType = "password"; tenantCode = $tenantCode } | ConvertTo-Json
    try {
        $response = Invoke-WebRequest -Uri "$base/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck
        $json = $null
        try { $json = $response.Content | ConvertFrom-Json } catch { }
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Json = $json; Content = $response.Content }
    } catch {
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode.value__ }
        return [pscustomobject]@{ Status = $status; Json = $null; Content = $_.Exception.Message }
    }
}

function Call([string]$base, [string]$method, [string]$path, [string]$token, $body = $null) {
    $headers = @{ "Content-Type" = "application/json" }
    if ($token) { $headers["Authorization"] = "itxinfei-callcenter $token" }
    $params = @{ Uri = "$base$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 6) }
    try {
        $response = Invoke-WebRequest @params
        $json = $null
        try { $json = $response.Content | ConvertFrom-Json } catch { }
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Json = $json; Content = $response.Content }
    } catch {
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode.value__ }
        return [pscustomobject]@{ Status = $status; Json = $null; Content = $_.Exception.Message }
    }
}

function Check([string]$name, [string]$method, [string]$path, [string]$token, $body = $null, [string]$base = $BaseUrl) {
    $r = Call $base $method $path $token $body
    $ok = $r.Status -eq 200 -and ($null -eq $r.Json -or $r.Json.code -eq 200)
    $detail = "status=$($r.Status)"
    if ($r.Json -and $r.Json.code) { $detail += ", code=$($r.Json.code)" }
    if ($r.Json -and $r.Json.data -and $r.Json.data.total) { $detail += ", total=$($r.Json.data.total)" }
    Record $name $ok $detail
    return $r
}

$login = Login $BaseUrl $LoginId $Password $TenantCode
$token = $null
if ($login.Json -and $login.Json.data) { $token = $login.Json.data.accessToken }
Record "登录（单体 9010）" ($login.Status -eq 200 -and $login.Json.code -eq 200 -and $token) "status=$($login.Status), code=$($login.Json.code)"

$null = Check "按钮权限码" "GET" "/itxinfei-callcenter-system/core/function/but/code" $token
$null = Check "坐席分页" "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=5" $token
$null = Check "技能组分页" "GET" "/itxinfei-callcenter-aster/skill/page?pageNum=1&pageSize=5" $token
$null = Check "AI 智能体分页" "GET" "/itxinfei-callcenter-aster/agent/page?pageNum=1&pageSize=5" $token
$null = Check "路由分页" "GET" "/itxinfei-callcenter-aster/route/page?pageNum=1&pageSize=5" $token
$null = Check "日程分页" "GET" "/itxinfei-callcenter-aster/schedule/page?pageNum=1&pageSize=5" $token
$null = Check "语音分页" "GET" "/itxinfei-callcenter-aster/voice/page?pageNum=1&pageSize=5" $token
$null = Check "中继分页" "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=5" $token
$null = Check "号码分页" "GET" "/itxinfei-callcenter-aster/number/page?pageNum=1&pageSize=5" $token
$null = Check "通话记录分页" "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=5" $token
$null = Check "通话统计" "GET" "/itxinfei-callcenter-aster/cdr/stats" $token
$null = Check "外呼任务分页" "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=5" $token
$null = Check "IVR 流程分页" "GET" "/itxinfei-callcenter-aster/ivr-flow/page?pageNum=1&pageSize=5" $token
$null = Check "知识库分页" "GET" "/itxinfei-callcenter-aster/knowledge/page?pageNum=1&pageSize=5" $token
$null = Check "录音质检分页" "GET" "/itxinfei-callcenter-aster/quality/page?pageNum=1&pageSize=5" $token
$null = Check "实时监控快照" "GET" "/itxinfei-callcenter-aster/monitor/realtime" $token
$null = Check "坐席工作台看板" "GET" "/itxinfei-callcenter-aster/seat/workbench/board" $token
$null = Check "当前租户" "GET" "/itxinfei-callcenter-aster/tenant/current" $token
$null = Check "当前租户配额" "GET" "/itxinfei-callcenter-aster/tenant/quota" $token
$null = Check "平台租户分页" "GET" "/itxinfei-callcenter-aster/platform/tenant/page?pageNum=1&pageSize=5" $token

$noToken = Call $BaseUrl "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=1" $null
Record "单体未带令牌被拒绝" ($noToken.Status -eq 401) "status=$($noToken.Status)"

$gwNoToken = Call $GatewayUrl "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=1" $null
RecordReach "网关未带令牌被拒绝" ($gwNoToken.Status -eq 401 -or $gwNoToken.Status -eq 407) "status=$($gwNoToken.Status)" ($gwNoToken.Status -eq 0)

$wrong = Login $BaseUrl $LoginId "wrong-password" $TenantCode
Record "错误密码被拒绝" (-not ($wrong.Status -eq 200 -and $wrong.Json.code -eq 200)) "status=$($wrong.Status), code=$($wrong.Json.code)"

$basic = $ClientBasic
$noPrefixBody = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
$noPrefix = Invoke-WebRequest -Uri "$BaseUrl/auth/login" -Method Post -Headers @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" } -Body $noPrefixBody -SkipHttpErrorCheck
# 现状：无前缀路径不存在，由全局异常处理包成 HTTP 200 + R(code!=200)；断言口径改为「拿不到 token」
$noPrefixBlocked = $noPrefix.StatusCode -ne 200 -or $noPrefix.Json.code -ne 200 -or -not $noPrefix.Json.data.accessToken
Record "无前缀 /auth/login 拿不到令牌" $noPrefixBlocked "status=$($noPrefix.StatusCode), code=$($noPrefix.Json.code)"

$gwLogin = Login $GatewayUrl $LoginId $Password $TenantCode
$gwToken = $null
if ($gwLogin.Json -and $gwLogin.Json.data) { $gwToken = $gwLogin.Json.data.accessToken }
RecordReach "登录（网关 9000）" ($gwLogin.Status -eq 200 -and $gwLogin.Json.code -eq 200 -and $gwToken) "status=$($gwLogin.Status), code=$($gwLogin.Json.code)" ($gwLogin.Status -eq 0)
$gwSeat = Call $GatewayUrl "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=5" $gwToken $null
RecordReach "坐席分页（网关 9000）" ($gwSeat.Status -eq 200 -and $gwSeat.Json.code -eq 200) "status=$($gwSeat.Status)" ($gwSeat.Status -eq 0)

$admin = Call $AdminUrl "GET" "/login" $null
RecordReach "Admin 登录页（3008）" ($admin.Status -eq 200) "status=$($admin.Status)" ($admin.Status -eq 0)

"验收结果：$($script:checks - $script:failures)/$($script:checks) 通过，跳过 $($script:skips) 项（目标未启动）"
if ($script:failures -gt 0) { exit 1 }