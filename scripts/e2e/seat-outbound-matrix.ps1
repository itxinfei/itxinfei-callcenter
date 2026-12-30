# 坐席呼出（软电话直拨外线）回归 —— 没有真话机也能验
#
# 原理：88 上用 baresip 冒充坐席 3001 注册到 Asterisk，通过它的 ctrl_tcp 接口让坐席拨号，
# 通话走 from-internal → outbound-dialer → callout.agi，平台按坐席签入时选的线路拨出去。
# 被叫用 UAS 矩阵仿真线路（127.0.0.4:5091），号码后两位决定结局：01 接听 15 秒、03 只振铃 40 秒。
#
# 断言口径（这几处都踩过坑）：
#   - 话单 type=OUT、out_type=21（分机直拨呼出），phone=被叫、extension=坐席分机
#   - 接通：hangup_state=1000 且 answer_time 非空，时长≈保持秒数，有录音
#   - 未接通：hangup_state≠1000、answer_time 为空
#
# 前置：后端 boot（9010）、Asterisk、88 上 baresip 注册 3001（config 需含 menu.so 与 ctrl_tcp.so）
#       坐席已签入并指定线路：POST /seat/workbench/{id}/check-in?lineId=trunk_118189577949000162
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/seat-outbound-matrix.ps1
#   pwsh -NoProfile -File scripts/e2e/seat-outbound-matrix.ps1 -SeatId 115000465890000105 -TalkSeconds 6
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$SshHost = "itxinfei@192.168.20.88",
    [string]$SeatId = "115000465890000105",
    [string]$SeatExtension = "3001",
    [string]$LineId = "trunk_118189577949000162",
    [string]$AnsweredCallee = "13900000001",
    [string]$UnansweredCallee = "13900000003",
    [int]$TalkSeconds = 6,
    [switch]$SkipCheckIn
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-seat-outbound"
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

function Api([string]$method, [string]$path, [switch]$AllowFail) {
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $script:token" }
    $json = (Invoke-WebRequest -Uri "$BaseUrl$path" -Method $method -Headers $headers -SkipHttpErrorCheck).Content | ConvertFrom-Json
    if ($json.code -ne 200) { if ($AllowFail) { return $null }; throw "$method $path 失败: code=$($json.code) msg=$($json.message)" }
    return $json.data
}

function PageList($d) { if ($null -eq $d) { return @() }; if ($d.list) { return $d.list }; if ($d.records) { return $d.records }; return @() }

function RemoteSeatDial([string]$callee, [int]$talkSeconds) {
    $out = ssh -n $SshHost "python3 /tmp/itxinfei-seat-dial.py $callee $talkSeconds" 2>&1
    return ($out -join "`n")
}

function WaitCdr([string]$phone, [int]$seconds = 20) {
    for ($i = 0; $i -lt $seconds; $i++) {
        Start-Sleep -Seconds 2
        $page = Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=20&phone=$phone" -AllowFail
        $row = PageList $page | Where-Object { $_.phone -eq $phone } | Select-Object -First 1
        if ($row) { return $row }
    }
    return $null
}

# baresip 的 ctrl_tcp 是 netstring + JSON，纯文本命令会报 missing json entries
$dialScript = @'
import json, socket, sys, time

def ctrl(command, params="", timeout=3.0):
    payload = json.dumps({"command": command, "params": params, "token": "e2e"}).encode()
    sock = socket.create_connection(("127.0.0.1", 4444), timeout=5)
    sock.sendall(str(len(payload)).encode() + b":" + payload + b",")
    time.sleep(0.3)
    try:
        sock.settimeout(timeout)
        return sock.recv(8192).decode(errors="replace")
    except Exception as exc:
        return "no-response: %s" % exc
    finally:
        sock.close()

callee = sys.argv[1]
talk = int(sys.argv[2]) if len(sys.argv) > 2 else 10
print(ctrl("dial", callee))
time.sleep(talk)
print(ctrl("hangup", ""))
'@
$dialPath = Join-Path $artifactDir "itxinfei-seat-dial.py"
[IO.File]::WriteAllText($dialPath, $dialScript)
scp $dialPath "${SshHost}:/tmp/itxinfei-seat-dial.py" 2>&1 | Out-Null

# ------------------------------------------------------------ 0. 登录与坐席前置
Step "0. 登录与坐席前置"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Info "登录成功"

$seat = Api "GET" "/itxinfei-callcenter-aster/seat/$SeatId"
Info "坐席：$($seat.name) 分机=$($seat.extension) 状态=$($seat.status)"
if (-not $SkipCheckIn) {
    if ("$($seat.status)" -ne "1") {
        # 1=空闲；不在空闲就先签出再带线路签入，保证外呼走的是指定线路
        if ("$($seat.status)" -ne "0") { $null = Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-out" -AllowFail }
        $null = Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$SeatId/check-in?lineId=$LineId"
        Info "已签入并指定线路 $LineId"
    } else {
        Info "坐席已是空闲状态，沿用签入时选的线路"
    }
}

# ------------------------------------------------------------ 1. 接通分支
Step "1. 接通分支（被叫 $AnsweredCallee）"
$before = Get-Date
$dialOut = RemoteSeatDial $AnsweredCallee $TalkSeconds
# baresip 只回第一个报文，接通/挂断事件在后面的推送里读不到，这里只判"呼叫确实发起了"
if ($dialOut -match "no-response|command not found|missing json|Connection refused") {
    Bad "发起呼叫" "baresip 没有接受拨号指令，见证据"
} else {
    Ok "发起呼叫" "坐席已拨出 $AnsweredCallee"
}

$answered = WaitCdr $AnsweredCallee
if (-not $answered) {
    Bad "接通话单落库" "未查到被叫 $AnsweredCallee 的外呼话单"
} else {
    $detail = Api "GET" "/itxinfei-callcenter-aster/cdr/$($answered.id)" -AllowFail
    if ($detail) { $answered = $detail }
    Ok "接通话单落库" "id=$($answered.id)"
    if ("$($answered.outType)" -eq "21") { Ok "呼出方式=分机直拨" "outType=$($answered.outType)" } else { Bad "呼出方式=分机直拨" "实际 outType=$($answered.outType)" }
    if ("$($answered.extension)" -eq $SeatExtension) { Ok "记发起坐席" "extension=$($answered.extension)" } else { Bad "记发起坐席" "实际 extension=$($answered.extension)" }
    if ("$($answered.phone)" -eq $AnsweredCallee) { Ok "记被叫号码" "phone=$($answered.phone)" } else { Bad "记被叫号码" "实际 phone=$($answered.phone)" }
    if ("$($answered.hangupState)" -eq "1000") { Ok "挂断状态=正常接通" "hangupState=$($answered.hangupState)" } else { Bad "挂断状态=正常接通" "实际 hangupState=$($answered.hangupState)" }
    if (-not [string]::IsNullOrEmpty("$($answered.answerTime)")) {
        Ok "有接听时间" "answer=$($answered.answerTime)"
        $seconds = [math]::Round(([datetime]$answered.hangupTime - [datetime]$answered.answerTime).TotalSeconds)
        if ([math]::Abs($seconds - $TalkSeconds) -le 4) { Ok "通话时长≈$TalkSeconds 秒" "实际 $seconds 秒" } else { Bad "通话时长≈$TalkSeconds 秒" "实际 $seconds 秒" }
    } else { Bad "有接听时间" "answer_time 为空（接通却没记时间）" }
    if (-not [string]::IsNullOrEmpty("$($answered.fileId)")) { Ok "有录音" "fileId=$($answered.fileId)" } else { Bad "有录音" "file_id 为空" }
}

# ------------------------------------------------------------ 2. 未接通分支
Step "2. 未接通分支（被叫 $UnansweredCallee，UAS 只振铃）"
$dialOut2 = RemoteSeatDial $UnansweredCallee 5
$unanswered = WaitCdr $UnansweredCallee
if (-not $unanswered) {
    Bad "未接通话单落库" "未查到被叫 $UnansweredCallee 的外呼话单"
} else {
    $detail = Api "GET" "/itxinfei-callcenter-aster/cdr/$($unanswered.id)" -AllowFail
    if ($detail) { $unanswered = $detail }
    Ok "未接通话单落库" "id=$($unanswered.id)"
    if ("$($unanswered.hangupState)" -ne "1000") { Ok "未接通状态" "hangupState=$($unanswered.hangupState)" } else { Bad "未接通状态" "被记成了正常接通" }
    if ([string]::IsNullOrEmpty("$($unanswered.answerTime)")) { Ok "无接听时间" "answer_time 为空（符合预期）" } else { Bad "无接听时间" "answer_time=$($unanswered.answerTime)" }
    if ("$($unanswered.extension)" -eq $SeatExtension) { Ok "未接通也记坐席" "extension=$($unanswered.extension)" } else { Bad "未接通也记坐席" "实际 extension=$($unanswered.extension)" }
}

# ------------------------------------------------------------ 3. 证据
$evidence = @{
    stamp = $stamp; seat = $SeatId; extension = $SeatExtension; line = $LineId
    answeredCdr = $answered.id; answeredState = $answered.hangupState; answeredTime = $answered.answerTime
    unansweredCdr = $unanswered.id; unansweredState = $unanswered.hangupState
    pass = $script:pass; fail = $script:fail
}
$evidencePath = Join-Path $artifactDir "seat-outbound-$stamp.json"
$evidence | ConvertTo-Json -Depth 6 | Set-Content -Path $evidencePath -Encoding utf8

Write-Host "`n==================================================" -ForegroundColor Cyan
Write-Host "PASS=$($script:pass) FAIL=$($script:fail)"
Write-Host "       证据：$evidencePath" -ForegroundColor Gray
if ($script:fail -gt 0) { exit 1 }
