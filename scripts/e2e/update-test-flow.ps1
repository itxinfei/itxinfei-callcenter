# 给测试流程的开始节点补上 ASR/TTS 模型（流程引擎要求，否则整条流程判为不可用）
param(
  [string]$BaseUrl = "http://127.0.0.1:9010",
  [string]$ClientBasic = "YWRtaW46U0Nld21t",
  [long]$Id = 118195365888000191
)

$ErrorActionPreference = "Stop"
$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Headers @{ "itxinfei-callcenter-auth" = "Basic $ClientBasic" } -ContentType "application/json; charset=utf-8" -Body (@{ loginId = "admin"; passWord = "123456"; grantType = "password"; tenantCode = "000000" } | ConvertTo-Json)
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
