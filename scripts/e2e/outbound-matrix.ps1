# 外呼结局矩阵一键回归（没有真实外呼线路也能跑）
#
# 思路：用一条「IP 对接」的仿真线路指向可编程被叫 uas_matrix.py（假运营商），
# 号码后两位决定被叫结局（接听/486忙/只振铃/404空号/503拒接/183彩铃/短通话/无RTP），
# 再按 CallHangStateEnum 逐条比对后台回写的结果码。
#
# 覆盖链路：外呼任务 -> 调度器 -> AMI Originate -> 中继 -> 被叫结局 -> 结果码 -> CDR/录音
#
# 前置：
#   - 后端 boot 已起（默认 http://127.0.0.1:9010），AGI 4573 可用；
#   - 可编程被叫在跑：python scripts/e2e/uas_matrix.py --port 5091
#     建议跑在 Asterisk 同一台机器（本项目是 192.168.20.88），用回环地址对接，
#     Windows 上跑要另放行入站 UDP，且要在同一网段；
#   - 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#     （与 scripts/smoke-test.ps1 同一套口径，脚本里不写死口令）
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/outbound-matrix.ps1
#   pwsh -NoProfile -File scripts/e2e/outbound-matrix.ps1 -Cleanup     # 跑完结束任务、停用仿真线路
#   pwsh -NoProfile -File scripts/e2e/outbound-matrix.ps1 -RobotNum 1  # 改回单并发，观察队头阻塞
#
# 结果码口径（CallHangStateEnum）：1000 正常挂断 / 1001 空号 / 1002 拒接关机未接听
#   1017 忙 / 1018 未应答 / 1021 拒接 / 9999 异常
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$AmiHost = "192.168.20.88",
    [int]$AmiPort = 5038,
    [string]$AmiUser = "admin",
    [string]$AmiSecret = "123456",
    [string]$UasHost = "",
    [int]$UasPort = 5091,
    [string]$TrunkName = "UAS 矩阵仿真线路",
    [string]$TaskName = "UAS 结局矩阵回归",
    [long]$RouteId = 0,
    [int]$RobotNum = 0,
    [int]$WaitSeconds = 180,
    [switch]$StartUas,
    [switch]$KeepRunning,
    [switch]$Cleanup
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-outbound-matrix"
$null = New-Item -ItemType Directory -Path $artifactDir -Force

function Step([string]$text) { Write-Host "`n== $text" -ForegroundColor Cyan }
function Ok([string]$name, [string]$detail) { $script:pass++; Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
function Bad([string]$name, [string]$detail) { $script:fail++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }

# ---------------------------------------------------------------- 号码结局矩阵
# 顺序有意安排：先跑能接通的，再跑拒绝/不接的。单并发时被叫拒绝的号码如果卡死，
# 后面的号码会被队头阻塞，看不出真相，所以默认并发=号码数。
$matrix = @(
    @{ Phone = "13900000001"; Expect = @(1000);             Desc = "接听 15s" },
    @{ Phone = "13900000006"; Expect = @(1000);             Desc = "183 彩铃 3s 后接听" },
    @{ Phone = "13900000007"; Expect = @(1000);             Desc = "接听 2s 即挂" },
    @{ Phone = "13900000008"; Expect = @(1000);             Desc = "接听但不发 RTP" },
    @{ Phone = "13900000002"; Expect = @(1017);             Desc = "486 忙" },
    @{ Phone = "13900000003"; Expect = @(1018, 1002);       Desc = "只振铃不接（超时）" },
    @{ Phone = "13900000004"; Expect = @(1001);             Desc = "404 空号" },
    @{ Phone = "13900000005"; Expect = @(9999, 1021, 1002); Desc = "503 拒接（映射观察项）" }
)

# ---------------------------------------------------------------- HTTP
function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $r = Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck
    $json = $r.Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录失败: code=$($json.code) msg=$($json.message)" }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null, [switch]$Raw) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 6) }
    $r = Invoke-WebRequest @params
    $json = $r.Content | ConvertFrom-Json
    if ($Raw) { return $json }
    if ($json.code -ne 200) { throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

# 分页返回是 {list,total}，不是 records
function PageList($data) {
    if ($null -eq $data) { return @() }
    if ($data.list) { return $data.list }
    if ($data.records) { return $data.records }
    return @()
}

# 暂停任务：8 个号码都打出结果时任务会自己结束，此时暂停接口返回“任务已结束”，不算失败
function Pause-Task([long]$taskId) {
    try {
        $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$taskId/pause"
        return $true
    } catch {
        if ("$($_.Exception.Message)" -like "*已结束*") { return $false }
        throw
    }
}

# ---------------------------------------------------------------- 探测
function Test-Ami {
    try {
        $tcp = New-Object System.Net.Sockets.TcpClient
        $tcp.Connect($AmiHost, $AmiPort)
        $stream = $tcp.GetStream()
        $writer = New-Object System.IO.StreamWriter($stream)
        $writer.AutoFlush = $true
        $writer.WriteLine("Action: Login")
        $writer.WriteLine("Username: $AmiUser")
        $writer.WriteLine("Secret: $AmiSecret")
        $writer.WriteLine("Events: off")
        $writer.WriteLine("")
        Start-Sleep -Milliseconds 400
        $buffer = New-Object byte[] 4096
        $text = ""
        if ($stream.DataAvailable) {
            $n = $stream.Read($buffer, 0, $buffer.Length)
            $text = [Text.Encoding]::ASCII.GetString($buffer, 0, $n)
        }
        $tcp.Close()
        return $text -match "Response: Success"
    } catch { return $false }
}

function Test-Uas([string]$host_, [int]$port_) {
    try {
        $udp = New-Object System.Net.Sockets.UdpClient
        $udp.Client.ReceiveTimeout = 1500
        $branch = "z9hG4bK" + (Get-Random -Maximum 999999)
        $msg = "OPTIONS sip:probe@$host_ SIP/2.0`r`n" +
               "Via: SIP/2.0/UDP ${host_}:50999;branch=$branch`r`n" +
               "From: <sip:probe@$host_>;tag=probe`r`n" +
               "To: <sip:probe@$host_>`r`n" +
               "Call-ID: probe-$branch`r`n" +
               "CSeq: 1 OPTIONS`r`n" +
               "Max-Forwards: 70`r`n" +
               "Content-Length: 0`r`n`r`n"
        $bytes = [Text.Encoding]::ASCII.GetBytes($msg)
        $null = $udp.Send($bytes, $bytes.Length, $host_, $port_)
        $remote = New-Object System.Net.IPEndPoint([System.Net.IPAddress]::Any, 0)
        $reply = $udp.Receive([ref]$remote)
        $udp.Close()
        return ([Text.Encoding]::ASCII.GetString($reply)) -match "SIP/2.0 200"
    } catch { return $false }
}

# ---------------------------------------------------------------- 0. 凭据
Step "0. 参数与凭据"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
Write-Host "后台=$BaseUrl  仿真线路=$TrunkName  任务=$TaskName"

Step "1. 预检：后台 + Asterisk AMI"
$script:token = Login
Ok "后台登录" "token 已获取"
if (Test-Ami) { Ok "Asterisk AMI" "${AmiHost}:${AmiPort} 可登录" } else { Bad "Asterisk AMI" "${AmiHost}:${AmiPort} 登录失败（Asterisk 没起或口令不对）" }

# ---------------------------------------------------------------- 2. 仿真线路
Step "2. 仿真线路（假运营商）"
$trunks = Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100"
$trunk = (PageList $trunks) | Where-Object { $_.name -eq $TrunkName } | Select-Object -First 1

if (-not $trunk) {
    # IP 对接的中继按对端 IP 唯一，回环 127.0.0.1/2/3 和 192.168.20.88 通常已被别的测试线路占着，
    # 从 127.0.0.4 往上找一个空闲的，Asterisk 与本机同机时可直接对接。
    $candidates = if ($UasHost) { @($UasHost) } else { @(4..20 | ForEach-Object { "127.0.0.$_" }) }
    foreach ($candidate in $candidates) {
        $body = @{
            name              = $TrunkName
            trunkType         = 2
            connectType       = 1
            host              = $candidate
            port              = $UasPort
            transport         = "udp"
            lineNumber        = "027123456"
            waitAnswerSeconds = 8
            enabled           = $true
            description       = "可编程被叫 UAS 仿真线路，无真实外呼能力"
        }
        $res = Api "POST" "/itxinfei-callcenter-aster/trunk" $body -Raw
        if ($res.code -eq 200) {
            $UasHost = $candidate
            Write-Host "建线成功，对端地址 $candidate`:$UasPort"
            break
        }
        Write-Host "对端 $candidate 不可用：$($res.message)"
    }
    if (-not $UasHost) { throw "找不到可用的对端地址，请用 -UasHost 指定" }
    $trunks = Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100"
    $trunk = (PageList $trunks) | Where-Object { $_.name -eq $TrunkName } | Select-Object -First 1
} else {
    if (-not $UasHost) { $UasHost = $trunk.host; $UasPort = [int]$trunk.port }
}
if (-not $trunk) { throw "线路列表里查不到 $TrunkName，检查后台日志" }
$endpoint = "trunk_$($trunk.id)"
Ok "仿真线路就绪" "id=$($trunk.id) endpoint=$endpoint 对端=${UasHost}:${UasPort}"
$null = Api "POST" "/itxinfei-callcenter-aster/trunk/$($trunk.id)/sync"
Ok "线路配置下发" "$endpoint 已写入 Asterisk realtime"

# ---------------------------------------------------------------- 3. 被叫探活
Step "3. 可编程被叫探活"
$uasPid = $null
if (-not (Test-Uas $UasHost $UasPort) -and $StartUas) {
    $uasScript = Join-Path (Split-Path -Parent $PSCommandPath) "uas_matrix.py"
    Write-Host "本机拉起: python $uasScript --port $UasPort --rtp-base $($UasPort + 1001)"
    $uasPid = (Start-Process -FilePath "python" -ArgumentList @($uasScript, "--port", "$UasPort", "--rtp-base", "$($UasPort + 1001)") -PassThru -WindowStyle Minimized).Id
    Start-Sleep -Seconds 2
}
if ($UasHost -like "127.*") {
    # 回环对端只存在于 Asterisk 那台机器上，本机探测必然不通，交给实际呼叫验证
    Write-Host "[INFO] 可编程被叫 — 对端是回环地址 ${UasHost}:${UasPort}，本机无法探测，由 Asterisk 侧实际呼叫验证" -ForegroundColor Gray
} elseif (Test-Uas $UasHost $UasPort) {
    Ok "可编程被叫" "${UasHost}:${UasPort} 应答 OPTIONS 200"
} else {
    Bad "可编程被叫" "${UasHost}:${UasPort} 无应答。命令：python scripts/e2e/uas_matrix.py --port $UasPort（建议跑在 $AmiHost 上，避免入站防火墙）"
}

# ---------------------------------------------------------------- 4. 外呼任务
Step "4. 外呼任务"
$wantedRobotNum = if ($RobotNum -gt 0) { $RobotNum } else { $matrix.Count }
$tasks = Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100"
$task = (PageList $tasks) | Where-Object { $_.name -eq $TaskName } | Select-Object -First 1

if ($task -and $task.status -eq 1) {
    $null = Pause-Task $task.id
    Write-Host "任务在跑，已暂停"
}

# 同名任务如果已经跑完（每个号码都有结果），复用会被后台拒（“任务已结束，请先导入新号码再启动”），
# 这时自动换一条带时间后缀的新任务，这样同一条命令可以反复跑
if ($task) {
    $existing = PageList (Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=500")
    $pending = @($existing | Where-Object { $_.status -eq 0 }).Count
    if ($pending -eq 0) {
        $TaskName = "$TaskName-" + (Get-Date -Format "HHmmss")
        Write-Host "同名任务已跑完，改用新任务 $TaskName"
        $task = $null
    }
}

if (-not $task) {
    if ($RouteId -eq 0) {
        $routes = Api "GET" "/itxinfei-callcenter-aster/outbound/route/list"
        if (-not $routes -or @($routes).Count -eq 0) { throw "没有启用的呼出流程（process=2），先在后台 IVR 里建一条呼出流程，或用 -RouteId 指定" }
        $RouteId = @($routes)[0].id
        Write-Host "未指定 -RouteId，选用第一条呼出模板 id=$RouteId"
    }
    $body = @{
        name         = $TaskName
        priorities   = 1
        restSeconds  = 0
        startWay     = 1
        times        = @("00:00-23:59")
        weeks        = @(1, 2, 3, 4, 5, 6, 7)
        isWeekend    = $false
        robotNum     = $wantedRobotNum
        agentRouteId = $RouteId
        lineId       = $endpoint
        isReCall     = $false
        isDuplicates = $true
    }
    $null = Api "POST" "/itxinfei-callcenter-aster/outbound" $body
    $tasks = Api "GET" "/itxinfei-callcenter-aster/outbound/page?pageNum=1&pageSize=100"
    $task = (PageList $tasks) | Where-Object { $_.name -eq $TaskName } | Select-Object -First 1
    if (-not $task) { throw "任务已提交但查不到 $TaskName，检查后台日志" }
    Ok "建外呼任务" "id=$($task.id) 线路=$endpoint 模板=$RouteId 并发=$wantedRobotNum"
} else {
    Ok "复用任务" "id=$($task.id) status=$($task.status) 线路=$($task.lineId)"
}

# 并发数与线路对齐到本次要跑的口径（暂停状态下才允许改）
if ($task.robotNum -ne $wantedRobotNum -or $task.lineId -ne $endpoint) {
    $body = @{
        id           = $task.id
        name         = $task.name
        priorities   = $task.priorities
        restSeconds  = $task.restSeconds
        startWay     = 1
        times        = @("00:00-23:59")
        weeks        = @(1, 2, 3, 4, 5, 6, 7)
        isWeekend    = $false
        robotNum     = $wantedRobotNum
        agentRouteId = $task.agentRouteId
        lineId       = $endpoint
        isReCall     = $false
        isDuplicates = $true
    }
    $null = Api "PUT" "/itxinfei-callcenter-aster/outbound" $body
    Write-Host "任务参数已对齐：并发=$wantedRobotNum 线路=$endpoint"
}

# ---------------------------------------------------------------- 5. 导入号码
Step "5. 导入号码矩阵"
$phones = ($matrix | ForEach-Object { $_.Phone }) -join "`n"
$import = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones" @{ phones = $phones }
Write-Host "导入结果：新增=$($import.imported) 重复=$($import.duplicated) 禁呼剔除=$($import.blocked)"

# ---------------------------------------------------------------- 6. 启动并等待
Step "6. 启动任务并等待结果"
$null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/start"
Ok "任务已启动" "id=$($task.id) 并发=$wantedRobotNum 号码=$($matrix.Count)"

$deadline = (Get-Date).AddSeconds($WaitSeconds)
$rows = @()
$stall = 0
$lastDone = -1
while ((Get-Date) -lt $deadline) {
    $page = Api "GET" "/itxinfei-callcenter-aster/outbound/$($task.id)/phones?pageNum=1&pageSize=100"
    $rows = (PageList $page) | Where-Object { $_.phone -in ($matrix | ForEach-Object { $_.Phone }) }
    $done = @($rows | Where-Object { $null -ne $_.callResult })
    if ($done.Count -ge $matrix.Count) { break }
    if ($done.Count -eq $lastDone) { $stall++ } else { $stall = 0; $lastDone = $done.Count }
    # 连续 3 轮（约 15s）没有新增结果：被叫拒绝/无应答时只还原状态不写结果码，会一直重拨同一个号
    if ($stall -ge 3) {
        Write-Host "连续 3 轮无新增结果，判定为「重复拨打不收敛」，提前收手" -ForegroundColor Yellow
        break
    }
    Start-Sleep -Seconds 5
}

# ---------------------------------------------------------------- 7. 判定
Step "7. 判定"
$null = Pause-Task $task.id
# 录音/CDR 证据按 linkedId 从通话记录里取，号码记录上不一定带 fileId
$cdrs = @{}
$cdrPage = Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=100"
foreach ($cdr in (PageList $cdrPage)) { if ($cdr.linkedId) { $cdrs[$cdr.linkedId] = $cdr } }
$result = @()
foreach ($case in $matrix) {
    $row = $rows | Where-Object { $_.phone -eq $case.Phone } | Select-Object -First 1
    $actual = if ($row -and $null -ne $row.callResult) { [int]$row.callResult } else { $null }
    $verdict = if ($null -eq $actual) { "未回写" } elseif ($case.Expect -contains $actual) { "PASS" } else { "FAIL" }
    if ($verdict -eq "PASS") { $script:pass++ } else { $script:fail++ }
    $cdr = if ($row -and $row.linkedId) { $cdrs[$row.linkedId] } else { $null }
    $seconds = "-"
    if ($cdr -and $cdr.answerTime) {
        try {
            $seconds = [int](([datetime]$cdr.hangupTime) - ([datetime]$cdr.answerTime)).TotalSeconds
        } catch { $seconds = "-" }
    }
    $result += [pscustomobject]@{
        Phone    = $case.Phone
        Case     = $case.Desc
        Expect   = ($case.Expect -join "/")
        Actual   = if ($null -eq $actual) { "-" } else { "$actual" }
        Verdict  = $verdict
        LinkedId = if ($row) { $row.linkedId } else { "" }
        Seconds  = $seconds
        Record   = if ($cdr -and $cdr.fileId) { "有" } else { "无" }
    }
}
$result | Format-Table -AutoSize | Out-String | Write-Host

$evidence = Join-Path $artifactDir ("outbound-matrix-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
@{
    generatedAt = (Get-Date).ToString("s")
    baseUrl     = $BaseUrl
    trunk       = @{ id = $trunk.id; endpoint = $endpoint; uas = "${UasHost}:${UasPort}" }
    taskId      = $task.id
    robotNum    = $wantedRobotNum
    rows        = $result
} | ConvertTo-Json -Depth 5 | Set-Content -Path $evidence -Encoding utf8
Write-Host "证据已写入: $evidence"

# ---------------------------------------------------------------- 8. 收尾
Step "8. 收尾"
if ($KeepRunning) {
    try {
        $null = Api "POST" "/itxinfei-callcenter-aster/outbound/$($task.id)/start"
        Write-Host "任务已恢复运行（-KeepRunning）"
    } catch {
        # 8 个号码都打出了结果时任务已自己结束，恢复运行会报 300（“没有待拨打号码”/“任务已结束，请先导入新号码”），不算失败
        if ("$($_.Exception.Message)" -like "*没有待拨打号码*" -or "$($_.Exception.Message)" -like "*任务已结束*") {
            Write-Host "任务已自然结束（没有待拨号码），无需恢复运行"
        } else {
            throw
        }
    }
}
if ($Cleanup) {
    $null = Pause-Task $task.id
    $null = Api "POST" "/itxinfei-callcenter-aster/trunk/$($trunk.id)/enabled?enabled=false"
    Write-Host "任务已暂停、仿真线路已停用（数据保留，可随时再启用）"
} else {
    Write-Host "任务保持暂停（判定后自动暂停，避免未回写的号码被无限重拨）；线路保留可用"
}
if ($uasPid) { Stop-Process -Id $uasPid -Force -ErrorAction SilentlyContinue; Write-Host "已停掉本脚本代起的 UAS pid=$uasPid" }

Write-Host ""
Write-Host "汇总：PASS=$($script:pass) FAIL=$($script:fail)" -ForegroundColor $(if ($script:fail -eq 0) { "Green" } else { "Yellow" })
if ($script:fail -gt 0) { exit 1 }
