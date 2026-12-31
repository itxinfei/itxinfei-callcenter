# 用接口建一条最小呼出测试流程：开始 → 放音 10 秒 → 结束
# 口令与 smoke-test.ps1 / outbound-matrix.ps1 同一口径，走环境变量：
#   ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
param(
  [string]$BaseUrl = "http://127.0.0.1:9010",
  [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
  [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' })
)

$ErrorActionPreference = "Stop"
if (-not $Password -or -not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD / ITXINFEI_CALLCENTER_ADMIN_BASIC" }
# 凭据只放纯 base64，容错去掉误写的 "Basic " 前缀（下面统一拼）
$ClientBasic = ($ClientBasic -replace '^\s*Basic\s+', '').Trim()
$loginBody = @{ loginId = "admin"; passWord = $Password; grantType = "password"; tenantCode = "000000" } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Headers @{ "itxinfei-callcenter-auth" = "Basic $ClientBasic" } -ContentType "application/json; charset=utf-8" -Body $loginBody
if ($login.code -ne 200 -or -not $login.data.accessToken) { throw "登录失败: code=$($login.code) msg=$($login.message)（Basic 凭据要给纯 base64，不要带 Basic 前缀）" }
$token = $login.data.accessToken
$headers = @{ Authorization = "itxinfei-callcenter $token" }

$flow = @(
  @{ code = "s1"; name = "开始"; type = "start"; nextNode = "say1"; asr = "dashscope"; tts = "dashscope" },
  @{ code = "say1"; name = "放音10秒"; type = "say"; play = "'/var/lib/asterisk/sounds/itx-test-tone'"; nextNode = "end" }
)

$body = @{
  routeCode = "huchu-tone"
  routeName = "呼出测试-放音10秒"
  process   = 2
  priority  = 1
  status    = $true
  type      = 1
  flow      = $flow
} | ConvertTo-Json -Depth 10

try {
  $res = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-aster/ivr-flow" -Headers $headers -ContentType "application/json; charset=utf-8" -Body $body
  "CREATED code=$($res.code) id=$($res.data)"
} catch {
  "FAILED: $($_.Exception.Message)"
  # PS7 下 Response 是 HttpResponseMessage，读不到流；错误正文在 ErrorDetails 里
  if ($_.ErrorDetails -and $_.ErrorDetails.Message) { "BODY: " + $_.ErrorDetails.Message }
}
