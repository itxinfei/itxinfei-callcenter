# 清理本轮外呼回归留下的测试数据：UAS* 测试任务 + 临时测试流程
param(
  [string]$BaseUrl = "http://127.0.0.1:9010",
  [string]$ClientBasic = "YWRtaW46U0Nld21t",
  [string]$TaskLike = "UAS",
  [long]$FlowId = 118195365888000191,
  [switch]$DryRun
)

$ErrorActionPreference = "Stop"

function Login {
  $r = Invoke-RestMethod -Method Post -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" `
    -Headers @{ "itxinfei-callcenter-auth" = "Basic $ClientBasic" } -ContentType "application/json; charset=utf-8" `
    -Body (@{ loginId = "admin"; passWord = "123456"; grantType = "password"; tenantCode = "000000" } | ConvertTo-Json)
  return $r.data.accessToken
}

function Api([string]$method, [string]$path) {
  $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
  $r = Invoke-WebRequest -Uri "$BaseUrl$path" -Method $method -Headers $headers -SkipHttpErrorCheck
  return ($r.Content | ConvertFrom-Json)
}

$script:token = Login
"登录完成"

# 1. 外呼任务
$page = Api Get "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=200"
$list = if ($page.data.list) { $page.data.list } else { $page.data.records }
$targets = $list | Where-Object { $_.name -like "*$TaskLike*" }
"命中测试任务 $($targets.Count) 条："
$targets | ForEach-Object { "  $($_.id)  $($_.name)  status=$($_.status)" }

if (-not $DryRun) {
  foreach ($t in $targets) {
    $res = Api Delete "/itxinfei-callcenter-aster/outbound/$($t.id)"
    "  删除 $($t.id) -> code=$($res.code) $($res.msg)"
  }
}

# 2. 临时测试流程
if ($FlowId -gt 0) {
  if ($DryRun) { "将删除流程 $FlowId" }
  else {
    $res = Api Delete "/itxinfei-callcenter-aster/ivr-flow/$FlowId"
    "删除流程 $FlowId -> code=$($res.code) $($res.msg)"
  }
}

# 3. 复核
$page2 = Api Get "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=200"
$list2 = if ($page2.data.list) { $page2.data.list } else { $page2.data.records }
$left = $list2 | Where-Object { $_.name -like "*$TaskLike*" }
"复核：剩余测试任务 $($left.Count) 条；总任务 $($list2.Count) 条"
