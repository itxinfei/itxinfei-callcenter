# 用接口建一条最小呼出测试流程：开始 → 放音 10 秒 → 结束
param(
  [string]$BaseUrl = "http://127.0.0.1:9010",
  [string]$ClientBasic = "YWRtaW46U0Nld21t"
)

$ErrorActionPreference = "Stop"
$loginBody = @{ loginId = "admin"; passWord = "123456"; grantType = "password"; tenantCode = "000000" } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Headers @{ "itxinfei-callcenter-auth" = "Basic $ClientBasic" } -ContentType "application/json; charset=utf-8" -Body $loginBody
$token = $login.data.accessToken
$headers = @{ Authorization = "itxinfei-callcenter $token" }

$flow = @(
  @{ code = "s1"; name = "开始"; type = "start"; nextNode = "say1" },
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
  $r = $_.Exception.Response
  if ($r) {
    $sr = New-Object System.IO.StreamReader($r.GetResponseStream())
    "BODY: " + $sr.ReadToEnd()
  }
}
