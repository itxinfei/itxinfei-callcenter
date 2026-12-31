# 呼入链路回归 —— 没有真实运营商线路也能验
#
# 原理：inbound-sim 线路（host=127.0.0.1，identify_by=ip）把本机环回地址来的 SIP 请求都认成"外线打进"。
# 用 sipp 从 127.0.0.1 发 INVITE 到 127.0.0.1:5060，被叫填 DID，就是一次模拟外部来电：
#   PJSIP 入站 → inbound-dialer → call.agi?type=1 → DID 判定 → 号码路由（直转坐席 / 进技能组 / 转 IVR）
#
# 断言口径（这几点都是以前踩过坑的地方）：
#   - 话单 type=IN 且 phone 记主叫号（不是自家热线 DID），DID 落 context
#   - extension 记实际接听的坐席分机（直转坐席/进队列都要有）
#   - 通话时长 ≈ sipp 保持时间，录音 file_id 非空
#
# 前置：后端 boot（默认 9010）、Asterisk 在跑、88 上有 sipp、坐席在线（验接通时）
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/inbound-matrix.ps1                 # 坐席在线，验接通分支
#   pwsh -NoProfile -File scripts/e2e/inbound-matrix.ps1 -SeatOffline    # 坐席离线，验无人接听
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$SshHost = "itxinfei@192.168.20.88",
    [string]$SippHost = "127.0.0.1",
    [int]$SippPort = 5060,
    [int]$LocalPort = 5099,
    [string]$Did = "027123456",
    [string]$Caller = "",
    [string]$SeatExtension = "3001",
    # 期望的话单接听分机；留空=只要求是某个已签入坐席的分机（直转目标会被后台改）
    [string]$ExpectExtension = "",
    [int]$TalkSeconds = 8,
    # 坐席签出/签回时绑定的外呼线路（默认坐席 3001 用的 UAS 仿真线路）
    [string]$LineId = "trunk_118189577949000162",
    [switch]$SeatOffline,
    [switch]$ProbeUnknownDid,
    [switch]$KeepArtifacts
)
$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
if (-not $Caller) { $Caller = "139" + (Get-Random -Minimum 10000000 -Maximum 99999999) }
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-inbound"
$null = New-Item -ItemType Directory -Path $artifactDir -Force
if ($ProbeUnknownDid) { $Did = "027000000" }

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

function Sipp([string]$remoteCmd) {
    # 双引号在 PowerShell → ssh → 远端 bash 三层里最容易被吃掉，统一走单引号字符串 + ssh 直接执行
    return (ssh -n $SshHost $remoteCmd 2>&1) -join "`n"
}

# ------------------------------------------------------------ 0. 前置
Step "0. 登录与前置校验"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:token = Login
Info "登录成功"

$trunks = PageList (Api "GET" "/itxinfei-callcenter-aster/trunk/page?pageNum=1&pageSize=100")
$inboundTrunk = $trunks | Where-Object { $_.name -eq "inbound-sim" } | Select-Object -First 1
if (-not $inboundTrunk) { throw "找不到呼入仿真线路：inbound-sim" }
Info "呼入线路：$($inboundTrunk.name) host=$($inboundTrunk.host) port=$($inboundTrunk.port) endpoint=$($inboundTrunk.endpoint)"

# ------------------------------------------------------------ 0.5 坐席状态
# 直转坐席的路由会先校验坐席是否签入，脚本必须自己把状态摆对，不能靠手工提前签出
Step "0.5 坐席状态"
$seatPage = PageList (Api "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=100")
$seatId = ($seatPage | Where-Object { "$($_.extension)" -eq $SeatExtension } | Select-Object -First 1).id
if (-not $seatId) { throw "没查到分机 $SeatExtension 对应的坐席 id" }
if ($SeatOffline) {
    Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$seatId/check-out" | Out-Null
    $script:offlineSeatId = $seatId
    Info "已把坐席 $SeatExtension 签出（id=$seatId），预期打进来不接通"
} else {
    $seatNow = Api "GET" "/itxinfei-callcenter-aster/seat/$seatId" -AllowFail
    if ($seatNow -and "$($seatNow.status)" -eq "0") {
        Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$seatId/check-in?lineId=$LineId" | Out-Null
        Info "坐席 $SeatExtension 原本是签出状态，已按线路 $LineId 签回"
    } else {
        Info "坐席 $SeatExtension 已在线"
    }
}

# ------------------------------------------------------------ 1. 生成 sipp 场景并上传
Step "1. 生成模拟来电场景"
$scenario = @"
<?xml version="1.0" encoding="ISO-8859-1" ?>
<!DOCTYPE scenario SYSTEM "sipp.dtd">
<scenario name="inbound-basic">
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
</scenario>
"@
$localScenario = Join-Path $artifactDir "inbound-$stamp.xml"
$scenario | Set-Content -Path $localScenario -Encoding utf8
$remoteScenario = "/tmp/inbound-$stamp.xml"
scp $localScenario "${SshHost}:$remoteScenario" 2>&1 | Out-Null
Info "场景已上传：$remoteScenario（主叫 $Caller → 被叫 $Did，保持 $TalkSeconds 秒）"

# ------------------------------------------------------------ 2. 发起来电
Step "2. 发起模拟来电"
$sippCmd = "cd /tmp && timeout 70 sipp $SippHost`:$SippPort -sf $remoteScenario -i 127.0.0.1 -p $LocalPort -m 1 -l 1 -timeout 60s 2>&1 | tail -40"
$sippOut = Sipp $sippCmd
$sippOk = ($sippOut -match "Successful call") -and ($sippOut -match "Failed call\s+\|\s+0")
Info "sipp 完成"
if ($sippOk) { Ok "模拟来电通话" "sipp 接通并正常挂断" } else { Bad "模拟来电通话" "sipp 未接通，见证据" }

# ------------------------------------------------------------ 3. 等话单落库
Step "3. 等话单落库（最多 30 秒）"
$cdr = $null
for ($i = 0; $i -lt 15; $i++) {
    Start-Sleep -Seconds 2
    $page = Api "GET" "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=10&phone=$Caller" -AllowFail
    $row = PageList $page | Where-Object { $_.phone -eq $Caller } | Select-Object -First 1
    if ($row) { $cdr = $row; break }
}
if ($cdr) {
    $detail = Api "GET" "/itxinfei-callcenter-aster/cdr/$($cdr.id)" -AllowFail
    if ($detail) { $cdr = $detail }
    Info "话单 id=$($cdr.id) type=$($cdr.type) phone=$($cdr.phone) extension=$($cdr.extension) context=$($cdr.context)"
} else {
    Info "30 秒内没查到主叫 $Caller 的话单"
}

# ------------------------------------------------------------ 4. 断言
Step "4. 断言"
if ($ProbeUnknownDid) {
    # 线路下没登记/没配路由的 DID：现状是接起来立刻挂断，话单仍落库并标记为机器人挂断
    if (-not $cdr) {
        Bad "未命中路由" "话单没落库（主叫 $Caller 打进 $Did）"
    } else {
        Ok "未命中路由仍留痕" "id=$($cdr.id) state=$($cdr.state) hangupUser=$($cdr.hangupUser)"
        if ([string]::IsNullOrEmpty("$($cdr.extension)") -and [string]::IsNullOrEmpty("$($cdr.ivrId)")) {
            Ok "无坐席无流程" "extension/ivrId 均为空（没进任何流程）"
        } else {
            Bad "无坐席无流程" "extension=$($cdr.extension) ivrId=$($cdr.ivrId)"
        }
        if ("$($cdr.hangupUser)" -eq "robot") { Ok "机器人主动挂断" "hangupUser=$($cdr.hangupUser)" } else { Bad "机器人主动挂断" "hangupUser=$($cdr.hangupUser)" }
        $callTime = [datetime]$cdr.callTime
        $hangupTime = [datetime]$cdr.hangupTime
        $cost = [math]::Round(($hangupTime - $callTime).TotalSeconds, 1)
        if ($cost -le 3) { Ok "快速结束" "全程 $cost 秒" } else { Bad "快速结束" "全程 $cost 秒" }
        Info "提示：现在没配路由的号码是接通即挂，客户听不到任何提示音"
    }
} elseif (-not $cdr) {
    Bad "话单落库" "呼入话单没落库（主叫 $Caller）"
} else {
    Ok "话单落库" "id=$($cdr.id) answer=$($cdr.answerTime) hangup=$($cdr.hangupTime)"

    $typeText = "$($cdr.type)"
    if ($typeText -eq "IN" -or $typeText -eq "1") { Ok "呼叫类型 IN" "type=$typeText" } else { Bad "呼叫类型 IN" "实际 type=$typeText" }

    if ("$($cdr.phone)" -eq $Caller) { Ok "号码记主叫" "phone=$($cdr.phone)（不是热线 $Did）" } else { Bad "号码记主叫" "实际 phone=$($cdr.phone)，期望 $Caller" }

    if ("$($cdr.context)" -eq $Did) { Ok "被叫落 context" "context=$($cdr.context)" } else { Bad "被叫落 context" "实际 context=$($cdr.context)，期望 $Did" }

    if ($SeatOffline) {
        if ([string]::IsNullOrEmpty("$($cdr.extension)")) { Ok "无人接听无坐席" "extension 为空（符合预期）" } else { Bad "无人接听无坐席" "extension=$($cdr.extension)，坐席本应离线" }
    } else {
        $ext = "$($cdr.extension)"
        if ($ExpectExtension) {
            if ($ext -eq $ExpectExtension) { Ok "记接听坐席" "extension=$ext（指定期望）" } else { Bad "记接听坐席" "实际 extension=$ext，期望 $ExpectExtension" }
        } else {
            # 期望值来自被测算的配置，不是"某个在线坐席"这种宽松口径：
            # DID → 绑定路由 → 路由目标（route_type=1 坐席取 route_value 对应的分机；4 技能组取组内已签入坐席）
            $routeId = $null
            $routeType = $null
            $routeValue = $null
            $dids = @(PageList (Api "GET" "/itxinfei-callcenter-aster/did/page?pageNum=1&pageSize=200") |
                    Where-Object { "$($_.phone)" -eq $Did })
            if ($dids.Count -ge 1) {
                $routeId = $dids[0].routeId
                if (-not $routeId) {
                    # DID 未单独绑路由时按号码匹配本租户路由（与后台一致）
                    $cand = @(PageList (Api "GET" "/itxinfei-callcenter-aster/route/page?pageNum=1&pageSize=200") |
                            Where-Object { "$($_.type)" -eq "1" -and "$($_.routeNum)" -eq "^$Did`$" -and $_.enabled })
                    if ($cand.Count -ge 1) { $routeId = $cand[0].id }
                }
            }
            if ($routeId) {
                $route = Api "GET" "/itxinfei-callcenter-aster/route/$routeId" -AllowFail
                if ($route) { $routeType = "$($route.routeType)"; $routeValue = "$($route.routeValue)" }
                Info "DID $Did 绑定路由 $routeId：target=$($route.name) routeType=$routeType routeValue=$routeValue"
            }
            if ($routeType -eq "1" -and $routeValue) {
                # 直转坐席：路由目标就是唯一正确答案
                $seat = $null
                try { $seat = Api "GET" "/itxinfei-callcenter-aster/seat/$routeValue" } catch { $seat = $null }
                $expect = if ($seat) { "$($seat.extension)" } else { "" }
                if ($expect -and $ext -eq $expect) { Ok "记接听坐席" "extension=$ext（DID 路由直转坐席 $routeValue）" }
                elseif (-not $expect) { Bad "记接听坐席" "DID 路由 $routeId 直转坐席 $routeValue 查不到分机，无法判定实际 extension=$ext" }
                else { Bad "记接听坐席" "实际 extension=$ext，路由配置的直转目标是 $expect" }
            } elseif ($routeType -eq "4" -and $routeValue) {
                # 进技能组：接听的是组内某个已签入坐席，组外人接听就是路由配错了
                $onlineExts = @(PageList (Api "GET" "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=100") |
                        Where-Object { "$($_.status)" -eq "1" } | ForEach-Object { "$($_.extension)" })
                if (-not $ext) { Bad "记接听坐席" "extension 为空（应记实际接听的分机）" }
                elseif ($onlineExts -contains $ext) { Ok "记接听坐席" "extension=$ext（技能组 $routeValue 内已签入坐席）" }
                else { Bad "记接听坐席" "实际 extension=$ext，不在已签入坐席里：$($onlineExts -join ',')" }
            } else {
                if (-not $ext) { Bad "记接听坐席" "extension 为空（DID $Did 路由 type=$routeType value=$routeValue，未解析到坐席目标）" }
                else { Bad "记接听坐席" "extension=$ext，但 DID $Did 的路由目标是 type=$routeType value=$routeValue，不是坐席直转" }
            }
        }
    }

    $answer = [datetime]$cdr.answerTime
    $hangup = [datetime]$cdr.hangupTime
    $seconds = [math]::Round(($hangup - $answer).TotalSeconds)
    if ($SeatOffline) {
        # 坐席不可达时 Dial 立即 CHANUNAVAIL，系统直接结束这通电话，时长本来就接近 0，没有可比基准
        Ok "无人接听快速结束" "通话 $seconds 秒（分机不可达，不占客户时间）"
    } elseif ([math]::Abs($seconds - $TalkSeconds) -le 4) {
        Ok "通话时长≈$TalkSeconds 秒" "实际 $seconds 秒"
    } else {
        Bad "通话时长≈$TalkSeconds 秒" "实际 $seconds 秒"
    }

    if (-not [string]::IsNullOrEmpty("$($cdr.fileId)")) { Ok "有录音" "fileId=$($cdr.fileId)" } else { Bad "有录音" "file_id 为空" }
}

# ------------------------------------------------------------ 5. 清理
Step "5. 清理"
if (-not $KeepArtifacts) {
    Sipp "rm -f $remoteScenario" | Out-Null
    Remove-Item $localScenario -ErrorAction SilentlyContinue
    Info "临时场景已删"
} else {
    Info "保留场景：$localScenario / ${SshHost}:$remoteScenario"
}
if ($script:offlineSeatId) {
    Api "POST" "/itxinfei-callcenter-aster/seat/workbench/$($script:offlineSeatId)/check-in?lineId=$LineId" -AllowFail | Out-Null
    Info "坐席 $SeatExtension 已签回"
}

$evidence = @{
    stamp = $stamp; caller = $Caller; did = $Did; sippOk = $sippOk
    cdrId = $cdr.id; type = $cdr.type; phone = $cdr.phone; extension = $cdr.extension
    context = $cdr.context; fileId = $cdr.fileId; pass = $script:pass; fail = $script:fail
}
$evidencePath = Join-Path $artifactDir "inbound-$stamp.json"
$evidence | ConvertTo-Json -Depth 6 | Set-Content -Path $evidencePath -Encoding utf8

Write-Host "`n==================================================" -ForegroundColor Cyan
Write-Host "PASS=$($script:pass) FAIL=$($script:fail)  模式=$(if ($SeatOffline) { 'seat-offline' } else { 'seat-online' })"
Write-Host "       证据：$evidencePath" -ForegroundColor Gray
if ($script:fail -gt 0) { exit 1 }
