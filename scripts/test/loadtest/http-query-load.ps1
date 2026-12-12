# 轻量 HTTP 接口压测：已登录态查询并发（临时脚本，跑完即删）
param(
  [string]$BaseUrl = 'http://127.0.0.1:9999',
  [int]$Threads = 20,
  [int]$DurationSec = 30
)
$ErrorActionPreference = 'Continue'
$loginBody = '{"loginId":"admin","passWord":"123456","grantType":"password","tenantCode":"000000"}'
$authHeader = @{ 'itxinfei-callcenter-auth' = 'Basic YWRtaW46U0Nld21t' }

# 主线程预热：确认服务可用并拿一个 token
try {
  $r = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -ContentType 'application/json' -Headers $authHeader -Body $loginBody -TimeoutSec 15
  if ($r.code -ne 200) { Write-Output "登录预检失败 code=$($r.code)"; exit 1 }
} catch { Write-Output "登录预检异常: $($_.Exception.Message)"; exit 1 }

$scriptBlock = {
  param($BaseUrl, $Threads, $DurationSec, $loginBody, $authB64)
  $authHeader = @{ 'itxinfei-callcenter-auth' = ('Basic ' + $authB64) }
  $login = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -ContentType 'application/json' -Headers $authHeader -Body $loginBody -TimeoutSec 15
  if ($login.code -ne 200) { return @{ ok = $false; errs = 1 } }
  $token = $login.data.accessToken
  $headers = @{ 'Authorization' = "itxinfei-callcenter $token" }
  $urls = @(
    "$BaseUrl/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=20",
    "$BaseUrl/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10"
  )
  $ok = 0; $err = 0; $times = New-Object System.Collections.Generic.List[double]
  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  while ($sw.Elapsed.TotalSeconds -lt $DurationSec) {
    foreach ($u in $urls) {
      $t = [System.Diagnostics.Stopwatch]::StartNew()
      try {
        $resp = Invoke-RestMethod -Uri $u -Headers $headers -TimeoutSec 10
        $t.Stop()
        if ($resp.code -eq 200) { $script:ok++; $times.Add($t.Elapsed.TotalMilliseconds) }
        else { $script:err++ }
      } catch { $t.Stop(); $script:err++ }
    }
  }
  $sw.Stop()
  return @{ Ok = $ok; Err = $err; Times = $times }
}

$authB64 = 'YWRtaW46U0Nld21t'
$pool = [runspacefactory]::CreateRunspacePool(1, $Threads)
$pool.Open()
$runspaces = @()
1..$Threads | ForEach-Object {
  $ps = [powershell]::Create().AddScript($scriptBlock).AddArgument($BaseUrl).AddArgument($Threads).AddArgument($DurationSec).AddArgument($loginBody).AddArgument($authB64)
  $ps.RunspacePool = $pool
  $runspaces += [pscustomobject]@{ Ps = $ps; Handle = $ps.BeginInvoke() }
}
$allOk = 0; $allErr = 0; $allTimes = New-Object System.Collections.Generic.List[double]
foreach ($rs in $runspaces) {
  $res = $rs.Ps.EndInvoke($rs.Handle)
  $allOk += [int]$res.Ok; $allErr += [int]$res.Err
  foreach ($t in @($res.Times)) { $allTimes.Add([double]$t) }
  $rs.Ps.Dispose()
}
$pool.Close(); $pool.Dispose()

$sorted = $allTimes | Sort-Object
function Pct($arr, $p) { if ($arr.Count -eq 0) { return 0 }; $idx = [math]::Min($arr.Count - 1, [int][math]::Floor($arr.Count * $p)); return [math]::Round($arr[$idx], 1) }
$totalReq = $allOk + $allErr
Write-Output ("总请求={0} 成功={1} 失败={2} 错误率={3}%" -f $totalReq, $allOk, $allErr, [math]::Round(100*$allErr/[math]::Max(1,$totalReq),2))
if ($sorted.Count -gt 0) {
  Write-Output ("RT(ms): min={0} p50={1} p95={2} p99={3} max={4}" -f [math]::Round($sorted[0],1), (Pct $sorted 0.5), (Pct $sorted 0.95), (Pct $sorted 0.99), [math]::Round($sorted[-1],1))
}
