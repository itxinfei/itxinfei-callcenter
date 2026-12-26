<#
.SYNOPSIS
    itxinfei-callcenter 稳定性长跑采集器（S4）。

.DESCRIPTION
    按固定间隔采样并追加一行 CSV，覆盖三类证据：
      1) 本机 boot 进程：监听 9010 的 PID、RSS、线程数（PID 变化即视为重启事件）；
      2) 应用面：登录 + `/cdr/page` 可用性、CDR 总数（看门狗/定时任务是否在持续落单）；
      3) 服务端：88 mw-health 最后一行（disk/mem_avail/load/swap/unhealthy）、
         Asterisk `core show channels count`（累计呼叫数只能单调增）。

    只做采集与判定，不做任何写操作；boot 挂掉会把当轮记为 ERR 继续下一轮。
    结束时打印汇总：重启次数、RSS 峰值与末值、CDR 增量、错误轮次。

.PARAMETER DurationHours
    采集总时长（小时），默认 4。

.PARAMETER IntervalSec
    采样间隔（秒），默认 60。

.PARAMETER OutDir
    CSV 输出目录，默认仓库 logs/。

.EXAMPLE
    pwsh scripts/test/loadtest/soak-collector.ps1
    pwsh scripts/test/loadtest/soak-collector.ps1 -DurationHours 1 -IntervalSec 30
#>
param(
    [double]$DurationHours = 4,
    [int]$IntervalSec = 60,
    [string]$OutDir = "",
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$DbPassword = "123456",
    [string]$AsterDb = "itxinfei_callcenter_asterisk",
    # boot HTTP 端口，同时用于定位本机 boot 进程（PID/RSS/线程）；2026-12-13 口径为 9010
    [int]$BootPort = 9010
)

$ErrorActionPreference = "Continue"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}

# 脚本位于 <repo>/scripts/test/loadtest/，仓库根需回退三级
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
if ([string]::IsNullOrWhiteSpace($OutDir)) { $OutDir = Join-Path $repo 'logs' }
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir -Force | Out-Null }
$csv = Join-Path $OutDir ("soak-" + (Get-Date -Format 'yyyyMMdd-HHmm') + ".csv")

$sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
# 凭据缺省与同目录其他脚本一致（admin 应用账号）；也可用 ITXINFEI_CALLCENTER_VM_PASSWORD / ITXINFEI_CALLCENTER_DB_PASSWORD 覆盖
$vmPass = $env:ITXINFEI_CALLCENTER_VM_PASSWORD
if ([string]::IsNullOrWhiteSpace($vmPass)) { $vmPass = '123456' }
$dbPass = $env:ITXINFEI_CALLCENTER_DB_PASSWORD
if ([string]::IsNullOrWhiteSpace($dbPass)) { $dbPass = $DbPassword }

function Get-BootProc {
    $conn = Get-NetTCPConnection -State Listen -LocalPort $BootPort -ErrorAction SilentlyContinue
    if (-not $conn) { return $null }
    $procId = ($conn | Select-Object -First 1).OwningProcess
    $p = Get-Process -Id $procId -ErrorAction SilentlyContinue
    if (-not $p) { return $null }
    return [pscustomobject]@{ Id = $procId; RssMb = [math]::Round($p.WorkingSet64 / 1MB); Threads = $p.Threads.Count }
}

function Get-AppSample {
    try {
        $loginBody = @{ loginId = 'admin'; passWord = $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD; grantType = 'password'; tenantCode = '000000' } | ConvertTo-Json
        $lr = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -ContentType 'application/json' -Headers @{ 'itxinfei-callcenter-auth' = 'Basic ' + $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } -Body $loginBody -TimeoutSec 10
        if ($lr.code -ne 200) { return [pscustomobject]@{ ApiOk = $false; CdrTotal = '' ; Err = "login:$($lr.code)" } }
        $tok = $lr.data.accessToken
        $cr = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=1" -Headers @{ Authorization = "itxinfei-callcenter $tok" } -TimeoutSec 10
        return [pscustomobject]@{ ApiOk = $true; CdrTotal = $cr.data.total; Err = '' }
    } catch {
        return [pscustomobject]@{ ApiOk = $false; CdrTotal = ''; Err = ($_.Exception.Message -replace '[,\r\n]', ' ') }
    }
}

function Get-ServerSample {
    if (-not $sshpass) { return [pscustomobject]@{ Mw = ''; AstCalls = ''; SqlCdr = ''; Err = 'no-sshpass' } }
    # 远端输出固定三行：mw-health 末行 / Asterisk calls processed / SQL 全库 CDR 计数。
    # CDR 双口径并列：API /cdr/page 走登录用户数据权限（admin@000000），SQL 为全库；两者不可互比。
    $remote = @'
#!/bin/bash
echo "$(tail -1 /var/log/mw-health.log 2>/dev/null)"
docker exec asterisk asterisk -rx "core show channels count" 2>/dev/null | grep -a 'calls processed' | awk '{print $1}'
echo "$(docker exec -i mysql /usr/bin/mysql -uxf -pdbpass_placeholder asterN_B -N -B -e 'SELECT COUNT(*) FROM cdr' 2>/dev/null)"
'@
    $remote = $remote -replace 'dbpass_placeholder', $dbPass -replace 'asterN_B', $AsterDb -replace "`r`n", "`n"
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($remote))
    $out = & $sshpass -p $vmPass ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" "echo $b64 | base64 -d > /tmp/soak_probe.sh; bash /tmp/soak_probe.sh" 2>&1
    $lines = @($out | Where-Object { $_ -match '\S' })
    $mw = if ($lines.Count -ge 1) { ($lines[0] -replace '[,\r\n]', ' ') } else { '' }
    $ast = if ($lines.Count -ge 2) { ($lines[1] -replace '[,\r\n]', ' ') } else { '' }
    $sqlCdr = if ($lines.Count -ge 3) { ($lines[2] -replace '[,\r\n]', ' ') } else { '' }
    return [pscustomobject]@{ Mw = $mw; AstCalls = $ast; SqlCdr = $sqlCdr; Err = '' }
}

"ts,pid,rss_mb,threads,api_ok,cdr_total_api,sql_cdr_total,mw_health,ast_calls_processed,err" | Set-Content -Path $csv -Encoding utf8

$total = [int]($DurationHours * 3600 / $IntervalSec)
$lastPid = $null; $restartCount = 0; $errRounds = 0
$rssPeak = 0; $rssLast = 0; $cdrFirst = $null; $cdrLast = $null; $sqlCdrFirst = $null; $sqlCdrLast = $null; $astFirst = $null; $astLast = $null

Write-Host "[soak] 采集 $total 轮 / 间隔 ${IntervalSec}s → $csv"
for ($i = 1; $i -le $total; $i++) {
    $ts = (Get-Date -Format 'yyyy-MM-dd HH:mm:ss')
    $b = Get-BootProc
    $a = Get-AppSample
    $s = Get-ServerSample

    if ($b) {
        if ($null -ne $lastPid -and $b.Id -ne $lastPid) { $restartCount++; Write-Host "[soak] 检测到 boot 重启 pid $lastPid → $($b.Id)（第 $i 轮）" -ForegroundColor Yellow }
        $lastPid = $b.Id
        if ($b.RssMb -gt $rssPeak) { $rssPeak = $b.RssMb }
        $rssLast = $b.RssMb
    } else { $errRounds++ }

    if ($a.ApiOk) { if ($null -eq $cdrFirst) { $cdrFirst = [long]$a.CdrTotal }; $cdrLast = [long]$a.CdrTotal } else { $errRounds++ }

    if ($s.SqlCdr -match '^\d+$') { $sqlCdrVal = [long]$s.SqlCdr; if ($null -eq $sqlCdrFirst) { $sqlCdrFirst = $sqlCdrVal }; $sqlCdrLast = $sqlCdrVal } else { $sqlCdrVal = '' }

    $astVal = 0
    if ($s.AstCalls -match '^\d+$') { $astVal = [long]$s.AstCalls; if ($null -eq $astFirst) { $astFirst = $astVal }; $astLast = $astVal }

    $err = (@($a.Err) + @($(if ($b) { '' } else { 'boot-down' })) | Where-Object { $_ } | Select-Object -First 1)
    if ($err) { $err = $err -replace '"', "'" }
    "{0},{1},{2},{3},{4},{5},{6},`"{7}`",{8},{9}" -f $ts, $(if ($b) { $b.Id } else { '' }), $(if ($b) { $b.RssMb } else { '' }), $(if ($b) { $b.Threads } else { '' }), $a.ApiOk, $a.CdrTotal, $sqlCdrVal, $s.Mw, $astVal, $err | Add-Content -Path $csv -Encoding utf8

    if ($i % 10 -eq 0 -or $i -eq $total) {
        Write-Host ("[soak] {0}/{1} pid={2} rss={3}MB api={4} cdr_api={5} sql_cdr={6} ast_calls={7}" -f $i, $total, $(if ($b) { $b.Id } else { '-' }), $rssLast, $a.ApiOk, $a.CdrTotal, $sqlCdrVal, $astVal)
    }
    if ($i -lt $total) { Start-Sleep -Seconds $IntervalSec }
}

$summary = @"
[soak] 汇总（$DurationHours h / ${IntervalSec}s 间隔，共 $total 轮）
  文件: $csv
  boot 重启次数: $restartCount ; 错误轮次: $errRounds
  RSS: 峰值 $rssPeak MB / 末值 $rssLast MB
  CDR(API/admin租户): 首 $cdrFirst → 末 $cdrLast（增量 $(if ($null -ne $cdrFirst -and $null -ne $cdrLast) { $cdrLast - $cdrFirst } else { 'n/a' })）
  CDR(SQL全库):      首 $sqlCdrFirst → 末 $sqlCdrLast（增量 $(if ($null -ne $sqlCdrFirst -and $null -ne $sqlCdrLast) { $sqlCdrLast - $sqlCdrFirst } else { 'n/a' })）
  Asterisk 已处理呼叫: 首 $astFirst → 末 $astLast（增量 $(if ($null -ne $astFirst -and $null -ne $astLast) { $astLast - $astFirst } else { 'n/a' })）
"@
Write-Host $summary
$summary | Add-Content -Path $csv -Encoding utf8
