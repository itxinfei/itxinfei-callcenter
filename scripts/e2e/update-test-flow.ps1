# 给测试流程的开始节点补上 ASR/TTS 模型（流程引擎要求，否则整条流程判为不可用）
#
# 口令走环境变量（同 outbound-matrix / patch-test-flow）：
#   ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
# 用法：
#   pwsh -NoProfile -File scripts/e2e/update-test-flow.ps1 -Id 2005574674632085505
param(
  [string]$BaseUrl = "http://127.0.0.1:9010",
  [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
  [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
  [string]$LoginId = "admin",
  [string]$TenantCode = "000000",
  [long]$Id = 0
)

$ErrorActionPreference = "Stop"
if (-not $Password -or -not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD / ITXINFEI_CALLCENTER_ADMIN_BASIC" }
if ($Id -le 0) { throw "请用 -Id 指定要修的流程 ID" }

$loginBody = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Headers @{ "itxinfei-callcenter-auth" = "Basic $ClientBasic" } -ContentType "application/json; charset=utf-8" -Body $loginBody
$headers = @{ Authorization = "itxinfei-callcenter $($login.data.accessToken)" }

$flow = @(
  @{ code = "s1"; name = "开始"; type = "start"; nextNode = "say1"; asr = "dashscope"; tts = "dashscope" },
  @{ code = "say1"; name = "放音10秒"; type = "say"; play = "'/var/lib/asterisk/sounds/itx-test-tone'"; nextNode = "end" }
)

$body = @{
  id        = $Id
  routeCode = "huchu-tone"
  routeName = "呼出测试-放音10秒"
  process   = 2
  priority  = 1
  status    = $true
  type      = 1
  flow      = $flow
} | ConvertTo-Json -Depth 10

$r = Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-aster/ivr-flow" -Method Put -Headers $headers -ContentType "application/json; charset=utf-8" -Body $body -SkipHttpErrorCheck
"code=$($r.StatusCode) body=$($r.Content)"
