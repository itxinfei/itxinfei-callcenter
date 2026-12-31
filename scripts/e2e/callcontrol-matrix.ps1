<#
.SYNOPSIS
    坐席通话控制（/call-control）回归：点击外呼 → 保持/恢复 → 盲转 → 查询接口。

.DESCRIPTION
    没有真实外线时怎么造成"一通真通话"：
      88 上 baresip 一个进程挂三个账号（3001 坐席 / 9001 被叫 / 9002 转接目标），
      都是 answermode=auto，所以 Originate 一振铃就自动接，dialplan 里 from-internal 的
      `_[1-9]XXX` 把坐席腿拨到 9001，形成真实两腿桥接。
    注意 baresip 的 aufile 播完会导致 menu 模块报 audio error 并挂断通话，
    静音文件必须是长文件（/tmp/brsip/silence8k.wav 用 1 小时静音），否则通话会在 30 秒时莫名断开。

    七个场景：
      1 点击外呼   → 两腿桥接，API 状态 ANSWERED
      2 保持       → status=HOLD/held=true，客户腿进入 MusicOnHold，两腿都不断
      3 恢复       → status=ANSWERED/held=false，两腿重新回到同一个桥
      4 盲转       → status=TRANSFERRED，坐席腿消失，客户腿与转接目标同桥
      5 咨询转     → status=CONSULTING，客户听保持音乐，坐席与第三方在会议里私聊；
                     complete 后 status=TRANSFERRED，客户与第三方在会议里继续
      6 三方会议   → status=CONFERENCE，三方同房间；end 后回到 ANSWERED 并重新桥接
      7 查询接口   → calls / live / events 三个只读接口可用
    ARI 可用时保持走通道级 MOH（不拆桥），ARI 不可用时后端回退 AMI Redirect（拆桥 + Wait），
    两种都要能通过，所以断言只认"业务结果"（客户腿在放等待音乐 / 恢复后重新桥接）。

.PARAMETER Base
    后端地址，默认本机 9010

.PARAMETER SshHost
    跑 Asterisk 容器的机器

.EXAMPLE
    pwsh -NoProfile -File scripts\e2e\callcontrol-matrix.ps1
#>
param(
    [string]$Base = "http://127.0.0.1:9010",
    [string]$SshHost = "itxinfei@192.168.20.88",
    [string]$SshPassword = "",
    [string]$AdminLoginId = "admin",
    [string]$AdminPassword = "",
    [string]$AdminBasic = "",
    [long]$SeatId = 115000465890000105,
    [string]$SeatExtension = "3001",
    [string]$Target = "9001",
    [string]$TransferTarget = "9002",
    # 监听用主管坐席：必须与目标坐席同技能组，且坐席绑定的系统用户就是申请人
    [long]$SupervisorSeatId = 114999725355000111,
    [string]$SupervisorExtension = "2002",
    [long]$OperatorUserId = 1,
    [int]$AnswerTimeoutSeconds = 20,
    [int]$HoldSeconds = 5,
    [switch]$KeepArtifacts
)

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

# ------------------------------------------------------------ 小工具
$script:pass = 0
$script:fail = 0
$script:evidence = [ordered]@{ at = (Get-Date).ToString("s"); base = $Base; seatId = $SeatId; cases = @() }

function Ok([string]$name, [string]$detail) {
    $script:pass++
    Write-Host "  [PASS] $name" -ForegroundColor Green -NoNewline
    if ($detail) { Write-Host " — $detail" -ForegroundColor DarkGray } else { Write-Host "" }
    $script:evidence.cases += [ordered]@{ name = $name; ok = $true; detail = $detail }
}
function Bad([string]$name, [string]$detail) {
    $script:fail++
    Write-Host "  [FAIL] $name" -ForegroundColor Red -NoNewline
    if ($detail) { Write-Host " — $detail" -ForegroundColor DarkGray } else { Write-Host "" }
    $script:evidence.cases += [ordered]@{ name = $name; ok = $false; detail = $detail }
}
function Step([string]$text) { Write-Host "`n== $text" -ForegroundColor Cyan }
function Info([string]$text) { Write-Host "       $text" -ForegroundColor Gray }

# Asterisk CLI：远端机器上执行 docker exec asterisk asterisk -rx "<命令>"
function Ast([string]$command) {
    $remote = 'docker exec asterisk asterisk -rx "' + $command + '"'
    ($script:sshRunner.Invoke($remote) -join "`n")
}

# 通道 → BridgeID 对照（core show channels verbose 的最后一列就是 BridgeID）
function BridgeMap() {
    $map = @{}
    $out = Ast "core show channels verbose"
    foreach ($line in ($out -split "`n")) {
        if ($line -match '^(PJSIP/\S+|Local/\S+|Surrogate/\S+)\s') {
            $name = $Matches[1]
            $bridge = ($line.Trim() -split '\s+')[-1]
            if ($bridge -ne 'BridgeID' -and $bridge -match '^[0-9a-f\-]{8,}$') { $map[$name] = $bridge }
        }
    }
    $map
}

function Alive([string]$channel) {
    $out = Ast "core show channel $channel"
    return ($out -notmatch 'not a known channel')
}

# ------------------------------------------------------------ 鉴权
if (-not $AdminPassword) { $AdminPassword = $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD }
if (-not $AdminPassword) { throw "缺后台管理员密码：设 ITXINFEI_CALLCENTER_LOGIN_PASSWORD 或传 -AdminPassword" }
if (-not $AdminBasic) { $AdminBasic = $env:ITXINFEI_CALLCENTER_ADMIN_BASIC }
if (-not $AdminBasic) { $AdminBasic = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("${AdminLoginId}:SCewmm")) }

$script:sshRunner = {
    param($remote)
    if ($script:sshPassword) {
        $env:SSHPASS = $script:sshPassword
        return (sshpass -e ssh -o StrictHostKeyChecking=no -n $script:sshHost $remote 2>&1)
    }
    return (ssh -o StrictHostKeyChecking=no -n $script:sshHost $remote 2>&1)
}
$script:sshHost = $SshHost
$script:sshPassword = $SshPassword

$loginBody = @{ loginId = $AdminLoginId; passWord = $AdminPassword; grantType = "password"; tenantCode = "000000" } | ConvertTo-Json
$loginResp = Invoke-RestMethod -Uri "$Base/itxinfei-callcenter-auth/auth/login" -Method Post `
    -Headers @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $AdminBasic" } `
    -Body ([Text.Encoding]::UTF8.GetBytes($loginBody))
$token = $loginResp.data.accessToken
if (-not $token) { throw "登录失败：$($loginResp.message)" }
$script:headers = @{ "Content-Type" = "application/json; charset=utf-8"; "Authorization" = "itxinfei-callcenter $token" }
Info "登录成功"

function Api([string]$method, [string]$path, $body) {
    $params = @{ Uri = "$Base/itxinfei-callcenter-aster$path"; Method = $method; Headers = $script:headers; SkipHttpErrorCheck = $true }
    if ($body) { $params.Body = [Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Depth 10 -Compress)) }
    (Invoke-WebRequest @params).Content | ConvertFrom-Json
}

function WaitStatus([string]$callId, [string[]]$want, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    $last = $null
    while ((Get-Date) -lt $deadline) {
        $r = Api GET "/call-control/calls/$callId"
        if ($r.data) {
            $last = $r.data
            if ($want -contains "$($last.status)") { return $last }
            if (@("FAILED", "HUNGUP") -contains "$($last.status)") { return $last }
        }
        Start-Sleep -Milliseconds 700
    }
    return $last
}

# ------------------------------------------------------------ 1. 点击外呼接通
Step "1. 场景一：点击外呼接通（坐席 $SeatExtension → 被叫 $Target）"
$orig = Api POST "/call-control/originate" @{ seatId = $SeatId; target = $Target }
if ("$($orig.code)" -ne "200") { Bad "Originate 返回成功" "code=$($orig.code) msg=$($orig.message)"; throw "点击外呼失败，后续场景无法继续" }
$callId = $orig.data.callId
Ok "Originate 返回成功" "callId=$callId"
Info "首包状态：$($orig.data.status)（异步下发，正常）"

$call = WaitStatus $callId @("ANSWERED") $AnswerTimeoutSeconds
if ("$($call.status)" -eq "ANSWERED") { Ok "通话接通" "status=ANSWERED，坐席腿=$($call.agentChannel)，被叫腿=$($call.targetChannel)" }
else { Bad "通话接通" "status=$($call.status) detail=$($call.detail)"; throw "未接通，后续场景无法继续" }

$map = BridgeMap
$ag = "$($call.agentChannel)"; $tg = "$($call.targetChannel)"
$alive = (Alive $ag) -and (Alive $tg)
if ($alive) { Ok "两条通道都活着" "$ag / $tg" } else { Bad "两条通道都活着" "$ag alive=$(Alive $ag)，$tg alive=$(Alive $tg)" }
if ($alive -and $map[$ag] -and $map[$ag] -eq $map[$tg]) { Ok "两腿在同一个桥" "bridge=$($map[$ag])" }
else { Bad "两腿在同一个桥" "agent=$($map[$ag]) target=$($map[$tg])" }

# ------------------------------------------------------------ 2. 保持
Step "2. 场景二：保持（客户听等待音乐）"
$hold = Api POST "/call-control/$callId/hold" @{}
if ("$($hold.code)" -eq "200" -and "$($hold.data.status)" -eq "HOLD" -and "$($hold.data.held)" -eq "True") {
    Ok "保持接口成功" "status=HOLD，held=true"
} else {
    Bad "保持接口成功" "code=$($hold.code) status=$($hold.data.status) held=$($hold.data.held) msg=$($hold.message)"
}
Start-Sleep $HoldSeconds
$channels = Ast "core show channels"
if ($channels -match 'MusicOnHold') { Ok "客户腿在放等待音乐" "MusicOnHold 出现" } else { Bad "客户腿在放等待音乐" "core show channels 里没有 MusicOnHold" }
if ((Alive $ag) -and (Alive $tg)) { Ok "保持期间两腿都没断" "保持 $HoldSeconds 秒后仍在" } else { Bad "保持期间两腿都没断" "agent=$(Alive $ag) target=$(Alive $tg)" }

# ------------------------------------------------------------ 3. 恢复
Step "3. 场景三：恢复（重新桥接）"
$unhold = Api POST "/call-control/$callId/unhold" @{}
if ("$($unhold.code)" -eq "200" -and "$($unhold.data.status)" -eq "ANSWERED" -and "$($unhold.data.held)" -eq "False") {
    Ok "恢复接口成功" "status=ANSWERED，held=false"
} else {
    Bad "恢复接口成功" "code=$($unhold.code) status=$($unhold.data.status) held=$($unhold.data.held) msg=$($unhold.message)"
}
Start-Sleep 6
$map2 = BridgeMap
$stillAlive = (Alive $ag) -and (Alive $tg)
if ($stillAlive) { Ok "恢复后两腿都还在" "$ag / $tg" } else { Bad "恢复后两腿都还在" "agent=$(Alive $ag) target=$(Alive $tg)" }
if ($stillAlive -and $map2[$ag] -and $map2[$ag] -eq $map2[$tg]) { Ok "恢复后重新回到同一个桥" "bridge=$($map2[$ag])" }
else { Bad "恢复后重新回到同一个桥" "agent=$($map2[$ag]) target=$($map2[$tg])" }
$channels2 = Ast "core show channels"
if ($channels2 -notmatch 'MusicOnHold') { Ok "恢复后不再放等待音乐" "MusicOnHold 已消失" } else { Bad "恢复后不再放等待音乐" "仍在 MusicOnHold" }

# ------------------------------------------------------------ 4. 盲转
Step "4. 场景四：盲转（转给 $TransferTarget，坐席腿挂断）"
$tr = Api POST "/call-control/$callId/transfer" @{ target = $TransferTarget }
if ("$($tr.code)" -eq "200" -and "$($tr.data.status)" -eq "TRANSFERRED") { Ok "盲转接口成功" "status=TRANSFERRED" }
else { Bad "盲转接口成功" "code=$($tr.code) status=$($tr.data.status) msg=$($tr.message)" }
Start-Sleep 5
if (-not (Alive $ag)) { Ok "坐席腿已挂断" "$ag 不在通道列表" } else { Bad "坐席腿已挂断" "$ag 还在" }
$map3 = BridgeMap
$newLeg = @($map3.Keys | Where-Object { $_ -like "PJSIP/$TransferTarget-*" })
$customerLegOk = $tg -and $map3[$tg]
if ($newLeg.Count -gt 0 -and $customerLegOk -and $map3[$tg] -eq $map3[$newLeg[0]]) {
    Ok "客户腿与转接目标在同一桥" "customer=$tg <-> new=$($newLeg[0])"
} else {
    Bad "客户腿与转接目标在同一桥" "customer=$tg bridge=$($map3[$tg])，新腿=$($newLeg -join ',')"
}

# ------------------------------------------------------------ 5. 咨询转
function ConfMembers([string]$room) {
    $out = Ast "confbridge list $room"
    @($out -split "`n" | Where-Object { $_ -match '^\s*(PJSIP|Local)/' } | ForEach-Object { ($_.Trim() -split '\s+')[0] })
}

# 会议里的"第三方"是 Local/<target>@from-internal 这条腿（它再对 Dial 出 PJSIP/<target>），
# 两种形态都要认，否则会把正常入会误判成没入会。
function HasThird([string]$joined, [string]$target) {
    $t = [regex]::Escape($target)
    return ($joined -match "Local/$t@from-internal") -or ($joined -match "PJSIP/$t-")
}

function StartCall() {
    $o = Api POST "/call-control/originate" @{ seatId = $SeatId; target = $Target }
    if ("$($o.code)" -ne "200") { throw "点击外呼失败：code=$($o.code) msg=$($o.message)" }
    $c = WaitStatus $o.data.callId @("ANSWERED") $AnswerTimeoutSeconds
    if ("$($c.status)" -ne "ANSWERED") { throw "通话未接通：status=$($c.status) detail=$($c.detail)" }
    $c
}

function WaitThirdJoined([string]$callId, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    $last = $null
    while ((Get-Date) -lt $deadline) {
        $r = Api GET "/call-control/calls/$callId"
        if ($r.data) {
            $last = $r.data
            if ("$($last.thirdJoined)" -eq "True") { return $last }
            if (@("FAILED", "HUNGUP", "ANSWERED") -contains "$($last.status)" -and "$($last.thirdJoined)" -ne "True") { return $last }
        }
        Start-Sleep -Milliseconds 700
    }
    $last
}

Step "5. 场景五：咨询转（客户听保持音乐，坐席先与 $TransferTarget 私聊，再完成转接）"
$c5 = StartCall
$c5id = $c5.callId
Info "接通，坐席腿=$($c5.agentChannel)，客户腿=$($c5.targetChannel)"
$consult = Api POST "/call-control/$c5id/consult" @{ target = $TransferTarget }
if ("$($consult.code)" -eq "200" -and "$($consult.data.status)" -eq "CONSULTING" -and $consult.data.thirdChannel) {
    Ok "咨询接口成功" "status=CONSULTING，第三方腿=$($consult.data.thirdChannel)，房间=$($consult.data.room)"
} else {
    Bad "咨询接口成功" "code=$($consult.code) status=$($consult.data.status) third=$($consult.data.thirdChannel) msg=$($consult.message)"
}
Start-Sleep 3
$ch5 = Ast "core show channels"
if ($ch5 -match 'MusicOnHold') { Ok "客户腿在听保持音乐" "MusicOnHold 出现（客户听不到咨询对话）" } else { Bad "客户腿在听保持音乐" "没看到 MusicOnHold" }
$joined = WaitThirdJoined $c5id 20
if ("$($joined.thirdJoined)" -eq "True") { Ok "被咨询方接听并进入会议" "thirdJoined=true" }
else { Bad "被咨询方接听并进入会议" "thirdJoined=$($joined.thirdJoined) status=$($joined.status) detail=$($joined.detail)" }
$c5room = "$($joined.room)"
$mem5 = ConfMembers $c5room
if ($mem5.Count -ge 2) { Ok "坐席与第三方在同一会议房间" "room=$c5room 成员=$($mem5 -join ',')" }
else { Bad "坐席与第三方在同一会议房间" "room=$c5room 成员=$($mem5 -join ',')" }
if ("$($mem5 -join ',')" -notmatch [regex]::Escape($c5.targetChannel)) { Ok "客户不在咨询会议里" "客户腿不在成员列表" }
else { Bad "客户不在咨询会议里" "客户腿意外进入了房间" }

$cmpl = Api POST "/call-control/$c5id/consult/complete" @{}
if ("$($cmpl.code)" -eq "200" -and "$($cmpl.data.status)" -eq "TRANSFERRED") { Ok "完成咨询转" "status=TRANSFERRED" }
else { Bad "完成咨询转" "code=$($cmpl.code) status=$($cmpl.data.status) msg=$($cmpl.message)" }
Start-Sleep 4
if (-not (Alive $c5.agentChannel)) { Ok "完成转接后坐席腿已挂断" "$($c5.agentChannel) 不在通道列表" }
else { Bad "完成转接后坐席腿已挂断" "$($c5.agentChannel) 还在" }
$mem5b = ConfMembers $c5room
$customerInRoom = "$($mem5b -join ',')" -match [regex]::Escape($c5.targetChannel)
$thirdInRoom = HasThird ($mem5b -join ',') $TransferTarget
if ($customerInRoom -and $thirdInRoom) { Ok "客户与第三方在会议里继续通话" "room=$c5room 成员=$($mem5b -join ',')" }
else { Bad "客户与第三方在会议里继续通话" "room=$c5room 成员=$($mem5b -join ',')" }
Api POST "/call-control/$c5id/hangup" @{} | Out-Null
Start-Sleep 2
foreach ($ch in @($c5.targetChannel) + $mem5b) { if ($ch -and (Alive $ch)) { Ast "channel request hangup $ch" | Out-Null } }

# ------------------------------------------------------------ 6. 三方会议
Step "6. 场景六：三方会议（客户 + 坐席 + $TransferTarget 同房间，结束后恢复双方）"
$c6 = StartCall
$c6id = $c6.callId
Info "接通，坐席腿=$($c6.agentChannel)，客户腿=$($c6.targetChannel)"
$conf = Api POST "/call-control/$c6id/conference" @{ target = $TransferTarget }
if ("$($conf.code)" -eq "200" -and "$($conf.data.status)" -eq "CONFERENCE" -and $conf.data.room) {
    Ok "发起三方会议成功" "status=CONFERENCE，房间=$($conf.data.room)，第三方腿=$($conf.data.thirdChannel)"
} else {
    Bad "发起三方会议成功" "code=$($conf.code) status=$($conf.data.status) room=$($conf.data.room) msg=$($conf.message)"
}
$j6 = WaitThirdJoined $c6id 20
if ("$($j6.thirdJoined)" -eq "True") { Ok "第三方已入会" "thirdJoined=true" } else { Bad "第三方已入会" "thirdJoined=$($j6.thirdJoined) status=$($j6.status) detail=$($j6.detail)" }
$c6room = "$($j6.room)"
$mem6 = ConfMembers $c6room
$hasCustomer = "$($mem6 -join ',')" -match [regex]::Escape($c6.targetChannel)
$hasAgent = "$($mem6 -join ',')" -match [regex]::Escape($c6.agentChannel)
$hasThird = HasThird ($mem6 -join ',') $TransferTarget
if ($mem6.Count -ge 3 -and $hasCustomer -and $hasAgent -and $hasThird) { Ok "三方都在同一会议房间" "members=$($mem6 -join ',')" }
else { Bad "三方都在同一会议房间" "members=$($mem6 -join ',')（客户=$hasCustomer 坐席=$hasAgent 三方=$hasThird）" }

$end6 = Api POST "/call-control/$c6id/conference/end" @{}
if ("$($end6.code)" -eq "200" -and "$($end6.data.status)" -eq "ANSWERED") { Ok "结束会议接口成功" "status=ANSWERED" }
else { Bad "结束会议接口成功" "code=$($end6.code) status=$($end6.data.status) msg=$($end6.message)" }
Start-Sleep 6
$map6 = BridgeMap
$a6 = "$($c6.agentChannel)"; $t6 = "$($c6.targetChannel)"
if ((Alive $a6) -and (Alive $t6)) { Ok "结束后双方都还在" "$a6 / $t6" } else { Bad "结束后双方都还在" "agent=$(Alive $a6) target=$(Alive $t6)" }
if ($map6[$a6] -and $map6[$a6] -eq $map6[$t6]) { Ok "结束后双方重新桥接" "bridge=$($map6[$a6])" }
else { Bad "结束后双方重新桥接" "agent=$($map6[$a6]) target=$($map6[$t6])" }
$mem6b = ConfMembers $c6room
if ($mem6b.Count -eq 0) { Ok "会议房间已清空" "room=$c6room 无成员" } else { Bad "会议房间已清空" "仍有成员=$($mem6b -join ',')" }
Api POST "/call-control/$c6id/hangup" @{} | Out-Null
Start-Sleep 2

# ------------------------------------------------------------ 8. 监听
function MonitorLegs() {
    $out = Ast "core show channels"
    @($out -split "`n" | Where-Object { $_ -match "^\s*PJSIP/$SupervisorExtension-" } | ForEach-Object {
        $cols = $_.Trim() -split '\s+'
        [pscustomobject]@{ Channel = $cols[0]; Application = ($cols[3..($cols.Count - 1)] -join ' ') }
    })
}

Step "8. 场景八：主管监听/耳语（票据 → $SupervisorExtension 接听 → ChanSpy）"
# 主管话机上可能还挂着上次测试遗留的自环腿（2002 Dial 2002），不清掉会让「残留」断言一直脏
foreach ($stale in @(MonitorLegs | Where-Object { $_.Application -notmatch 'ChanSpy' })) {
    Ast "channel request hangup $($stale.Channel)" | Out-Null
    Info "已清主管终端残留腿：$($stale.Channel)（$($stale.Application)）"
    Start-Sleep 1
}
$c8 = StartCall
$c8id = $c8.callId
Info "接通，坐席腿=$($c8.agentChannel)，客户腿=$($c8.targetChannel)"

$denied = Api POST "/call-control/$c8id/monitor?mode=listen&supervisorSeat=$SupervisorSeatId&ticket=deadbeef" $null
if ("$($denied.code)" -ne "200") { Ok "没有有效票据不能监听" "code=$($denied.code) msg=$($denied.message)" }
else { Bad "没有有效票据不能监听" "用假票据也放行了" }

$ticket = Api POST "/call-control/monitor/ticket" @{ callId = $c8id; mode = "listen"; supervisorSeat = $SupervisorSeatId; operator = $OperatorUserId }
if ("$($ticket.code)" -eq "200" -and $ticket.data.code) { Ok "监听票据下发成功" "mode=$($ticket.data.mode) 到期=$($ticket.data.expireTime)" }
else { Bad "监听票据下发成功" "code=$($ticket.code) msg=$($ticket.message)" }

$mon = Api POST "/call-control/$c8id/monitor?mode=listen&supervisorSeat=$SupervisorSeatId&ticket=$($ticket.data.code)" $null
if ("$($mon.code)" -eq "200" -and "$($mon.data.monitorMode)" -eq "listen") { Ok "发起监听成功" "monitorMode=$($mon.data.monitorMode)" }
else { Bad "发起监听成功" "code=$($mon.code) monitorMode=$($mon.data.monitorMode) msg=$($mon.message)" }

$legs = MonitorLegs
$spyLeg = $legs | Where-Object { $_.Application -match 'ChanSpy' } | Select-Object -First 1
if ($spyLeg) { Ok "主管终端接听并进入监听" "channel=$($spyLeg.Channel) app=$($spyLeg.Application)" }
else { Bad "主管终端接听并进入监听" "core show channels 里没有 PJSIP/$SupervisorExtension 的 ChanSpy（当前腿：$($legs.Channel -join ',')）" }

$reuse = Api POST "/call-control/$c8id/monitor?mode=listen&supervisorSeat=$SupervisorSeatId&ticket=$($ticket.data.code)" $null
if ("$($reuse.code)" -ne "200") { Ok "同一票据不能重复使用" "code=$($reuse.code) msg=$($reuse.message)" }
else { Bad "同一票据不能重复使用" "第二次仍放行" }

$whisperTicket = Api POST "/call-control/monitor/ticket" @{ callId = $c8id; mode = "whisper"; supervisorSeat = $SupervisorSeatId; operator = $OperatorUserId }
$wsp = Api POST "/call-control/$c8id/monitor?mode=whisper&supervisorSeat=$SupervisorSeatId&ticket=$($whisperTicket.data.code)" $null
if ("$($wsp.code)" -eq "200" -and "$($wsp.data.monitorMode)" -eq "whisper") { Ok "切到耳语模式成功" "monitorMode=whisper" }
else { Bad "切到耳语模式成功" "code=$($wsp.code) monitorMode=$($wsp.data.monitorMode) msg=$($wsp.message)" }
Start-Sleep 3
$legs2 = @(MonitorLegs | Where-Object { $_.Application -match 'ChanSpy' })
if ($legs2.Count -eq 1 -and $legs2[0].Application -match 'w') { Ok "旧监听腿已回收，只剩一条耳语腿" "channel=$($legs2[0].Channel) app=$($legs2[0].Application)" }
else { Bad "旧监听腿已回收，只剩一条耳语腿" "存活监听腿 $($legs2.Count) 条：$(($legs2 | ForEach-Object { "$($_.Channel)=$($_.Application)" }) -join ' | ')" }

Api POST "/call-control/$c8id/hangup" @{} | Out-Null
Start-Sleep 3
# 只看监听腿：主管话机上别的腿（Dial 自环等）不是监听，不能算残留
$legs3 = @(MonitorLegs | Where-Object { $_.Application -match 'ChanSpy' })
if ($legs3.Count -eq 0) { Ok "通话结束后监听腿被回收" "PJSIP/$SupervisorExtension 无残留" }
else { Bad "通话结束后监听腿被回收" "仍残留：$(($legs3 | ForEach-Object { $_.Channel }) -join ',')" }
foreach ($ch in @($c8.targetChannel) + @($legs3 | ForEach-Object { $_.Channel })) { if ($ch -and (Alive $ch)) { Ast "channel request hangup $ch" | Out-Null } }

# ------------------------------------------------------------ 9. 查询接口
Step "9. 场景九：查询接口（live / calls / events）"

$calls = Api GET "/call-control/calls?includeEnded=true"
$found = @($calls.data | Where-Object { $_.callId -eq $callId })
if ($found.Count -eq 1 -and "$($found[0].status)" -eq "TRANSFERRED") { Ok "calls 能查到这通电话" "status=TRANSFERRED" }
else { Bad "calls 能查到这通电话" "命中 $($found.Count) 条，status=$($found[0].status)" }

$live = Api GET "/call-control/live?seatId=$SeatId"
if ("$($live.code)" -eq "200") { Ok "live 接口可用" "返回 $(@($live.data).Count) 条在途会话" } else { Bad "live 接口可用" "code=$($live.code) msg=$($live.message)" }

$events = Api GET "/call-control/events?afterId=0&limit=50"
if ("$($events.code)" -eq "200" -and "$($events.data.lastId)" -ne "") { Ok "events 增量接口可用" "lastId=$($events.data.lastId)" }
else { Bad "events 增量接口可用" "code=$($events.code) lastId=$($events.data.lastId)" }

# 盲转后客户腿与转接目标还在通话，收尾全部挂掉
Api POST "/call-control/$callId/hangup" @{} | Out-Null
Start-Sleep 2
foreach ($ch in @($tg) + $newLeg) {
    if (Alive $ch) { Ast "channel request hangup $ch" | Out-Null }
}

# ------------------------------------------------------------ 收尾
Step "10. 收尾"
$mapEnd = BridgeMap
$left = @($mapEnd.Keys | Where-Object { $_ -like "PJSIP/$Target-*" -or $_ -like "PJSIP/$TransferTarget-*" })
# 这两个号码只用于回归，脚本负责清干净，避免下次跑的时候被上一轮的僵尸腿干扰断��
foreach ($ch in $left) { Ast "channel request hangup $ch" | Out-Null }
Info "清理残留通道：$(if ($left.Count -eq 0) { '无' } else { $left -join ',' })"

Write-Host "`n==================================================" -ForegroundColor Cyan
Write-Host ("PASS={0} FAIL={1}  callId={2}" -f $script:pass, $script:fail, $callId) -ForegroundColor $(if ($script:fail -eq 0) { "Green" } else { "Yellow" })

$dir = Join-Path $env:TEMP "itxinfei-callcenter-callcontrol"
if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
$file = Join-Path $dir ("callcontrol-{0}.json" -f (Get-Date -Format "yyyyMMdd-HHmmss"))
$script:evidence | ConvertTo-Json -Depth 8 | Set-Content -Path $file -Encoding utf8
Write-Host "       证据：$file" -ForegroundColor DarkGray
if ($script:fail -ne 0) { exit 1 }
