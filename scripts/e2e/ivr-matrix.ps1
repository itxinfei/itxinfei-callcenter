# IVR 按键导航回归 —— 无真实线路时，用可编程主叫把"播提示音→收按键→按分支走"这条链路整条打透
#
# 链路：ivr_keypad.py（自造 RTP + RFC4733 按键）→ Asterisk → call.agi?type=1 → 号码路由(route_type=6)
#       → IVR 流程 start → received(收号) → condition(按键判断) → transfer(转技能组/转人工) / hangup
#
# 为什么要自定义 UAC：
#   IVR 收号靠 AudioSocket 的 0x03 DTMF 帧（Asterisk 22.4+ 才转发 DTMF），sipp 只能造 SIP 报文、
#   造不出 RTP 里的 telephone-event，所以按键只能由自己控制 RTP 的主叫发。
#
# 四个场景：
#   1 按 1        → 走 transfer 分支，转技能组，坐席接通，话单记转接与接听坐席
#   2 按无效键 2  → 走 ELSE 分支，挂机节点播完挂断，话单不记转接
#   3 完全不按键  → 收号超时 + 重播（默认 5 秒 × 3 轮）后按未收到处理，系统主动挂断
#   4 按结束符 *  → 立刻结束收号走 ELSE，不重播
#
# 前置：后端 boot（默认 9010）、Asterisk 在跑、88 上有 python3、ivr_keypad.py 已 scp 到 /tmp、
#      号码路由已指向按键导航流程（route_type=6）、坐席在线
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/ivr-matrix.ps1
#   pwsh -NoProfile -File scripts/e2e/ivr-matrix.ps1 -SkipTimeoutCase     # 跳过"不按键"那个 20 秒场景
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$SshHost = "itxinfei@192.168.20.88",
    [string]$Did = "027666666",
    [string]$Caller = "",
    [string]$SeatExtension = "3001",
    [string]$LineId = "trunk_118189577949000162",
    # 收号单轮等待时长（秒），要和后端默认 5 秒对齐，场景 3 的时长断言靠它算
    [int]$DigitWaitSeconds = 5,
    [int]$DigitRetries = 2,
    # 单轮提示音时长（秒）。提示音走本地录音或 TTS 时要占时间，超时场景的总时长 = 轮数 ×(提示音 + 收号等待)
    [int]$PromptSeconds = 5,
    [switch]$SkipTimeoutCase,
    [switch]$KeepArtifacts
)
$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
if (-not $Caller) { $Caller = "139" + (Get-Random -Minimum 10000000 -Maximum 99999999) }
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-ivr"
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

function SqlAsterisk([string]$query) {
    # SQL 走 stdin，避开 PowerShell → ssh → bash → mysql 四层引号；有 stdin 时 ssh 不能带 -n
    return (($query | ssh $SshHost "docker exec -i mysql mysql -uxf -p123456 itxinfei_callcenter_asterisk -N") -join "`n").Trim()
}

function DialIvr([string]$extraArg) {
    $cmd = "cd /tmp && timeout 80 python3 ivr_keypad.py --did $Did --caller $Caller $extraArg"
    return ((ssh -n $SshHost $cmd 2>&1) -join "`n")
}

# 话单是 AGI 收尾时异步写的：呼刚开始就有一条记录，但 hangupState/时长要等收尾（回捞最长 30 秒）才补齐。
# 所以这里先锁定"本轮那一通"，再等它收尾，别把半截记录拿去断言。
# 注意：接口里 callTime/answerTime 是 UTC（带 Z），createTime 才是本地时间，按本地时间比才不错位
function WaitCall([datetime]$since) {
    $target = $null
    for ($i = 0; $i -lt 24; $i++) {
        $rows = PageList (Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=20&phone=$Caller" -AllowFail)
        if (-not $target) {
            $target = $rows | Where-Object { $_.createTime -and ([datetime]$_.createTime) -ge $since } |
                Sort-Object { [datetime]$_.createTime } | Select-Object -First 1
        }
        if ($target) {
            $fresh = $rows | Where-Object { "$($_.id)" -eq "$($target.id)" } | Select-Object -First 1
            if ($fresh) { $target = $fresh }
            if (-not [string]::IsNullOrEmpty("$($target.hangupState)")) { return $target }
        }
        Start-Sleep 5
    }
    return $target
}

function TalkSeconds($call) {
    if (-not $call.answerTime -or -not $call.hangupTime) { return -1 }
    return [math]::Round((([datetime]$call.hangupTime) - ([datetime]$call.answerTime)).TotalSeconds)
}

# 取这通电话的客户腿 CDR（排队/转接时腿多，用 linkedid 对齐；查不到 linkedid 就退回时间窗）
function CdrCustomerLeg($call) {
    for ($i = 0; $i -lt 8; $i++) {
        $linked = "$($call.linkedId)"
        if ($linked) {
            $row = SqlAsterisk "select concat_ws('|', lastapp, lastdata, dstchannel, billsec, disposition) from cdr where linkedid='$linked' and channel not like 'Local/%' order by uniqueid limit 1;"
        } else {
            $from = ([datetime]$call.callTime).ToString("yyyy-MM-dd HH:mm:ss")
            $to = ([datetime]$call.callTime).AddSeconds(90).ToString("yyyy-MM-dd HH:mm:ss")
            $row = SqlAsterisk "select concat_ws('|', lastapp, lastdata, dstchannel, billsec, disposition) from cdr where start between '$from' and '$to' and channel not like 'Local/%' order by uniqueid limit 1;"
        }
        if ($row) { return $row }
        Start-Sleep 5
    }
    return ""
}

# ------------------------------------------------------------ 0. 前置
Step "0. 登录与前置校验"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Info "登录成功"

$match = Api "GET" "/itxinfei-callcenter-aster/route/match?number=$Did" -AllowFail
if (-not $match) { throw "号码 $Did 没匹配到号码路由，先确认 route_type=6 已指向按键导航流程" }
Info "号码路由：$($match.name) routeType=$($match.routeType) routeValue=$($match.routeValue)"
if ("$($match.routeType)" -ne "6") { throw "号码 $Did 的路由目标不是 IVR（routeType=$($match.routeType)），本脚本需要 route_type=6" }

$seatPage = PageList (Api "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=100")
$seat = $seatPage | Where-Object { "$($_.extension)" -eq $SeatExtension } | Select-Object -First 1
if (-not $seat) { throw "没查到分机 $SeatExtension 对应的坐席" }
$script:seatId = $seat.id

# 前置就绪（fixture，不是断言）：转人工要接得通，坐席必须是"空闲 + 队列成员未暂停"。
# 上一套件（队列/坐席呼出等）通话结束会把坐席置话后处理、队列成员置暂停——这是产品的正常行为
# （ACW 期间不派单），但不准备好就必然接不通，所以这里显式置空闲并校验，而不是靠等环境自己恢复。
function EnsureSeatReady {
    $s = Api "GET" "/itxinfei-callcenter-aster/seat/$($script:seatId)"
    if ("$($s.status)" -eq "0") {
        Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$($script:seatId)/check-in?lineId=$LineId" | Out-Null
        $s = Api "GET" "/itxinfei-callcenter-aster/seat/$($script:seatId)"
        Info "坐席 $SeatExtension 原本签出，已签入（线路 $LineId）"
    }
    if ("$($s.status)" -ne "1") {
        Api "POST" "/itxinfei-callcenter-aster/seat/$($script:seatId)/status?status=1" | Out-Null
        $s = Api "GET" "/itxinfei-callcenter-aster/seat/$($script:seatId)"
        Info "坐席 $SeatExtension 状态 $($s.status) 已置为空闲（否则队列不派单）"
    }
    if ("$($s.status)" -eq "2") { throw "坐席 $SeatExtension 正在通话中，无法准备成可接听状态" }
    $paused = SqlAsterisk "SELECT paused FROM queue_members WHERE interface='PJSIP/$SeatExtension' LIMIT 1"
    if ($paused -ne "0") { throw "坐席 $SeatExtension 的队列成员仍为暂停（paused=$paused），转人工接不通；先确认坐席状态同步是否生效" }
    Info "前置就绪：坐席 $SeatExtension status=$($s.status)，队列成员未暂停"
}
EnsureSeatReady

$script:evidence = [ordered]@{ stamp = $stamp; caller = $Caller; did = $Did; cases = @() }

# ------------------------------------------------------------ 1. 按 1 → 转人工
Step "1. 场景一：按 1 转人工"
$since = Get-Date
Info "发起呼叫，第 6 秒按 1"
$null = DialIvr "--digit 1 --digit-at 6 --hold 15"
$call = WaitCall $since
if (-not $call) { throw "场景一：等不到话单" }
Info "话单 id=$($call.id) extension=$($call.extension) isTransfer=$($call.isTransfer) hangupState=$($call.hangupState)"

if ("$($call.isTransfer)" -eq "True" -or "$($call.isTransfer)" -eq "1" -or "$($call.isTransfer)" -eq "true") {
    Ok "按 1 记转人工" "isTransfer=$($call.isTransfer)"
} else {
    Bad "按 1 记转人工" "实际 isTransfer=$($call.isTransfer)"
}
if ("$($call.extension)" -eq $SeatExtension) { Ok "记接听坐席" "extension=$($call.extension)" } else { Bad "记接听坐席" "实际 extension=$($call.extension)，期望 $SeatExtension" }
if ("$($call.hangupState)" -eq "1000") { Ok "正常挂断" "hangupState=$($call.hangupState)" } else { Bad "正常挂断" "实际 hangupState=$($call.hangupState)" }
$talk = TalkSeconds $call
if ($talk -ge 12 -and $talk -le 25) { Ok "通话时长≈15 秒" "实际 $talk 秒" } else { Bad "通话时长≈15 秒" "实际 $talk 秒" }

$cdrRow = (CdrCustomerLeg $call)
Info "客户腿 CDR：$cdrRow"
if ($cdrRow -like "Queue|*") { Ok "客户腿走队列" "$cdrRow" } else { Bad "客户腿走队列" "$cdrRow" }
if ($cdrRow -like "*PJSIP/$SeatExtension*") { Ok "队列接起坐席" "$cdrRow" } else { Bad "队列接起坐席" "$cdrRow" }

$script:evidence.cases += [ordered]@{ case = "digit-1-transfer"; callId = $call.id; extension = "$($call.extension)"; isTransfer = "$($call.isTransfer)"; hangupState = "$($call.hangupState)"; talk = $talk; cdr = $cdrRow }

# ------------------------------------------------------------ 2. 按无效键 2 → 挂机
Step "2. 场景二：按无效键 2 走挂机分支"
$since = Get-Date
$null = DialIvr "--digit 2 --digit-at 6 --hold 12"
$call = WaitCall $since
if (-not $call) { throw "场景二：等不到话单" }
Info "话单 id=$($call.id) extension=$($call.extension) isTransfer=$($call.isTransfer) hangupState=$($call.hangupState)"
if ("$($call.isTransfer)" -eq "False" -or "$($call.isTransfer)" -eq "0" -or "$($call.isTransfer)" -eq "false") {
    Ok "无效键不记转人工" "isTransfer=$($call.isTransfer)"
} else {
    Bad "无效键不记转人工" "实际 isTransfer=$($call.isTransfer)"
}
if ([string]::IsNullOrEmpty("$($call.extension)")) { Ok "无效键无接听坐席" "extension 为空" } else { Bad "无效键无接听坐席" "实际 extension=$($call.extension)" }
if ("$($call.hangupState)" -eq "1000") { Ok "正常挂断" "hangupState=$($call.hangupState)" } else { Bad "正常挂断" "实际 hangupState=$($call.hangupState)" }
$talk = TalkSeconds $call
# 按键那一刻挂机节点直接挂断，通话时长约等于按键延迟
if ($talk -ge 4 -and $talk -le 12) { Ok "按键后立即挂断" "通话 $talk 秒" } else { Bad "按键后立即挂断" "通话 $talk 秒（期望 4~12）" }
$script:evidence.cases += [ordered]@{ case = "digit-2-hangup"; callId = $call.id; extension = "$($call.extension)"; isTransfer = "$($call.isTransfer)"; talk = $talk }

# ------------------------------------------------------------ 3. 不按键 → 超时重播后系统挂断
if (-not $SkipTimeoutCase) {
    Step "3. 场景三：不按键，收号超时重播后系统挂断"
    $since = Get-Date
    $rounds = $DigitRetries + 1
    # 每轮 = 播提示音 + 等按键；留 12 秒余量等系统挂断与话单收尾，别让 UAC 的保活时长反过来把通话掐了
    $holdSeconds = ($DigitWaitSeconds + $PromptSeconds) * $rounds + 12
    Info "发起呼叫，全程不按键，保持 $holdSeconds 秒（够走完 $rounds 轮收号：每轮 $PromptSeconds 秒提示音 + $DigitWaitSeconds 秒等按键）"
    $null = DialIvr "--no-digit --hold $holdSeconds"
    $call = WaitCall $since
    if (-not $call) { throw "场景三：等不到话单" }
    Info "话单 id=$($call.id) extension=$($call.extension) isTransfer=$($call.isTransfer) hangupState=$($call.hangupState)"
    $talk = TalkSeconds $call
    $expectMin = (($DigitWaitSeconds + $PromptSeconds) * $rounds) - 6
    $expectMax = (($DigitWaitSeconds + $PromptSeconds) * $rounds) + 12
    if ($talk -ge $expectMin -and $talk -le $expectMax) {
        Ok "收号超时后系统主动挂断" "通话 $talk 秒（$rounds 轮 ×（$PromptSeconds 秒提示音 + $DigitWaitSeconds 秒等按键））"
    } else {
        Bad "收号超时后系统主动挂断" "通话 $talk 秒，期望 $expectMin~$expectMax（说明收号还在无限等，或者收尾挂断时机不对）"
    }
    if ("$($call.hangupState)" -eq "1000") { Ok "正常挂断" "hangupState=$($call.hangupState)" } else { Bad "正常挂断" "实际 hangupState=$($call.hangupState)" }
    if ([string]::IsNullOrEmpty("$($call.extension)")) { Ok "没接坐席" "extension 为空" } else { Bad "没接坐席" "实际 extension=$($call.extension)" }
    $script:evidence.cases += [ordered]@{ case = "no-digit-timeout"; callId = $call.id; extension = "$($call.extension)"; talk = $talk }
}

# ------------------------------------------------------------ 4. 按结束符 * → 立即结束收号
Step "4. 场景四：按结束符 * 立即结束收号"
$since = Get-Date
$null = DialIvr "--digit '*' --digit-at 6 --hold 12"
$call = WaitCall $since
if (-not $call) { throw "场景四：等不到话单" }
Info "话单 id=$($call.id) extension=$($call.extension) isTransfer=$($call.isTransfer)"
$talk = TalkSeconds $call
if ($talk -ge 4 -and $talk -le 12) { Ok "结束符立即走下一节点" "通话 $talk 秒（不重播）" } else { Bad "结束符立即走下一节点" "通话 $talk 秒（期望 4~12，超过说明按 * 也被当超时重播了）" }
if ([string]::IsNullOrEmpty("$($call.extension)")) { Ok "结束符不接坐席" "extension 为空" } else { Bad "结束符不接坐席" "实际 extension=$($call.extension)" }
$script:evidence.cases += [ordered]@{ case = "star-end"; callId = $call.id; extension = "$($call.extension)"; talk = $talk }

# ------------------------------------------------------------ 5. 收尾
Step "5. 收尾"
$script:evidence.pass = $script:pass
$script:evidence.fail = $script:fail
$evidencePath = Join-Path $artifactDir "ivr-$stamp.json"
$script:evidence | ConvertTo-Json -Depth 6 | Set-Content -Path $evidencePath -Encoding utf8

Write-Host "`n==================================================" -ForegroundColor Cyan
Write-Host "PASS=$($script:pass) FAIL=$($script:fail)  DID=$Did"
Write-Host "       证据：$evidencePath" -ForegroundColor Gray
if ($script:fail -gt 0) { exit 1 }
