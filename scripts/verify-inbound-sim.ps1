param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '' }),
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '' }),
    [string]$BootBase = "http://127.0.0.1:9010",
    [long]$SeatId = 115000465890000105,
    [string]$SimDid = "027123456",
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000"
)

# 呼入方向仿真回归：sipp UAC 经 sim-carrier 发 INVITE → inbound-dialer → AGI/call_route
# → 坐席签入 → 断言：AGI 路由命中日志、SIP 200、CDR 落库 ANSWERED、坐席签出清理。
# 命令一律走 base64 脚本传输，绕开 Windows ssh 的嵌套引号剥除。
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_VM_PASSWORD', 'ITXINFEI_CALLCENTER_DB_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}

function Invoke-Ssh([string]$command) {
    # 一律把命令体 base64 落盘再执行：PowerShell 传参给原生 ssh.exe 时会剥掉/拆散
    # grep -aE 'A|B|C' 这类带管道与引号的命令，远端会把它当成多个词执行
    # （实测 `bash: line 1: inbound-dialer: command not found`，AGI/统计项假 FAIL）。
    # base64 通道只传一个无元字符的字符串，两种通道都稳定。
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($command))
    $remote = "echo $b64 | base64 -d > /tmp/itxinfei-ssh-cmd.sh && sh /tmp/itxinfei-ssh-cmd.sh"
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    if ($sshpass) {
        $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=2 "$VmUser@$VmHost" $remote 2>&1
    } else {
        $output = ssh -o BatchMode=yes -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=2 "$VmUser@$VmHost" $remote 2>&1
    }
    return ($output | Out-String).Trim()
}

function Invoke-MysqlScript([string]$sql) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sh; docker cp /tmp/q.sh mysql:/tmp/q.sh; docker exec mysql sh /tmp/q.sh"
}

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh; docker exec $Container sh /tmp/probe.sh"
}

function Login {
    $basic = $ClientBasic
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $basic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $response = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck -TimeoutSec 20
    $json = $response.Content | ConvertFrom-Json
    if ($response.StatusCode -ne 200 -or $json.code -ne 200 -or -not $json.data.accessToken) {
        throw "登录失败: status=$($response.StatusCode), body=$($response.Content)"
    }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BootBase$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true; TimeoutSec = 30 }
    if ($body) { $params.Body = ($body | ConvertTo-Json -Depth 5) }
    $response = Invoke-WebRequest @params
    return $response.Content | ConvertFrom-Json
}

try {
    # 1. 登录 + 坐席签入
    $script:token = Login
    Record "登录" $true "token 已获取"
    $checkIn = Api "Post" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-in"
    $alreadyIn = $checkIn.message -match "无需|空闲|已签入"
    Record "坐席签入（$SeatId）" (($checkIn.code -eq 200) -or $alreadyIn) ($checkIn.message)

    # 2. 呼入前 CDR 基线
    $before = Invoke-MysqlScript "/usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter_asterisk -N -B -e `"SELECT COUNT(*) FROM cdr WHERE dcontext='inbound-dialer'`" 2>/dev/null"
    Record "CDR 基线" ($before -match '^\d+$') "呼入 CDR 现有 $before 条"

    # 2b. 等待坐席话后处理回收（上一通电话后 30s 自动回空闲；首跑无此状态，等待无害）
    Write-Host "等待坐席话后处理回收（35 秒）..."
    Start-Sleep -Seconds 35

    # 3. 发起模拟呼入（sipp UAC 后台，保持 15s）
    # 场景文件由 prepare-inbound-sim.ps1 下发；/tmp 被清或环境重启后会缺失，
    # 现象是 sipp 立刻报 Unable to load or parse、pgrep 为空——先自检，省得对着空日志猜。
    $xmlReady = Invoke-Ssh "test -s /tmp/inbound_uac.xml && echo yes || echo no"
    if ($xmlReady -notmatch 'yes') {
        Record "UAC 场景就绪" $false "缺少 /tmp/inbound_uac.xml：请先运行 scripts\prepare-inbound-sim.ps1"
        throw "UAC 场景未就绪"
    }
    Record "UAC 场景就绪" $true "/tmp/inbound_uac.xml 存在"

    # PowerShell→sshpass.exe 传参会吞掉 &/</dev/null 等元字符，且 ssh 通道易被后台子进程句柄挂住；
    # 统一走 base64 落盘执行，与 Invoke-MysqlScript 同一套路。
    # -m 1：sipp 默认不设总呼叫数会一直打下去（实测被 ssh/pgrep 反复拉起，CDR 一次验收多出 6 条）；
    # -timeout 60：Asterisk 要跑 AGI+MIXMONITOR+Dial 坐席，从 INVITE 到 200 实测 ~17s，再加 15s 保持，
    # 默认 5s / 30s 都会在 BYE 等响应时触发全局超时被判失败。
    $uac = @'
#!/bin/sh
cd /tmp
# -nostdin：后台运行时 stdin 立即 EOF，sipp 会当交互结束而 pause 失效（实测 Failed call）；必须显式忽略。
nohup sipp -sf /tmp/inbound_uac.xml 127.0.0.1:5060 -p 5062 -l 1 -m 1 -timeout 60 -nostdin -trace_msg -message_file /tmp/sipp_uac_msgs.log >/tmp/sipp_uac.log 2>&1 </dev/null &
sleep 2
pgrep -x sipp | tail -1
'@
    # here-string 在 Windows 上带 CRLF，远端 sh 会把 \r 当命令，统一转 LF
    $uac = $uac -replace "`r`n", "`n"
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($uac))
    $start = Invoke-Ssh "echo $b64 | base64 -d > /tmp/uac_start.sh; sh /tmp/uac_start.sh"
    Record "模拟呼入已发起" ($start.Trim() -match '^\d+$') "sipp pid=$start"

    # 4. 通话中通道检查（应见 inbound-dialer 与 3001 坐席腿）
    Start-Sleep -Seconds 5
    $channels = Invoke-ContainerScript "asterisk -rx `"core show channels concise`" | grep -aE 'inbound-dialer|3001' | head -3"
    Record "呼入通道与坐席腿" ([bool]$channels) ($channels -replace "`n", ' | ')

    # 5. 等待 CDR 落库：真实桥接约 64s（UAS 保持），固定 sleep 不够，轮询至计数增长（最多 90s）
    $after = $before
    for ($i = 0; $i -lt 18; $i++) {
        Start-Sleep -Seconds 5
        $after = Invoke-MysqlScript "/usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter_asterisk -N -B -e `"SELECT COUNT(*) FROM cdr WHERE dcontext='inbound-dialer'`" 2>/dev/null"
        if ($after -match '^\d+$' -and [int]$after -gt [int]$before) { break }
    }

    # 6. CDR 断言：呼入话单落库且接通
    $answered = Invoke-MysqlScript "/usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter_asterisk -N -B -e `"SELECT src,dst,disposition,lastapp FROM cdr WHERE dcontext='inbound-dialer' ORDER BY start DESC LIMIT 1`" 2>/dev/null"
    Record "呼入 CDR 落库" ($after -gt $before) "$before → $after"
    Record "呼入话单接通" ($answered -match 'ANSWERED') $answered

    # 7. AGI 路由命中证据
    # 旧口径「呼入 PSTN」在当前版本日志中已不存在，改用实际链路特征词；
    # 注意必须走宿主机（Invoke-Ssh）——容器内没有 docker CLI，docker exec 里跑 docker logs 必空
    $agiHit = Invoke-Ssh "docker logs $Container 2>&1 | grep -aE 'MixMonitor|inbound-dialer|PJSIP/3001' | tail -2" | Select-Object -Last 1
    Record "AGI 路由命中日志" ([bool]$agiHit) ($agiHit -replace "`n", ' ')

    # 8. sipp 结果统计
    # 统计屏只在 sipp 退出时写全，早读只会拿到空文件。-m 1 时 sipp 跑完一通必然自行退出，
    # 这里轮询等进程消失（最多 60s）再取统计。
    for ($i = 0; $i -lt 12; $i++) {
        $alive = Invoke-Ssh "pgrep -x sipp >/dev/null && echo yes || echo no"
        if ($alive -notmatch 'yes') { break }
        Start-Sleep -Seconds 5
    }
    $sippStat = Invoke-Ssh "tail -25 /tmp/sipp_uac.log 2>/dev/null | grep -aE 'Successful call|Failed call|Total Calls created' | head -3"
    $sippSuccess = 0
    if ($sippStat -match '(?m)Successful call\s+\|\s+\d+\s+\|\s+(\d+)') { $sippSuccess = [int]$Matches[1] }
    Record "sipp 呼入统计" ($sippSuccess -gt 0) ("successful=$sippSuccess | " + ($sippStat -replace "`n", ' '))

    # 9. 清理：签出坐席 + 结束 sipp
    # 坐席回收要经过 AMI 事件 + channel-scan(4s) + 话后处理(acw 30s)，轮询至可签出（最多 30 次 × 5s）
    $checkOut = $null
    for ($i = 0; $i -lt 30; $i++) {
        $checkOut = Api "Post" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-out"
        if ($checkOut.code -eq 200) { break }
        Start-Sleep -Seconds 5
    }
    Record "坐席签出" ($checkOut.code -eq 200) ($checkOut.message)
    Invoke-Ssh "pkill -f inbound_uac.xml || true" | Out-Null
    Record "清理 sipp 进程" $true "已结束"
}
catch {
    Record "验收中断" $false $_.Exception.Message
    Invoke-Ssh "pkill -f inbound_uac.xml || true" | Out-Null
    exit 1
}

if ($script:failures -gt 0) { exit 1 }
Write-Host "呼入仿真验收通过: $($script:checks) 项" -ForegroundColor Green
exit 0
