<#
跨链路回归总入口 —— 没有真实外呼线路时，一条命令把所有仿真回归跑完。

每个套件都是独立的「*‑matrix.ps1」，用可编程被叫（uas_matrix.py）、sipp 冒充外线来电、
baresip 冒充 SIP 话机来造真实呼叫；这里只做三件事：按依赖顺序串起来、统一前置检查、汇总 PASS/FAIL。

前置（脚本会先自检，缺了就提前报错，不会跑到一半刷 401）：
  1. 后端 boot 在 9010、FastAGI 在 4573 监听；
  2. 88 上 Asterisk 容器在跑、可编程被叫 uas_matrix.py 在 5091 监听；
  3. 两个环境变量已设置（口令不写进仓库）：
       $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD = '后台登录密码'
       $env:ITXINFEI_CALLCENTER_ADMIN_BASIC    = 'Base64(admin:客户端密钥)'

用法：
  pwsh -NoProfile -File scripts/e2e/run-all.ps1                       # 全跑
  pwsh -NoProfile -File scripts/e2e/run-all.ps1 -Only outbound,guard  # 只跑指定套件
  pwsh -NoProfile -File scripts/e2e/run-all.ps1 -Skip ivr,transfer    # 跳过指定套件
  pwsh -NoProfile -File scripts/e2e/run-all.ps1 -FailFast             # 遇失败立即停
  pwsh -NoProfile -File scripts/e2e/run-all.ps1 -List                 # 只看有哪些套件

退出码：全部通过 0；有套件失败 1；前置检查不通过 2。

套件顺序是按依赖排的（外呼任务类在前、坐席类居中、呼入/队列/IVR 在后、九场景通话控制最重放最后），
改动顺序前先确认前后套件不会互相踩（比如 outbound 默认不停用仿真线路，后面 guard/recall 才能继续用）。
#>
param(
    [string[]]$Only = @(),
    [string[]]$Skip = @(),
    [switch]$FailFast,
    [switch]$List,
    [switch]$SkipPreflight,
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$SshHost = "itxinfei@192.168.20.88",
    [string]$OutDir = "",
    [int]$SuitTimeoutSeconds = 900
)

$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($OutDir)) { $OutDir = Join-Path (Split-Path -Parent (Split-Path -Parent $here)) 'logs\e2e' }

# 套件定义：Name 用于 -Only/-Skip，Args 是传给子脚本的固定参数，Hint 说明这一套验什么
$suites = @(
    @{ Name = 'outbound';    Script = 'outbound-matrix.ps1';    Title = '外呼结局矩阵';   Hint = '接听/忙/振铃/空号/拒接/彩铃/短通话/无RTP 八种被叫作答的结果码回写' }
    @{ Name = 'recall';      Script = 'recall-matrix.ps1';      Title = '失败重呼策略';   Hint = '按结果分级重呼的次数与间隔、次数上限、任务自动结束' }
    @{ Name = 'guard';       Script = 'guard-matrix.ps1';       Title = '外呼守卫链';     Hint = '禁呼名单、预算停呼、禁呼时段、建连限流四道拦截' }
    @{ Name = 'concurrency'; Script = 'concurrency-matrix.ps1'; Title = '多路并发';       Hint = '多机器人并发下的号码占用、通道数与结果一致性' }
    @{ Name = 'seatout';     Script = 'seat-outbound-matrix.ps1'; Title = '坐席呼出';     Hint = '坐席签入选线路后点击外呼，话单记坐席分机与被叫号' }
    @{ Name = 'inbound';     Script = 'inbound-matrix.ps1';     Title = '呼入直转坐席';   Hint = 'sipp 冒充外线来电，DID 判定、直转坐席、话单记主叫号与接听分机' }
    @{ Name = 'queue';       Script = 'queue-matrix.ps1';       Title = '呼入进技能组';   Hint = '进队列、坐席接听；无人接听记未接听而不是正常挂断' }
    @{ Name = 'ivr';         Script = 'ivr-matrix.ps1';         Title = 'IVR 按键导航';   Hint = '按键分支、收号超时重试、提示音本地录音回退' }
    @{ Name = 'transfer';    Script = 'transfer-matrix.ps1';    Title = '转人工队列';     Hint = 'Queue 转接记录、接听坐席分机、is_transfer 标记' }
    @{ Name = 'callcontrol'; Script = 'callcontrol-matrix.ps1'; Title = '坐席通话控制';   Hint = '点击外呼/保持恢复/盲转/咨询转/三方/监听等九个场景' }
)

if ($List) {
    "可用套件（按执行顺序）："
    foreach ($s in $suites) {
        "  {0,-12} {1,-10} {2}" -f $s.Name, $s.Title, $s.Hint
        "  {0,-12} {1,-10} 脚本：scripts/e2e/{2}" -f '', '', $s.Script
    }
    exit 0
}

function Write-Section($text) {
    Write-Host ""
    Write-Host ("─" * 78) -ForegroundColor DarkGray
    Write-Host $text -ForegroundColor Cyan
}

function Test-PortListening([int]$port) {
    $lines = netstat -ano | Select-String ":$port\s+\S+\s+LISTENING"
    return [bool]$lines
}

# ── 前置检查 ────────────────────────────────────────────────
if (-not $SkipPreflight) {
    Write-Section "前置检查"
    $problems = @()
    if (Test-PortListening 9010) { Write-Host "  后端 9010        OK" -ForegroundColor Green } else { Write-Host "  后端 9010        未监听" -ForegroundColor Red; $problems += "9010" }
    if (Test-PortListening 4573) { Write-Host "  FastAGI 4573     OK" -ForegroundColor Green } else { Write-Host "  FastAGI 4573     未监听" -ForegroundColor Red; $problems += "4573" }

    if ([string]::IsNullOrWhiteSpace($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD)) { Write-Host "  LOGIN_PASSWORD   未设置" -ForegroundColor Red; $problems += "密码" } else { Write-Host "  LOGIN_PASSWORD   OK" -ForegroundColor Green }
    if ([string]::IsNullOrWhiteSpace($env:ITXINFEI_CALLCENTER_ADMIN_BASIC)) { Write-Host "  ADMIN_BASIC      未设置（要纯 base64，不要带 Basic 前缀）" -ForegroundColor Red; $problems += "Basic" } else { Write-Host "  ADMIN_BASIC      OK" -ForegroundColor Green }

    # 仿真侧：Asterisk 容器 + 可编程被叫 + 有没有别人的 sipp 压测在抢通道
    try {
        $asterisk = (ssh -n $SshHost "docker ps --filter name=asterisk --format '{{.Names}}'" 2>&1 | Out-String).Trim()
        if ($asterisk -match 'asterisk') { Write-Host "  Asterisk 容器    OK" -ForegroundColor Green } else { Write-Host "  Asterisk 容器    未见" -ForegroundColor Red; $problems += "asterisk" }
        $uas = (ssh -n $SshHost "ss -lun | grep -c ':5091'" 2>&1 | Out-String).Trim()
        if ($uas -match '^[1-9]') { Write-Host "  可编程被叫 5091  OK" -ForegroundColor Green } else { Write-Host "  可编程被叫 5091  未监听（外呼类套件会全挂）" -ForegroundColor Red; $problems += "uas" }
        # 排除常驻的被叫端仿真（sipp -sn uas，本项目 88 上长期跑着），只找 UAC 压测/拨测
        $sipp = (ssh -n $SshHost "ps -eo cmd | grep '[s]ipp ' | grep -v -- '-sn uas' | wc -l" 2>&1 | Out-String).Trim()
        if ($sipp -match '^[0-9]+' -and [int]$sipp -gt 0) {
            Write-Host "  有 sipp 在跑（可能是别人的压测，会抢通道、淹没观测），确认后可用 -SkipPreflight 跳过检查" -ForegroundColor Yellow
        }
    } catch {
        Write-Host "  ssh 到 $SshHost 失败：$($_.Exception.Message)" -ForegroundColor Yellow
        Write-Host "  （只影响需要看 Asterisk 的断言，脚本会各自报错）" -ForegroundColor Yellow
    }

    if ($problems.Count -gt 0) {
        Write-Host ""
        Write-Host ("前置检查不通过：" + ($problems -join '、')) -ForegroundColor Red
        Write-Host "补齐后重跑；确实要跳过检查加 -SkipPreflight" -ForegroundColor Red
        exit 2
    }
}

# ── 选定要跑的套件 ──────────────────────────────────────────
$selected = @($suites)
if ($Only.Count -gt 0) { $selected = @($selected | Where-Object { $Only -contains $_.Name }) }
if ($Skip.Count -gt 0) { $selected = @($selected | Where-Object { $Skip -notcontains $_.Name }) }
if ($selected.Count -eq 0) { Write-Host "没有匹配到任何套件，用 -List 看可用名字" -ForegroundColor Red; exit 2 }

# 子脚本自己会拼 "Basic <凭据>"，这里把可能误写的 "Basic " 前缀去掉，只传纯 base64
$adminBasic = ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC -replace '^\s*Basic\s+', '').Trim()
# 回写环境变量：少数子脚本（如 guard-matrix 调 make-test-flow）是直接读 env 的
$env:ITXINFEI_CALLCENTER_ADMIN_BASIC = $adminBasic

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$results = @()

# 套件之间等上一批通话彻底落地：坐席/队列腿还没释放就开下一套，会抢不到坐席；
# 媒体流/RTP 端口刚释放的几秒内接着打，DTMF 还可能丢（实测 ivr「按 1 转人工」因此误报）
function Wait-IdleChannels {
    param([int]$TimeoutSeconds = 45, [int]$StableSeconds = 15)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $quietSince = $null
    while ((Get-Date) -lt $deadline) {
        $out = (ssh -n $SshHost 'docker exec asterisk asterisk -rx "core show channels count" 2>&1 | head -1' 2>&1 | Out-String)
        if ($out -match '(\d+)\s+active channel' -and [int]$Matches[1] -eq 0) {
            if ($null -eq $quietSince) { $quietSince = Get-Date }
            if (((Get-Date) - $quietSince).TotalSeconds -ge $StableSeconds) { return $true }
        } else {
            $quietSince = $null
        }
        Start-Sleep -Seconds 3
    }
    return $false
}

foreach ($suite in $selected) {
    $path = Join-Path $here $suite.Script
    if (-not (Test-Path -LiteralPath $path)) {
        Write-Host "跳过 $($suite.Name)：找不到 $path" -ForegroundColor Yellow
        continue
    }
    Write-Section ("[{0}/{1}] {2} —— {3}" -f ($results.Count + 1), $selected.Count, $suite.Title, $suite.Hint)

    # 上一套的通道先彻底落地（连续 15 秒无活跃通道）；45 秒还没静默就照常继续，不卡住整轮
    if ($results.Count -gt 0) {
        Start-Sleep -Seconds 5
        if (-not (Wait-IdleChannels 45 15)) { Write-Host "  上一批通道 45 秒内没静默，继续跑（可能影响本套件）" -ForegroundColor Yellow }
    }

    # callcontrol 的参数名与其他脚本不同（-Base/-AdminPassword/-AdminBasic），单独映射
    if ($suite.Name -eq 'callcontrol') {
        $argList = @('-NoProfile', '-File', $path,
            '-Base', $BaseUrl,
            '-SshHost', $SshHost,
            '-AdminPassword', $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD,
            '-AdminBasic', $adminBasic)
    } else {
        $argList = @('-NoProfile', '-File', $path,
            '-BaseUrl', $BaseUrl,
            '-Password', $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD,
            '-ClientBasic', $adminBasic)
    }

    $logFile = Join-Path $OutDir ("{0}-{1}.log" -f $stamp, $suite.Name)
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $output = @()
    $failed = $false
    try {
        $output = & pwsh @argList 2>&1 | ForEach-Object { "$_" }
    } catch {
        $failed = $true
        $output += "脚本异常：$($_.Exception.Message)"
    }
    $sw.Stop()

    $output | Set-Content -LiteralPath $logFile -Encoding utf8

    $pass = 0
    $fail = 0
    $passHits = [regex]::Matches(($output -join "`n"), 'PASS[=:]\s*(\d+)')
    $failHits = [regex]::Matches(($output -join "`n"), 'FAIL[=:]\s*(\d+)')
    if ($passHits.Count -gt 0) { $pass = [int]$passHits[$passHits.Count - 1].Groups[1].Value }
    if ($failHits.Count -gt 0) { $fail = [int]$failHits[$failHits.Count - 1].Groups[1].Value }

    $status = if ($fail -eq 0 -and $pass -gt 0 -and -not $failed) { 'PASS' } else { 'FAIL' }
    $results += [pscustomobject]@{
        Name    = $suite.Name
        Title   = $suite.Title
        Status  = $status
        Pass    = $pass
        Fail    = $fail
        Seconds = [math]::Round($sw.Elapsed.TotalSeconds, 1)
        Log     = $logFile
    }

    # 只回显脚本自己的汇总行与失败行，完整输出在日志里
    $tail = $output | Where-Object { $_ -match 'PASS[=:]|FAIL[=:]|失败|错误|异常' } | Select-Object -Last 12
    if ($tail) { $tail | ForEach-Object { Write-Host "  $_" } }
    Write-Host ("  → {0}（{1}s，日志 {2}）" -f $status, [math]::Round($sw.Elapsed.TotalSeconds, 1), $logFile) -ForegroundColor $(if ($status -eq 'PASS') { 'Green' } else { 'Red' })

    if ($status -eq 'FAIL' -and $FailFast) {
        Write-Host "遇失败且指定了 -FailFast，停止后续套件" -ForegroundColor Yellow
        break
    }
}

# ── 汇总 ───────────────────────────────────────────────────
Write-Section "汇总"
$results | Format-Table -AutoSize Name, Title, Status, Pass, Fail, Seconds | Out-String | Write-Host

$totalPass = ($results | Measure-Object -Property Pass -Sum).Sum
$totalFail = ($results | Measure-Object -Property Fail -Sum).Sum
$badSuites = @($results | Where-Object { $_.Status -ne 'PASS' })
Write-Host ("套件 {0} 个，通过 {1} 个；断言 PASS={2} FAIL={3}" -f $results.Count, ($results.Count - $badSuites.Count), $totalPass, $totalFail) -ForegroundColor $(if ($badSuites.Count -eq 0) { 'Green' } else { 'Yellow' })
if ($badSuites.Count -gt 0) {
    Write-Host ("未通过的套件：" + (($badSuites | ForEach-Object { $_.Name }) -join '、')) -ForegroundColor Red
    Write-Host "看对应日志：$OutDir" -ForegroundColor Red
    exit 1
}
Write-Host "全部通过。日志目录：$OutDir" -ForegroundColor Green
exit 0
