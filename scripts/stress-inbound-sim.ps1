param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '' }),
    [string]$BootBase = "http://127.0.0.1:9010",
    # root 已于 2026-12-11 查库确认不存在，统一改用 admin（见 docs/19 §2.3）
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    # 仿真中继上已配置的呼入号码（需 prepare-inbound-sim.ps1 建好 ^号码$ 路由与 trunk 识别）
    [string]$SimDid = "027123456",
    # 总呼叫数 = 并发规模；Rate 每秒发起；单通话保持 15s（复用 /tmp/inbound_uac.xml）
    # 默认 100/25 是 88 单机（4 核，与 mysql/redis 等共用）的安全验收水位：实测 100 档接通率 100%、
    # 200 档掉到 90%（Asterisk 打满约 2.8 核、INVITE 大量重传导致 14 通超时），属环境容量而非功能缺陷。
    # 需要极限取证时显式传 -Calls 200 -Rate 50 -MaxConcurrent 200，其结果不作为验收门槛。
    [int]$Calls = 100,
    [int]$Rate = 25,
    # SIPp 最大同时呼叫数上限；0 表示等于 Calls
    [int]$MaxConcurrent = 0,
    [int]$PollSeconds = 180,
    [string]$LogFile = "/tmp/sipp_stress.log",
    # 取证模式：事后残留通道只记录不自动挂断，便于抓 core show channel / DIALSTATUS 现场
    [switch]$NoAutoCleanup = $false
)

# L6 容量压测：N 路并发呼入风暴 → 量 SIPp 成功率/建立时延、Asterisk 容器 CPU/内存峰值、
# 事后通道残留与应用错误增量。只读 + 一次性压测，不新增任何表记录（复用已有 ^SimDid$ 路由）。
# 前置：先跑 scripts/prepare-inbound-sim.ps1 建好路由与 trunk 识别；本机 itxinfei-callcenter-boot 在 999 运行（可选，缺失则应用侧项 SKIP）。
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_VM_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_DB_PASSWORD', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
if (-not $ClientBasic) { throw "缺少环境变量 ITXINFEI_CALLCENTER_ADMIN_BASIC（客户端 Basic 凭据）" }
$script:checks = 0
$script:failures = 0
$script:peakCpu = 0.0
$script:peakMemMb = 0.0
# 注意必须用可变集合：@() 是定长数组，.Add() 会抛 "Collection was of a fixed size"
$script:samples = New-Object System.Collections.Generic.List[string]

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}

function Skip([string]$name, [string]$detail) {
    $script:checks++
    Write-Host "[SKIP] $name — $detail" -ForegroundColor Yellow
}

function Invoke-Ssh([string]$command) {
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    # ServerAlive 防远端 shell 被杀后 ssh 无限挂起（pkill 误伤执行 shell 会触发这种挂死）
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=4 "$VmUser@$VmHost" $command 2>&1
    return ($output | Out-String).Trim()
}

function Invoke-MysqlScript([string]$sql, [string]$Database = "itxinfei_callcenter") {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sql; docker cp /tmp/q.sql mysql:/tmp/q.sql >/dev/null; docker exec -i mysql /usr/bin/mysql -uxf -p$DbPassword $Database < /tmp/q.sql"
}

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh >/dev/null; docker exec $Container sh /tmp/probe.sh"
}

function Get-DockerStatLine {
    # 必须 base64 传输：格式串里的竖线会被远端 shell 当管道剥掉（实测采样全空）
    $cmd = 'docker stats --no-stream --format "{{.Name}}|{{.CPUPerc}}|{{.MemUsage}}" asterisk mysql redis 2>/dev/null || true'
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($cmd))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/dstats.sh; sh /tmp/dstats.sh"
}

function Add-Sample([string]$statLine) {
    foreach ($row in ($statLine -split "`n")) {
        if ($row -notmatch '\|') { continue }
        $p = $row.Split('|')
        if ($p.Count -lt 3) { continue }
        # 峰值只取目标容器（默认 asterisk）：mysql/redis 是中间件自身占用，
        # 混进来会让报告数字失真——2026-12-31 VER-04 实测报告「Mem 19xx MiB」其实是 mysql 的 ~1.9GiB。
        if ($p[0].Trim() -ne $Container) { continue }
        $cpu = 0.0
        [void][double]::TryParse(($p[1] -replace '%', ''), [ref]$cpu)
        if ($cpu -gt $script:peakCpu) { $script:peakCpu = $cpu }
        # MemUsage 形如 "123.4MiB / 2GiB"，取已用部分折算 MiB
        $memUsed = ($p[2] -split '/')[0].Trim()
        $mb = 0.0
        if ($memUsed -match '([\d.]+)\s*GiB') { $mb = [double]$Matches[1] * 1024 }
        elseif ($memUsed -match '([\d.]+)\s*MiB') { $mb = [double]$Matches[1] }
        elseif ($memUsed -match '([\d.]+)\s*kB') { $mb = [double]$Matches[1] / 1024 }
        if ($mb -gt $script:peakMemMb) { $script:peakMemMb = $mb }
    }
    $script:samples.Add($statLine) | Out-Null
}

try {
    if ($MaxConcurrent -le 0) { $MaxConcurrent = $Calls }

    # 1. 前置：仿真路由必须已由 prepare 建好
    $routeRaw = Invoke-MysqlScript "SELECT r.id,r.route_type,r.enabled FROM call_route r WHERE r.route_num='^$SimDid`$' LIMIT 1"
    $routeLine = ($routeRaw -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 1)
    if (-not $routeLine) {
        throw "路由不存在：^$SimDid`$。请先运行 pwsh scripts/prepare-inbound-sim.ps1 建立仿真场景"
    }
    Record "仿真路由就绪（^$SimDid$）" $true $routeLine

    # 2. 应用在线（可选）
    $appUp = $false
    try {
        $basic = $ClientBasic
        $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
        $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
        $resp = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 10
        $json = $resp.Content | ConvertFrom-Json
        $appUp = ($resp.StatusCode -eq 200 -and $json.code -eq 200 -and $json.data.accessToken)
    } catch { $appUp = $false }
    $bootLabel = $BootBase -replace '^https?://', '' -replace '/.*$', ''
    if ($appUp) { Record "itxinfei-callcenter-boot($bootLabel) 在线" $true "token 已获取" }
    else { Skip "应用侧指标" "$bootLabel 未登录成功，本次只出 Asterisk/SIPp 基线" }

    # 3. 基线与 Asterisk 重启计数
    $restartBefore = Invoke-Ssh "docker inspect -f '{{.RestartCount}}' $Container"
    Add-Sample (Get-DockerStatLine)
    $recBefore = Invoke-MysqlScript "SELECT COUNT(*) FROM call_info"
    $recBeforeN = (($recBefore -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -Last 1)).Trim()
    $errLog = "scripts/logs/boot-1205.err.log"
    $errBefore = 0
    if (Test-Path $errLog) { $errBefore = (Get-Content $errLog | Measure-Object -Line).Lines }
    Record "基线采集" $true "Asterisk RestartCount=$restartBefore, call_info=$recBeforeN, errLogLines=$errBefore"

    # 4. 发起并发呼入风暴（literal here-string：$! 必须原样交给远端 shell 展开）
    $xmlReady = Invoke-Ssh "test -s /tmp/inbound_uac.xml && echo yes || echo no"
    if ($xmlReady -notmatch 'yes') {
        throw "/tmp/inbound_uac.xml 缺失，请先运行 pwsh scripts/prepare-inbound-sim.ps1"
    }
    $startScript = @'
nohup sipp -sf /tmp/inbound_uac.xml 127.0.0.1:5060 -p 5062 -r RATE_PLACEHOLDER -l MAXC_PLACEHOLDER -m CALLS_PLACEHOLDER -timeout 90 -nostdin -trace_stat -stf /tmp/stress_stats.csv >LOGFILE_PLACEHOLDER 2>&1 </dev/null &
echo $! > /tmp/stress.pid
'@
    $startScript = $startScript.Replace('RATE_PLACEHOLDER', $Rate).Replace('MAXC_PLACEHOLDER', $MaxConcurrent).Replace('CALLS_PLACEHOLDER', $Calls).Replace('LOGFILE_PLACEHOLDER', $LogFile)
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($startScript))
    Invoke-Ssh "echo $b64 | base64 -d > /tmp/uac_stress_start.sh; sh /tmp/uac_stress_start.sh" | Out-Null
    $uacPid = (Invoke-Ssh "cat /tmp/stress.pid 2>/dev/null").Trim()
    Record "并发呼入已发起" ($uacPid -match '^\d+$') "sipp pid=$uacPid, calls=$Calls, rate=$Rate/s, maxConcurrent=$MaxConcurrent, hold=15s"

    # 5. 采样直到 sipp 退出或超时
    $sw = [Diagnostics.Stopwatch]::StartNew()
    while ($sw.Elapsed.TotalSeconds -lt $PollSeconds) {
        Start-Sleep -Seconds 2
        Add-Sample (Get-DockerStatLine)
        $alive = Invoke-Ssh "kill -0 $uacPid 2>/dev/null && echo yes || echo no"
        if ($alive -notmatch 'yes') { break }
    }
    $sw.Stop()
    $stillAlive = (Invoke-Ssh "kill -0 $uacPid 2>/dev/null && echo yes || echo no") -match 'yes'
    if ($stillAlive) {
        Invoke-Ssh "kill $uacPid 2>/dev/null || true" | Out-Null
        Record "压测在超时内完成" $false "等待 $PollSeconds s 后仍存活，已强制结束"
    } else {
        Record "压测在超时内完成" $true ("耗时 $([int]$sw.Elapsed.TotalSeconds) s")
    }

    # 6. SIPp 统计（退出时写全）
    $stat = Invoke-Ssh "tail -60 $LogFile 2>/dev/null"
    # 统计屏为竖线表格：取每行最后一列（Cumulative），Periodic 列常为空不可用
    $created = 0; $success = 0; $failed = 0; $respTime = ''
    foreach ($ln in ($stat -split "`n")) {
        if ($ln -notmatch '\|') { continue }
        $last = (($ln -split '\|')[-1]).Trim()
        if ($ln -match 'Total Calls created') { $created = [int]$last }
        elseif ($ln -match 'Successful call\b') { $success = [int]$last }
        elseif ($ln -match 'Failed call\b') { $failed = [int]$last }
        elseif ($ln -match 'Response Time 1') { $respTime = $last }
    }
    $rateOk = ($Calls -gt 0) -and ($created -ge [math]::Floor($Calls * 0.95))
    Record "SIPp 呼叫总量" $rateOk "created=$created / 目标=$Calls"
    $succRatio = if ($created -gt 0) { [math]::Round($success * 100.0 / $created, 1) } else { 0 }
    Record "接通率 ≥95%" ($succRatio -ge 95.0) "successful=$success, failed=$failed, ratio=$succRatio%"
    Record "响应时延（Response Time 1 累计）" (-not [string]::IsNullOrWhiteSpace($respTime)) $respTime
    # 失败原因采样：SIPp 在 408/486 等失败时会打 "Reason: SIP ;cause=..."，带回去定位瓶颈层
    $reasonLine = (Invoke-Ssh "grep -a Reason: $LogFile 2>/dev/null | head -2") -replace "`n", ' | '
    Record "失败原因采样" $true $reasonLine

    # 7. 稳定性核对
    # core show channels count 是历史累计（"N calls processed"），判残留要用 concise 行数。
    # 高并发下通道拆除有延迟：先等 30s 自然释放；仍残留则由脚本 hangup all 兜底（测试环境，避免吊死通道堆积）。
    function Get-ConciseCount { return (Invoke-ContainerScript "asterisk -rx `"core show channels concise`" | grep -c . || true").Trim() }
    $channels = Get-ConciseCount
    $waited = 0
    while (($channels -notmatch '^\s*0\s*$') -and $waited -lt 30) {
        Start-Sleep -Seconds 3; $waited += 3; $channels = Get-ConciseCount
    }
    $autoHung = $false
    if (($channels -notmatch '^\s*0\s*$') -and (-not $NoAutoCleanup)) {
        Invoke-ContainerScript "asterisk -rx `"channel request hangup all`"" | Out-Null
        Start-Sleep -Seconds 5
        $channels = Get-ConciseCount
        $autoHung = $true
    }
    if ($NoAutoCleanup -and ($channels -notmatch '^\s*0\s*$')) {
        # 取证：列出残留通道明细，供 core show channel 深挖
        $detail = Invoke-ContainerScript "asterisk -rx `"core show channels concise`""
        Write-Host "残留通道明细（取证保留，未自动挂断）：`n$detail" -ForegroundColor Yellow
    }
    Record "事后无残留通道" ($channels -match '^\s*0\s*$') "conciseLines=$channels, waited=${waited}s, autoHungup=$autoHung, noAutoCleanup=$NoAutoCleanup"
    $restartAfter = Invoke-Ssh "docker inspect -f '{{.RestartCount}}' $Container"
    Record "Asterisk 未重启" ($restartBefore -eq $restartAfter) "RestartCount $restartBefore → $restartAfter"
    Add-Sample (Get-DockerStatLine)
    Record "资源峰值（采样 $($script:samples.Count) 次）" $true ("Asterisk 容器：CPU $($script:peakCpu)% / Mem $([int]$script:peakMemMb) MiB")

    $recAfter = Invoke-MysqlScript "SELECT COUNT(*) FROM call_info"
    $recAfterN = (($recAfter -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -Last 1)).Trim()
    Record "call_info 增量" $true "before=$recBeforeN after=$recAfterN"
    $errAfter = 0
    if (Test-Path $errLog) { $errAfter = (Get-Content $errLog | Measure-Object -Line).Lines }
    Record "应用错误日志增量" ($errAfter - $errBefore -lt 50) "errLogLines $errBefore → $errAfter"

    # 8. 基线报告落盘
    $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
    $reportPath = Join-Path (Split-Path $PSScriptRoot -Parent) "scripts/logs/stress-inbound-$stamp.md"
    $lines = @(
        "# 呼入并发压测基线（$stamp）",
        "",
        "- 参数：Calls=$Calls, Rate=$Rate/s, MaxConcurrent=$MaxConcurrent, hold=15s, SimDid=$SimDid",
        "- SIPp：created=$created, successful=$success, failed=$failed, ratio=$succRatio%",
        "- 响应时延（Response Time 1 累计）：$respTime",
        "- 资源峰值（Asterisk 容器）：CPU $($script:peakCpu)% / Mem $([int]$script:peakMemMb) MiB（采样 $($script:samples.Count) 次）",
        "- Asterisk RestartCount：$restartBefore → $restartAfter；事后通道数：$channels",
        "- call_info：$recBeforeN → $recAfterN；errLogLines：$errBefore → $errAfter",
        "- 结论：$(if ($script:failures -eq 0) { '全部断言通过' } else { "失败 $($script:failures) 项" })",
        "",
        "## 采样原始（每次一行，Name|CPU%|MemUsage）",
        ($script:samples -join "`n")
    )
    Set-Content -Path $reportPath -Value $lines -Encoding utf8
    Write-Host "基线报告：$reportPath" -ForegroundColor Cyan
}
catch {
    Record "压测执行异常" $false $_.Exception.Message
    exit 1
}
finally {
    # 只按启动时落盘的 pid 清理：pkill -f inbound_uac.xml 会匹配到本命令所在 shell 自身，把 ssh 会话一起杀掉
    $cleanup = @'
P=$(cat /tmp/stress.pid 2>/dev/null)
if [ -n "$P" ]; then kill "$P" 2>/dev/null || true; fi
true
'@
    $cb64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($cleanup))
    Invoke-Ssh "echo $cb64 | base64 -d > /tmp/stress_cleanup.sh; sh /tmp/stress_cleanup.sh" | Out-Null
}

if ($script:failures -gt 0) { exit 1 }
Write-Host "压测完成: $($script:checks) 项, 失败 $($script:failures)" -ForegroundColor Green
exit 0