# 轻量 HTTP 接口压测：已登录态查询并发（临时脚本，跑完即删）
#
# 实现说明：请求统一走 System.Net.Http.HttpClient 单例（每个线程一个、全程复用连接）。
# 不要用 Invoke-RestMethod 改回本脚本——PS7 的 Invoke-RestMethod 每次调用新建连接，
# 并发一高（实测 50 线程）就会把 Windows 临时端口打进 TIME_WAIT，报出大量假失败。
param(
  [string]$BaseUrl = 'http://127.0.0.1:9010',
  [int]$Threads = 20,
  [int]$DurationSec = 30
)
$ErrorActionPreference = 'Continue'
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$loginBody = '{"loginId":"admin","passWord":"' + $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD + '","grantType":"password","tenantCode":"000000"}'
$authHeader = @{ 'itxinfei-callcenter-auth' = 'Basic ' + $env:ITXINFEI_CALLCENTER_ADMIN_BASIC }

# 主线程预热：确认服务可用并拿一个 token
try {
  $r = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -ContentType 'application/json' -Headers $authHeader -Body $loginBody -TimeoutSec 15
  if ($r.code -ne 200) { Write-Output "登录预检失败 code=$($r.code)"; exit 1 }
} catch { Write-Output "登录预检异常: $($_.Exception.Message)"; exit 1 }

$scriptBlock = {
  param($BaseUrl, $DurationSec, $loginBody, $authB64)
  $client = New-Object System.Net.Http.HttpClient
  $client.Timeout = [TimeSpan]::FromSeconds(15)
  $loginReq = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Post, "$BaseUrl/itxinfei-callcenter-auth/auth/login")
  $loginReq.Content = New-Object System.Net.Http.StringContent($loginBody, [System.Text.Encoding]::UTF8, 'application/json')
  $loginReq.Headers.Add('itxinfei-callcenter-auth', ('Basic ' + $authB64))
  $loginText = $client.SendAsync($loginReq).GetAwaiter().GetResult().Content.ReadAsStringAsync().GetAwaiter().GetResult()
  $token = ([regex]::Match($loginText, '"accessToken"\s*:\s*"([^"]+)"')).Groups[1].Value
  if (-not $token) { return @{ Ok = 0; Err = 1; Times = (New-Object System.Collections.Generic.List[double]) } }
  $urls = @(
    "$BaseUrl/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=20",
    "$BaseUrl/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10"
  )
  $ok = 0; $err = 0; $times = New-Object System.Collections.Generic.List[double]
  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  while ($sw.Elapsed.TotalSeconds -lt $DurationSec) {
    foreach ($u in $urls) {
      $req = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Get, $u)
      $req.Headers.Add('Authorization', "itxinfei-callcenter $token")
      $t = [System.Diagnostics.Stopwatch]::StartNew()
      try {
        $resp = $client.SendAsync($req).GetAwaiter().GetResult()
        $txt = $resp.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        $t.Stop(); $times.Add($t.Elapsed.TotalMilliseconds)
        if ($resp.StatusCode -eq [System.Net.HttpStatusCode]::OK -and $txt -match '"code"\s*:\s*200') { $ok++ } else { $err++ }
      } catch { $t.Stop(); $err++ }
    }
  }
  $sw.Stop()
  $client.Dispose()
  return @{ Ok = $ok; Err = $err; Times = $times }
}

$authB64 = $env:ITXINFEI_CALLCENTER_ADMIN_BASIC
$pool = [runspacefactory]::CreateRunspacePool(1, $Threads)
$pool.Open()
$runspaces = @()
1..$Threads | ForEach-Object {
  $ps = [powershell]::Create().AddScript($scriptBlock).AddArgument($BaseUrl).AddArgument($DurationSec).AddArgument($loginBody).AddArgument($authB64)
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
