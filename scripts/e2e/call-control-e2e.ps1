# 呼叫控制端到端自测（无人工）：UAS(3002) 作坐席腿+被叫腿+第三方，boot /itxinfei-callcenter-aster/call-control/**。
# 覆盖 docs/58 的 C2 互拨 / C3 保持恢复 / C4 盲转+咨询转 / C5 三方会议 / C6 监听(listen/whisper/barge)+回收 / C1 注册在线佐证 / C7 事件链取证。
#
# 运行（仓库根目录）：
#   pwsh -NoProfile -File scripts/e2e/call-control-e2e.ps1 [-BaseUrl http://127.0.0.1:9010]
#
# 前置与自愈：
#   - boot 已在 BaseUrl 运行；登录账号需已绑定坐席（call_seat.user_id），否则 originate 会因监听类校验失败。
#   - 本机 python UAS(t000001_3002) 掉线时，脚本经 sshpass 查 88 Asterisk 的 pjsip contacts；
#     非 Avail 会自动 Start-Process 拉起同目录 uas.py 并轮询至 Avail（-UasReadyTimeoutSec 秒内）。
#   - C6 监听另需主管分机 UAS(t000001_3001) 在线，且主管坐席与目标坐席在 call_seat_skill 同技能组；
#     ChanSpy 通道断言经 SSH 查 Asterisk `core show channels concise`（模式后缀 bq/bwq/bBq）。
#   - 需要 sshpass.exe 在 PATH；只有内网测试环境会用 SSH，公网环境请用 -SkipUasCheck 并自行保证话机在线。
# 凭据不再写死在仓库：话机口令/SSH 口令/客户端密钥均需经环境变量传入
#   $env:ITXINFEI_CALLCENTER_UAS_PASSWORD / ITXINFEI_CALLCENTER_SUPERVISOR_UAS_PASSWORD
#   / ITXINFEI_CALLCENTER_VM_PASSWORD / ITXINFEI_CALLCENTER_ADMIN_BASIC
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",   # 现行联调口径：boot 9010 / AGI 4573 / 媒体流 18091
    [string]$LoginId = "root_t1",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000001",
    [long]$SeatId = 115001224538000151,   # MT0004 / 3002
    [string]$Target = "3002",
    [string]$ArtifactDir = (Join-Path $env:TEMP "itxinfei-callcenter-e2e-artifacts"),
    # ---- UAS 前置自愈参数（默认值即本机测试环境实测配置，一般不用改）----
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '' }),
    [string]$Container = "asterisk",
    [string]$UasScript = (Join-Path $PSScriptRoot "uas.py"),
    [string]$Python = "python",
    [string]$UasUser = "t000001_3002",
    [string]$UasPassword = $env:ITXINFEI_CALLCENTER_UAS_PASSWORD,
    # ---- C6 监听用例前置：主管分机 + 主管坐席（需与目标坐席同技能组，同租户）----
    [long]$SupervisorSeatId = 114999798196000101,   # MT0002 / t000001_3001
    [long]$MonitorOperator = 116569890002000166,     # MT0002 绑定的系统用户(call_seat.user_id)
    [string]$SupervisorUasUser = "t000001_3001",
    [string]$SupervisorUasPassword = $env:ITXINFEI_CALLCENTER_SUPERVISOR_UAS_PASSWORD,
    [int]$UasReadyTimeoutSec = 90,
    [switch]$SkipUasCheck,
    # Basic 客户端凭据（admin:xxx 的 base64），经 ITXINFEI_CALLCENTER_ADMIN_BASIC 传入
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' })
)

$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_LOGIN_PASSWORD', 'ITXINFEI_CALLCENTER_VM_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
if (-not $SkipUasCheck) {
    if (-not $VmPassword) { throw "缺少环境变量 ITXINFEI_CALLCENTER_VM_PASSWORD（88 SSH 口令）" }
    if (-not $UasPassword) { throw "缺少环境变量 ITXINFEI_CALLCENTER_UAS_PASSWORD（UAS 话机口令）" }
    if (-not $SupervisorUasPassword) { throw "缺少环境变量 ITXINFEI_CALLCENTER_SUPERVISOR_UAS_PASSWORD（主管话机口令）" }
}
if (-not $ClientBasic) { throw "缺少环境变量 ITXINFEI_CALLCENTER_ADMIN_BASIC（客户端 Basic 凭据）" }
New-Item -ItemType Directory -Force -Path $ArtifactDir | Out-Null
$script:ClientBasic = $ClientBasic
$script:checks = 0; $script:failures = 0; $script:skips = 0
$script:token = $null
$script:lastEventId = 0
$script:allEvents = New-Object System.Collections.ArrayList

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}
function Skip([string]$name, [string]$reason) {
    $script:skips++
    Write-Host "[SKIP] $name — $reason" -ForegroundColor Yellow
}
function Info([string]$msg) { Write-Host "[INFO] $msg" -ForegroundColor Cyan }

function Call($method, $path, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $script:ClientBasic" }
    if ($script:token) { $headers.Authorization = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 20 }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 8) }
    try {
        $resp = Invoke-WebRequest @params
        return [pscustomobject]@{ Status = [int]$resp.StatusCode; Json = ($resp.Content | ConvertFrom-Json); Error = $null }
    } catch {
        $status = 0; $txt = $_.Exception.Message
        if ($_.Exception.Response) {
            $status = [int]$_.Exception.Response.StatusCode
            try { $txt = (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd() } catch {}
        }
        $json = $null
        try { $json = ($txt | ConvertFrom-Json) } catch {}
        return [pscustomobject]@{ Status = $status; Json = $json; Error = $txt }
    }
}

function Save-Artifact([string]$name, $obj) {
    $path = Join-Path $ArtifactDir $name
    ($obj | ConvertTo-Json -Depth 10) | Out-File -FilePath $path -Encoding utf8
    return $path
}

# ---------------------------- UAS 前置自愈 ----------------------------

function Invoke-Ssh([string]$command) {
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    # pwsh -> native(ssh) 会把命令里的引号吃掉（Windows OpenSSH），带引号的 Asterisk CLI 传过去就语法错乱；
    # 统一 base64 编码后由远端 `base64 -d | bash` 还原执行，保证命令逐字节一致。
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($command))
    $remote = "echo $b64 | base64 -d | bash"
    if ($sshpass) {
        $out = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=3 "$VmUser@$VmHost" $remote 2>&1
    } else {
        # 本机开发机到内网已配免密：没有 sshpass.exe 时直接走 ssh，避免因工具缺失整条回归跑不起来
        $out = ssh -o BatchMode=yes -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=3 "$VmUser@$VmHost" $remote 2>&1
    }
    if ($LASTEXITCODE -ne 0) { throw "SSH($LASTEXITCODE): $command`n$out" }
    return ($out | Out-String)
}

# 返回 Avail / NonQual / Missing 三者之一
function Get-UasContact([string]$user) {
    $raw = Invoke-Ssh "docker exec $Container asterisk -rx 'pjsip show contacts'"
    foreach ($line in ($raw -split "`n")) {
        if ($line -match ("Contact:\s+" + [regex]::Escape($user) + "/sip:")) {
            if ($line -match "\b(Avail|NonQual|Unavail)\b") { return $Matches[1] }
            return "Unknown"
        }
    }
    return "Missing"
}

function Start-Uas([string]$user, [string]$password, [string]$localPort, [string]$rtpBase) {
    if (-not (Test-Path -LiteralPath $UasScript)) { throw "找不到 UAS 脚本: $UasScript" }
    $log = Join-Path $env:TEMP ("itxinfei-callcenter-uas-" + $user + ".out.log")
    $err = Join-Path $env:TEMP ("itxinfei-callcenter-uas-" + $user + ".err.log")
    $proc = Start-Process -FilePath $Python `
        -ArgumentList @($UasScript, $VmHost, "5060", $user, $password, $user, $localPort, $rtpBase) `
        -WorkingDirectory (Split-Path -Parent $UasScript) `
        -RedirectStandardOutput $log -RedirectStandardError $err -WindowStyle Hidden -PassThru
    Info "UAS 未在线($user)，已拉起 pid=$($proc.Id)，日志 $log"
    # 秒退快速失败：端口被占/密码错/依赖缺失时进程立即退出，不能让轮询空等满超时
    Start-Sleep -Seconds 2
    if ($proc.HasExited) {
        $tail = ""
        if (Test-Path -LiteralPath $err) { $tail = ((Get-Content -LiteralPath $err -Tail 5 -ErrorAction SilentlyContinue) -join " | ") }
        throw "UAS 启动即退出($user, pid=$($proc.Id), exit=$($proc.ExitCode)): $tail"
    }
}

function Ensure-UasOnline([string]$user, [string]$password, [string]$localPort, [string]$rtpBase) {
    $state = Get-UasContact $user
    if ($state -eq "Avail") { Info "UAS $user 已在线(Avail)"; return }
    Info "UAS $user contact=$state，触发自愈"
    Start-Uas $user $password $localPort $rtpBase | Out-Null
    $deadline = (Get-Date).AddSeconds($UasReadyTimeoutSec)
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 3
        $state = Get-UasContact $user
        if ($state -eq "Avail") { Info "UAS $user 自愈成功(Avail)"; return }
    }
    throw "UAS $user 自愈超时(${UasReadyTimeoutSec}s)仍不可用(contact=$state)"
}

# ---------------------------- 事件与状态辅助 ----------------------------

function Drain-Events {
    $res = Call GET "/itxinfei-callcenter-aster/call-control/events?afterId=$script:lastEventId&limit=200"
    if ($res.Status -eq 200 -and $res.Json.code -eq 200 -and $res.Json.data.events) {
        foreach ($e in $res.Json.data.events) {
            [void]$script:allEvents.Add($e)
            if ($e.id -gt $script:lastEventId) { $script:lastEventId = $e.id }
        }
    }
}

function Wait-Status([string]$callId, [string[]]$expected, [int]$timeoutSec = 40) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    $last = $null
    while ((Get-Date) -lt $deadline) {
        $res = Call GET "/itxinfei-callcenter-aster/call-control/calls/$callId"
        if ($res.Status -eq 200 -and $res.Json.code -eq 200 -and $null -ne $res.Json.data) {
            $last = $res.Json.data
            if ($expected -contains $last.status) { return $last }
        }
        Drain-Events | Out-Null
        Start-Sleep -Milliseconds 500
    }
    return $last
}

function Wait-Event([string]$callId, [string]$type, [int]$timeoutSec = 40) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        Drain-Events | Out-Null
        $hit = $script:allEvents | Where-Object { $_.callId -eq $callId -and $_.type -eq $type } | Select-Object -Last 1
        if ($hit) { return $hit }
        Start-Sleep -Milliseconds 500
    }
    return $null
}

function New-Call {
    param([string]$caseName)
    $body = @{ seatId = $SeatId; target = $Target; device = "udp"; timeout = 30 }
    $res = Call POST "/itxinfei-callcenter-aster/call-control/originate" $body
    if ($res.Status -ne 200 -or $res.Json.code -ne 200) {
        Record "$caseName originate" $false "HTTP $($res.Status) body=$($res.Error)"
        return $null
    }
    $callId = $res.Json.data.callId
    Save-Artifact "$caseName.originate.json" $res.Json
    Info "$caseName originate callId=$callId"
    $answered = Wait-Status $callId @("ANSWERED") 40
    Record "$caseName 接通(ANSWERED)" ($null -ne $answered -and $answered.status -eq "ANSWERED") `
        ("detail=" + $answered.detail + ", agent=" + $answered.agentChannel + ", target=" + $answered.targetChannel)
    if (-not $answered -or $answered.status -ne "ANSWERED") { return $null }
    return $answered
}

function Stop-Call([string]$callId, [string]$caseName) {
    $res = Call POST "/itxinfei-callcenter-aster/call-control/$callId/hangup"
    Save-Artifact "$caseName.hangup.json" $res.Json
    $ev = Wait-Event $callId "HUNGUP" 15
    Record "$caseName 挂断(HUNGUP)" ($null -ne $ev) ("channel=" + $ev.channel + ", cause=" + $ev.causeTxt)
}

# ChanSpy 通道断言：按「被监听腿 + 模式后缀」精确匹配，避开共享机上其他会话的监听腿干扰
function Assert-ChanSpy([string]$caseName, [bool]$expect, [string]$agentChannel, [string]$suffix) {
    if ($SkipUasCheck) { Skip $caseName "需 SSH 查 Asterisk（-SkipUasCheck）"; return }
    if ([string]::IsNullOrWhiteSpace($agentChannel)) { Record $caseName $false "取不到 agentChannel"; return }
    $pattern = "ChanSpy!" + [regex]::Escape($agentChannel) + "," + $suffix
    $hit = $false
    foreach ($line in ((Invoke-Ssh "docker exec $Container asterisk -rx 'core show channels concise'") -split "`n")) {
        if ($line -match $pattern) { $hit = $true; break }
    }
    Record $caseName ($hit -eq $expect) ("期望=" + $expect + ", agent=" + $agentChannel + ", 后缀=" + $suffix)
}

try {
    # ---------- UAS 前置自愈 ----------
    if (-not $SkipUasCheck) {
        Ensure-UasOnline $UasUser $UasPassword "5080" "5082"
        Ensure-UasOnline $SupervisorUasUser $SupervisorUasPassword "5180" "5182"
    } else {
        Info "跳过 UAS 前置检查(-SkipUasCheck)"
    }

    # ---------- 登录 ----------
    $loginBody = @{ loginId = $LoginId; passWord = $Password; tenantCode = $TenantCode; grantType = "password" }
    $login = Call POST "/itxinfei-callcenter-auth/auth/login" $loginBody
    if ($login.Status -ne 200 -or $login.Json.code -ne 200) {
        throw "登录失败: HTTP $($login.Status), body=$($login.Error)"
    }
    $script:token = $login.Json.data.accessToken
    Info "已登录 $LoginId / $TenantCode"
    Save-Artifact "login.json" $login.Json

    # ---------- C2 坐席互拨 ----------
    $c2 = New-Call "C2"
    if ($c2) {
        Start-Sleep -Seconds 6
        $mid = Call GET "/itxinfei-callcenter-aster/call-control/calls/$($c2.callId)"
        Save-Artifact "C2.mid-call.json" $mid.Json
        Record "C2 通话中状态保持" ($mid.Json.data.status -eq "ANSWERED") "status=$($mid.Json.data.status)"
        Stop-Call $c2.callId "C2"
    }

    # ---------- C3 保持 / 恢复 ----------
    $c3 = New-Call "C3"
    if ($c3) {
        Start-Sleep -Seconds 2
        $hold = Call POST "/itxinfei-callcenter-aster/call-control/$($c3.callId)/hold"
        Save-Artifact "C3.hold.json" $hold.Json
        $holdEv = Wait-Event $c3.callId "HOLD" 15
        Record "C3 保持(HOLD)" ($null -ne $holdEv) ("detail=" + $holdEv.detail)
        Start-Sleep -Seconds 3
        $cur = Wait-Status $c3.callId @("HOLD", "ANSWERED") 5
        Record "C3 保持态持续" ($cur.status -eq "HOLD") "status=$($cur.status)"
        $unhold = Call POST "/itxinfei-callcenter-aster/call-control/$($c3.callId)/unhold"
        Save-Artifact "C3.unhold.json" $unhold.Json
        $unholdEv = Wait-Event $c3.callId "UNHOLD" 20
        Record "C3 恢复(UNHOLD)" ($null -ne $unholdEv) ("detail=" + $unholdEv.detail)
        Start-Sleep -Seconds 2
        $back = Wait-Status $c3.callId @("ANSWERED") 10
        Record "C3 恢复后回到 ANSWERED" ($null -ne $back -and $back.status -eq "ANSWERED") "status=$($back.status)"
        Stop-Call $c3.callId "C3"
    }

    # ---------- C4a 盲转 ----------
    $c4a = New-Call "C4a"
    if ($c4a) {
        Start-Sleep -Seconds 2
        $tr = Call POST "/itxinfei-callcenter-aster/call-control/$($c4a.callId)/transfer" @{ target = $Target }
        Save-Artifact "C4a.transfer.json" $tr.Json
        $trEv = Wait-Event $c4a.callId "TRANSFERRED" 20
        Record "C4a 盲转(TRANSFERRED)" ($null -ne $trEv) ("detail=" + $trEv.detail)
        Start-Sleep -Seconds 2
        Stop-Call $c4a.callId "C4a"
    }

    # ---------- C4b 咨询转 -> 完成 ----------
    $c4b = New-Call "C4b"
    if ($c4b) {
        Start-Sleep -Seconds 2
        $cs = Call POST "/itxinfei-callcenter-aster/call-control/$($c4b.callId)/consult" @{ target = $Target }
        Save-Artifact "C4b.consult.json" $cs.Json
        $csEv = Wait-Event $c4b.callId "CONSULT" 20
        Record "C4b 发起咨询(CONSULT)" ($null -ne $csEv) ("detail=" + $csEv.detail + ", third=" + $csEv.thirdChannel)
        $joined = Wait-Event $c4b.callId "THIRD_JOINED" 40
        Record "C4b 第三方入房(THIRD_JOINED)" ($null -ne $joined) ("detail=" + $joined.detail)
        if ($joined) {
            $cc = Call POST "/itxinfei-callcenter-aster/call-control/$($c4b.callId)/consult/complete"
            Save-Artifact "C4b.complete.json" $cc.Json
            $doneEv = Wait-Event $c4b.callId "TRANSFERRED" 20
            Record "C4b 完成咨询(TRANSFERRED)" ($null -ne $doneEv) ("detail=" + $doneEv.detail)
            Start-Sleep -Seconds 2
            Stop-Call $c4b.callId "C4b"
        }
    }

    # ---------- C4c 咨询转 -> 取消 ----------
    $c4c = New-Call "C4c"
    if ($c4c) {
        Start-Sleep -Seconds 2
        $cs = Call POST "/itxinfei-callcenter-aster/call-control/$($c4c.callId)/consult" @{ target = $Target }
        $joined = Wait-Event $c4c.callId "THIRD_JOINED" 40
        Record "C4c 第三方入房" ($null -ne $joined) ("detail=" + $joined.detail)
        if ($joined) {
            $cancel = Call POST "/itxinfei-callcenter-aster/call-control/$($c4c.callId)/consult/cancel"
            Save-Artifact "C4c.cancel.json" $cancel.Json
            $rsEv = Wait-Event $c4c.callId "RESTORED" 20
            Record "C4c 取消咨询(RESTORED)" ($null -ne $rsEv) ("detail=" + $rsEv.detail)
            Start-Sleep -Seconds 2
            Stop-Call $c4c.callId "C4c"
        }
    }

    # ---------- C5 三方会议 ----------
    $c5 = New-Call "C5"
    if ($c5) {
        Start-Sleep -Seconds 2
        $cf = Call POST "/itxinfei-callcenter-aster/call-control/$($c5.callId)/conference" @{ target = $Target }
        Save-Artifact "C5.conference.json" $cf.Json
        $cfEv = Wait-Event $c5.callId "CONFERENCE" 20
        Record "C5 发起会议(CONFERENCE)" ($null -ne $cfEv) ("detail=" + $cfEv.detail + ", room=" + $cfEv.detail)
        $joined = Wait-Event $c5.callId "THIRD_JOINED" 40
        Record "C5 第三方入会(THIRD_JOINED)" ($null -ne $joined) ("detail=" + $joined.detail)
        if ($joined) {
            Start-Sleep -Seconds 3
            $end = Call POST "/itxinfei-callcenter-aster/call-control/$($c5.callId)/conference/end"
            Save-Artifact "C5.end.json" $end.Json
            $rsEv = Wait-Event $c5.callId "RESTORED" 20
            Record "C5 结束会议(RESTORED)" ($null -ne $rsEv) ("detail=" + $rsEv.detail)
            Start-Sleep -Seconds 2
            Stop-Call $c5.callId "C5"
        }
    }

    # ---------- C6 监听：listen / whisper / barge（同一通话依次切换），并验证监听腿回收 ----------
    # 前置：主管分机已在线（上方自愈）；主管坐席与目标坐席同技能组由测试数据保证。
    $c6 = New-Call "C6"
    if ($c6) {
        Start-Sleep -Seconds 2
        $agentChannel = $c6.agentChannel
        $prevSuffix = $null
        foreach ($m in @(@{ n = "listen"; s = "bq" }, @{ n = "whisper"; s = "bwq" }, @{ n = "barge"; s = "bBq" })) {
            $name = $m.n
            $tk = Call POST "/itxinfei-callcenter-aster/call-control/monitor/ticket" @{
                callId = $c6.callId; mode = $name; supervisorSeat = $SupervisorSeatId; operator = $MonitorOperator
            }
            Save-Artifact "C6-$name.ticket.json" $tk.Json
            Record "C6 监听票据($name)" ($tk.Status -eq 200 -and $tk.Json.code -eq 200) ("code=" + $tk.Json.code)
            if ($tk.Status -ne 200 -or $tk.Json.code -ne 200) { break }
            $mon = Call POST "/itxinfei-callcenter-aster/call-control/$($c6.callId)/monitor?mode=$name&supervisorSeat=$SupervisorSeatId&ticket=$($tk.Json.data.code)"
            Save-Artifact "C6-$name.monitor.json" $mon.Json
            Record "C6 下发监听($name)" ($mon.Status -eq 200 -and $mon.Json.code -eq 200) ("code=" + $mon.Json.code)
            $monEv = Wait-Event $c6.callId "MONITOR" 20
            Record "C6 监听事件(MONITOR,$name)" ($null -ne $monEv) ("detail=" + $monEv.detail)
            Start-Sleep -Seconds 2
            Assert-ChanSpy "C6 ChanSpy 通道($name,$($m.s))" $true $agentChannel $m.s
            if ($prevSuffix) {
                # 换模式时服务端先收旧腿再起新腿，旧模式通道不应残留
                Assert-ChanSpy "C6 旧监听腿已回收($prevSuffix)" $false $agentChannel $prevSuffix
            }
            $prevSuffix = $m.s
        }
        Start-Sleep -Seconds 2
        Stop-Call $c6.callId "C6"
        Start-Sleep -Seconds 3
        # 挂断后监听腿必须被服务端回收；漏回收会让 ChanSpy 通道长期占线（本次修复点）
        Assert-ChanSpy "C6 挂断后无残留监听腿($prevSuffix)" $false $agentChannel $prevSuffix
    }

    # ---------- C1 注册在线佐证（只读） ----------
    $live = Call GET "/itxinfei-callcenter-aster/call-control/live?seatId=$SeatId"
    Save-Artifact "C1.live.json" $live.Json
    Drain-Events | Out-Null
    Save-Artifact "events-all.json" $script:allEvents

    Write-Host ""
    Write-Host "==== 汇总 checks=$($script:checks) failures=$($script:failures) skips=$($script:skips) ====" -ForegroundColor White
    if ($script:failures -gt 0) { exit 1 }
    # 显式收尾：避免 pwsh -File 因残余 native 子进程句柄延迟退出
    exit 0
} catch {
    Write-Host "[ERROR] $_" -ForegroundColor Red
    Write-Host $_.ScriptStackTrace
    exit 2
}