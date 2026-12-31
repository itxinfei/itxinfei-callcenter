# 呼入进技能组回归 —— 号码路由指向技能组这一条链路单独验
#
# 链路：sipp 冒充外线来电 → inbound-dialer → call.agi?type=1 → DID 判定 → 号码路由(route_type=4)
#       → enqueue → Queue(tenant1_queue) → 坐席接听 / 排队到超时
#
# 两个模式：
#   默认           坐席在线，验"排队→坐席接听→话单记坐席"
#   -NoSeat        先把坐席成员 pause 掉再打，验"排队无人接→客户被挂断→话单记未接听"
#
# 断言口径（这两条都踩过坑）：
#   - CDR 的 lastapp 必须是 Queue（不是 Dial），说明真的走了队列而不是直转坐席
#   - 无人接听时 hangup_state 必须是 1002（未接听），不能记成 1000（正常挂断）
#
# 已知限制：Asterisk 里 Queue 应用结束后 dialplan 会立即挂断客户通道（AGI 收到 HANGUP），
# 所以"排队无人接听 → 全忙溢出转 IVR/技能组/外线"这条策略在当前 AGI 内建队列的结构下不会生效，
# 需要在进队列前用 Local 通道包裹（客户腿留在 Dial 上）才能实现，见脚本末尾说明。
#
# 前置：后端 boot（默认 9010）、Asterisk 在跑、88 上有 sipp、号码路由已指向技能组
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/queue-matrix.ps1              # 坐席在线
#   pwsh -NoProfile -File scripts/e2e/queue-matrix.ps1 -NoSeat       # 坐席全忙/离线
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$SshHost = "itxinfei@192.168.20.88",
    [string]$SippHost = "127.0.0.1",
    [int]$SippPort = 5060,
    [int]$LocalPort = 5093,
    [string]$Did = "027888888",
    [string]$Caller = "",
    [string]$QueueName = "tenant1_queue",
    [string]$SeatExtension = "3001",
    [int]$TalkSeconds = 8,
    # -NoSeat 会先签出坐席，收尾用这条线路签回（默认坐席 3001 平时用的 UAS 仿真线路）
    [string]$LineId = "trunk_118189577949000162",
    [switch]$NoSeat,
    [switch]$KeepArtifacts
)
$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
if (-not $Caller) { $Caller = "139" + (Get-Random -Minimum 10000000 -Maximum 99999999) }
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-queue"
$null = New-Item -ItemType Directory -Path $artifactDir -Force

function Step([string]$t) { Write-Host "`n== $t" -ForegroundColor Cyan }
function Ok([string]$n, [string]$d) { $script:pass++; Write-Host "[PASS] $n — $d" -ForegroundColor Green }
function Bad([string]$n, [string]$d) { $script:fail++; Write-Host "[FAIL] $n — $d" -ForegroundColor Red }
function Info([string]$d) { Write-Host "       $d" -ForegroundColor Gray }

function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; grantType = "password"; tenantCode = $TenantCode } | ConvertTo-Json
    $json = (Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck).Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录失败: code=$($json.code) msg=$($json.message)" }
    return $json.data.accessToken
}

function Api([string]$method, [string]$path, $body = $null, [switch]$AllowFail) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 12) }
    $json = (Invoke-WebRequest @params).Content | ConvertFrom-Json
    if ($json.code -ne 200) { if ($AllowFail) { return $null }; throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

function PageList($d) { if ($null -eq $d) { return @() }; if ($d.list) { return $d.list }; if ($d.records) { return $d.records }; return @() }

function Sql([string]$query) {
    # SQL 走 stdin，避免 PowerShell → ssh → bash → mysql 四层引号互相吃；
    # 有 stdin 时 ssh 不能带 -n（-n 会把 stdin 指到 /dev/null，SQL 就传不进去了）
    return (($query | ssh $SshHost "docker exec -i mysql mysql -uxf -p123456 itxinfei_callcenter_asterisk -N") -join "`n").Trim()
}

function Asterisk([string]$cmd) { return (ssh -n $SshHost "docker exec asterisk asterisk -rx '$cmd'" 2>&1) -join "`n" }

# ------------------------------------------------------------ 0. 前置
Step "0. 登录与前置校验"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Info "登录成功"

$match = Api "GET" "/itxinfei-callcenter-aster/route/match?number=$Did" -AllowFail
if (-not $match) { throw "号码 $Did 没有匹配到任何号码路由，先确认路由已建（route_type=4 指向技能组）" }
Info "号码路由：$($match.name) routeType=$($match.routeType) routeValue=$($match.routeValue)"

# 技能组配置决定"NoSeat"场景的预期：配了全忙转溢出，客户排队到点会被转走；没配就直接挂断
$OverflowOn = $false
$QueueTimeoutSec = 60
if ("$($match.routeType)" -eq "4") {
    $skillCfg = Api "GET" "/itxinfei-callcenter-aster/skill/$($match.routeValue)" -AllowFail
    if ($skillCfg) {
        $OverflowOn = "$($skillCfg.fullBusyType)" -eq "1"
        if ($skillCfg.timeOut) { $QueueTimeoutSec = [int]$skillCfg.timeOut }
        Info "技能组：fullBusyType=$($skillCfg.fullBusyType) overflowType=$($skillCfg.overflowType) overflowValue=$($skillCfg.overflowValue) 排队上限=$QueueTimeoutSec 秒"
    }
}

# ------------------------------------------------------------ 1. 坐席准备
Step "1. 坐席准备"
if ($NoSeat) {
    # 只 pause 队列成员挡不住：后台 SeatQueueAvailability 扫描会把成员状态按坐席在线情况同步回来。
    # 先做业务签出（状态 OFFILINE），扫描会把成员保持 paused，测试期间才真的没人接
    $seatPage = Api "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=50"
    $seatId = ($seatPage.list | Where-Object { "$($_.extension)" -eq $SeatExtension } | Select-Object -First 1).id
    if (-not $seatId) { throw "没查到分机 $SeatExtension 对应的坐席 id" }
    $script:noSeatSeatId = $seatId
    Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$seatId/check-out" | Out-Null
    Info "已把坐席 $SeatExtension 签出（id=$seatId），队列派单随之暂停"
    Asterisk "queue pause member PJSIP/$SeatExtension queue $QueueName" | Out-Null
    Start-Sleep 3
    $members = Asterisk "queue show $QueueName"
    if ($members -notmatch "paused") { throw "坐席 $SeatExtension 暂停失败，队列状态：$members" }
    Info "已把坐席 $SeatExtension 置为暂停，客户将无人接听"
} else {
    Asterisk "queue unpause member PJSIP/$SeatExtension queue $QueueName" | Out-Null
    $members = Asterisk "queue show $QueueName"
    Info "坐席 $SeatExtension 保持在线"
}
if ($members -match "PJSIP/$SeatExtension") { Info "队列成员存在：$QueueName" } else { throw "队列 $QueueName 里没有成员 PJSIP/$SeatExtension" }

# ------------------------------------------------------------ 2. 生成场景并上传
Step "2. 生成模拟来电场景"
$waitBye = if ($NoSeat) { 90 } else { 30 }
# 两个模式场景不同：
#   坐席在线 → 接通后自己保持 TalkSeconds 再挂（模拟客户聊完挂机）
#   无人接听 → 一直等到系统挂断（Queue 超时后 Asterisk 挂客户）
if ($NoSeat) {
    $tail = @"
  <recv request="BYE" timeout="$($waitBye * 1000)" />
  <send>
    <![CDATA[
      SIP/2.0 200 OK
      [last_Via:]
      [last_From:]
      [last_To:]
      [last_Call-ID:]
      [last_CSeq:]
      Contact: <sip:[local_ip]:[local_port]>
      Content-Length: 0

    ]]>
  </send>
"@
} else {
    $tail = @"
  <pause milliseconds="$($TalkSeconds * 1000)" />
  <send retrans="500">
    <![CDATA[
      BYE sip:$Did@$SippHost`:$SippPort SIP/2.0
      Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
      From: <sip:$Caller@$SippHost>;tag=[call_number]
      To: <sip:$Did@$SippHost`:$SippPort>[peer_tag_param]
      Call-ID: [call_id]
      CSeq: 2 BYE
      Contact: <sip:$Caller@[local_ip]:[local_port]>
      Max-Forwards: 70
      Content-Length: 0

    ]]>
  </send>
  <recv response="200" timeout="5000" />
"@
}
$scenario = @"
<?xml version="1.0" encoding="ISO-8859-1" ?>
<!DOCTYPE scenario SYSTEM "sipp.dtd">
<scenario name="queue-inbound">
  <send retrans="500">
    <![CDATA[
      INVITE sip:$Did@$SippHost`:$SippPort SIP/2.0
      Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
      From: <sip:$Caller@$SippHost>;tag=[call_number]
      To: <sip:$Did@$SippHost`:$SippPort>
      Call-ID: [call_id]
      CSeq: 1 INVITE
      Contact: <sip:$Caller@[local_ip]:[local_port]>
      Max-Forwards: 70
      Content-Type: application/sdp
      Content-Length: [len]

      v=0
      o=user1 53655765 2353687637 IN IP[local_ip_type] [local_ip]
      s=-
      c=IN IP[media_ip_type] [media_ip]
      t=0 0
      m=audio [media_port] RTP/AVP 0 8 101
      a=rtpmap:0 PCMU/8000
      a=rtpmap:8 PCMA/8000
      a=rtpmap:101 telephone-event/8000
      a=sendrecv
    ]]>
  </send>
  <recv response="100" optional="true" />
  <recv response="180" optional="true" />
  <recv response="183" optional="true" />
  <recv response="200" timeout="20000" />
  <send>
    <![CDATA[
      ACK sip:$Did@$SippHost`:$SippPort SIP/2.0
      Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
      From: <sip:$Caller@$SippHost>;tag=[call_number]
      To: <sip:$Did@$SippHost`:$SippPort>[peer_tag_param]
      Call-ID: [call_id]
      CSeq: 1 ACK
      Contact: <sip:$Caller@[local_ip]:[local_port]>
      Max-Forwards: 70
      Content-Length: 0

    ]]>
  </send>
$tail
</scenario>
"@
$localScenario = Join-Path $artifactDir "queue-$stamp.xml"
$scenario | Set-Content -Path $localScenario -Encoding utf8
$remoteScenario = "/tmp/queue-$stamp.xml"
scp $localScenario "${SshHost}:$remoteScenario" 2>&1 | Out-Null
Info "场景已上传：$remoteScenario（主叫 $Caller → 被叫 $Did）"

# ------------------------------------------------------------ 3. 发起来电
Step "3. 发起模拟来电"
# -rtp_echo：让 sipp 把收到的 RTP 回给交换机。不回 RTP 时 Asterisk 会按 rtp_timeout=60 秒
# 判定"对端没声音"，60 秒一到直接断开客户通道，排队场景根本等不到队列超时/溢出
$sippOut = (ssh -n $SshHost "cd /tmp && timeout $($waitBye + 30) sipp $SippHost`:$SippPort -sf $remoteScenario -i 127.0.0.1 -p $LocalPort -m 1 -l 1 -rtp_echo -timeout $($waitBye + 20)s 2>&1 | tail -40" 2>&1) -join "`n"
$sippOk = ($sippOut -match "Successful call") -and ($sippOut -match "Failed call\s+\|\s+0")
if ($sippOk) { Ok "模拟来电建立" "sipp 与交换机交互完成" } else { Bad "模拟来电建立" "sipp 未正常完成，见证据" }

# ------------------------------------------------------------ 4. 等话单落库
Step "4. 等话单落库（最多 40 秒）"
$cdr = $null
for ($i = 0; $i -lt 20; $i++) {
    Start-Sleep -Seconds 2
    $page = Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=10&phone=$Caller" -AllowFail
    $row = PageList $page | Where-Object { $_.phone -eq $Caller } | Select-Object -First 1
    if ($row) { $cdr = $row; break }
}
if ($cdr) {
    $detail = Api "GET" "/itxinfei-callcenter-aster/cdr/$($cdr.id)" -AllowFail
    if ($detail) { $cdr = $detail }
    Info "话单 id=$($cdr.id) extension=$($cdr.extension) hangupState=$($cdr.hangupState) context=$($cdr.context)"
} else {
    Info "40 秒内没查到主叫 $Caller 的话单"
}

# ------------------------------------------------------------ 5. 取 Asterisk CDR 交叉验证
Step "5. Asterisk CDR 交叉验证"
$callerEsc = $Caller -replace "'", ""
$cdrRow = Sql "select lastapp,lastdata,dstchannel,billsec,disposition,linkedid from cdr where src='$callerEsc' and dst='$Did' order by calldate desc limit 1"
Info "cdr(客户腿): $($cdrRow -replace "`t", ' | ')"
$cdrParts = $cdrRow -split "`t"
# 队列跑在独立的 Local 腿上：客户腿是 Dial Local/...@queue-leg，坐席腿才是 Queue。
# 坐席腿按本通的 linkedid 过滤，别用时间窗——上一通刚跑完时窗口会捞到别人的坐席腿
$linkedId = $cdrParts[5]
$linkedIdEsc = ("$linkedId" -replace "'", "")
$seatLegRow = ""
if ($linkedIdEsc) {
    $seatLegRow = Sql "select lastapp,dstchannel,billsec from cdr where linkedid='$linkedIdEsc' and dstchannel like '%PJSIP/$SeatExtension-%' order by calldate desc limit 1"
}
Info "cdr(坐席腿): $($seatLegRow -replace "`t", ' | ')"
$seatLegParts = $seatLegRow -split "`t"

# ------------------------------------------------------------ 6. 断言
Step "6. 断言"
if (-not $cdr) {
    Bad "话单落库" "呼入进队列的话单没落库（主叫 $Caller）"
} else {
    Ok "话单落库" "id=$($cdr.id) answer=$($cdr.answerTime) hangup=$($cdr.hangupTime)"
    if ("$($cdr.phone)" -eq $Caller) { Ok "号码记主叫" "phone=$($cdr.phone)" } else { Bad "号码记主叫" "实际 phone=$($cdr.phone)，期望 $Caller" }
    if ("$($cdr.context)" -eq $Did) { Ok "被叫落 context" "context=$($cdr.context)" } else { Bad "被叫落 context" "实际 context=$($cdr.context)，期望 $Did" }

    if ($cdrParts.Count -ge 5 -and $cdrParts[0] -eq "Dial" -and "$($cdrParts[1])" -like "*queue-leg*") {
        Ok "真走队列" "客户腿 Dial 到 Local/...@queue-leg，dstchannel=$($cdrParts[2])"
    } else {
        Bad "真走队列" "lastapp=$($cdrParts[0]) lastdata=$($cdrParts[1])（期望 Dial 到 Local/...@queue-leg）"
    }

    if ($NoSeat) {
        if ([string]::IsNullOrEmpty("$($cdr.extension)")) { Ok "无人接听无坐席" "extension 为空（符合预期）" } else { Bad "无人接听无坐席" "extension=$($cdr.extension)" }
        if ([string]::IsNullOrEmpty($seatLegRow)) { Ok "无接听方通道" "没有坐席腿（符合预期）" } else { Bad "无接听方通道" "坐席腿：$($seatLegRow -replace "`t", ' | ')" }
        $wait = [math]::Round((([datetime]$cdr.hangupTime) - ([datetime]$cdr.callTime)).TotalSeconds)
        if ($OverflowOn) {
            # 技能组配了"全忙转溢出"：客户排队到点应被转走（本次转 IVR），并随后续流程正常结束
            if ("$($cdr.hangupState)" -eq "1000") { Ok "溢出后正常结束" "hangup_state=1000（客户进了溢出目标）" } else { Bad "溢出后正常结束" "实际 hangup_state=$($cdr.hangupState)，期望 1000（走了溢出）" }
            if ($wait -gt $QueueTimeoutSec + 5) { Ok "排队超时后溢出" "全程 $wait 秒（排队上限 $QueueTimeoutSec 秒，之后转走）" } else { Bad "排队超时后溢出" "全程仅 $wait 秒，没等过排队上限 $QueueTimeoutSec 秒" }
        } else {
            if ("$($cdr.hangupState)" -eq "1002") { Ok "挂断状态记未接听" "hangup_state=1002" } else { Bad "挂断状态记未接听" "实际 hangup_state=$($cdr.hangupState)，期望 1002（未接听）" }
            if ($wait -ge 25) { Ok "客户排队后被挂断" "全程 $wait 秒" } else { Bad "客户排队后被挂断" "全程仅 $wait 秒" }
        }
    } else {
        if ("$($seatLegParts[0])" -eq "Queue") { Ok "坐席腿走队列" "lastapp=Queue，dstchannel=$($seatLegParts[1])" } else { Bad "坐席腿走队列" "lastapp=$($seatLegParts[0])（期望 Queue）" }
        if ("$($cdr.extension)" -eq $SeatExtension) { Ok "记接听坐席" "extension=$($cdr.extension)" } else { Bad "记接听坐席" "实际 extension=$($cdr.extension)，期望 $SeatExtension" }
        $seconds = [math]::Round((([datetime]$cdr.hangupTime) - ([datetime]$cdr.answerTime)).TotalSeconds)
        if ([math]::Abs($seconds - $TalkSeconds) -le 4) { Ok "通话时长≈$TalkSeconds 秒" "实际 $seconds 秒" } else { Bad "通话时长≈$TalkSeconds 秒" "实际 $seconds 秒" }
        if (-not [string]::IsNullOrEmpty("$($cdr.fileId)")) { Ok "有录音" "fileId=$($cdr.fileId)" } else { Bad "有录音" "file_id 为空" }
        if ("$($cdr.hangupState)" -eq "1000") { Ok "挂断状态记正常" "hangup_state=1000" } else { Bad "挂断状态记正常" "实际 hangup_state=$($cdr.hangupState)" }
    }
}

# ------------------------------------------------------------ 7. 收尾
Step "7. 收尾"
if ($NoSeat) {
    Asterisk "queue unpause member PJSIP/$SeatExtension queue $QueueName" | Out-Null
    if ($script:noSeatSeatId) {
        Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$($script:noSeatSeatId)/check-in?lineId=$LineId" -AllowFail | Out-Null
    }
    Info "坐席 $SeatExtension 已恢复签入在线"
}
if (-not $KeepArtifacts) {
    ssh -n $SshHost "rm -f $remoteScenario" 2>&1 | Out-Null
    Remove-Item $localScenario -ErrorAction SilentlyContinue
    Info "临时场景已删"
} else {
    Info "保留场景：$localScenario / ${SshHost}:$remoteScenario"
}

$evidence = @{
    stamp = $stamp; mode = $(if ($NoSeat) { "no-seat" } else { "seat-online" }); caller = $Caller; did = $Did
    cdrId = $cdr.id; extension = $cdr.extension; hangupState = $cdr.hangupState
    asteriskCdr = $cdrRow; pass = $script:pass; fail = $script:fail
}
$evidencePath = Join-Path $artifactDir "queue-$stamp.json"
$evidence | ConvertTo-Json -Depth 6 | Set-Content -Path $evidencePath -Encoding utf8

Write-Host "`n==================================================" -ForegroundColor Cyan
Write-Host "PASS=$($script:pass) FAIL=$($script:fail)  模式=$(if ($NoSeat) { 'no-seat' } else { 'seat-online' })"
Write-Host "       证据：$evidencePath" -ForegroundColor Gray
if ($script:fail -gt 0) { exit 1 }
