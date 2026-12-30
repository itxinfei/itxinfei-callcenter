# 把已有流程补成「开始 → 放音 10 秒 → 结束」的最小可用流程
#
# 场景：早期建的测试流程 process 为空（没有开始节点/放音节点），外呼时 AGI 取不到流程
# 直接挂断，通话 0 秒；补上节点后就能正常放音、产生时长与录音。
# 保留原 routeCode / routeName，只改 flow。
#
# 口令走环境变量（同 smoke-test.ps1）：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/patch-test-flow.ps1 -Id 2005574674632085505,2035683943498420226
param(
  [string]$BaseUrl = "http://127.0.0.1:9010",
  [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
  [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
  [long[]]$Id = @(),
  [string]$ToneFile = "/var/lib/asterisk/sounds/itx-test-tone"
)

$ErrorActionPreference = "Stop"
if (-not $Password -or -not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD / ITXINFEI_CALLCENTER_ADMIN_BASIC" }
if (-not $Id -or $Id.Count -eq 0) { throw "用 -Id 指定要补的流程ID" }

$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Headers @{ "itxinfei-callcenter-auth" = "Basic $ClientBasic" } -ContentType "application/json; charset=utf-8" -Body (@{ loginId = "admin"; passWord = $Password; grantType = "password"; tenantCode = "000000" } | ConvertTo-Json)
$headers = @{ Authorization = "itxinfei-callcenter $($login.data.accessToken)" }

$flow = @(
  @{ code = "s1"; name = "开始"; type = "start"; nextNode = "say1"; asr = "dashscope"; tts = "dashscope" },
  @{ code = "say1"; name = "放音10秒"; type = "say"; play = "'$ToneFile'"; nextNode = "end" }
)

foreach ($flowId in $Id) {
  $detail = (Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-aster/ivr-flow/$flowId" -Headers $headers).data
  if (-not $detail) { "SKIP id=$flowId 查不到"; continue }
  $body = @{
    id        = $flowId
    routeCode = $detail.routeCode
    routeName = $detail.routeName
    process   = $detail.process
    priority  = if ($detail.priority -and [int]$detail.priority -gt 0) { [int]$detail.priority } else { 1 }
    status    = $true
    type      = if ($detail.type) { $detail.type } else { 1 }
    flow      = $flow
  } | ConvertTo-Json -Depth 10
  $r = Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-aster/ivr-flow" -Method Put -Headers $headers -ContentType "application/json; charset=utf-8" -Body $body -SkipHttpErrorCheck
  $json = $r.Content | ConvertFrom-Json
  "PATCH id=$flowId code=$($detail.routeCode) name=$($detail.routeName) -> code=$($json.code) msg=$($json.message)"
}
