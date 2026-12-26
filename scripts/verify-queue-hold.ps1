param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '' }),
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '' }),
    [string]$BootBase = "http://127.0.0.1:9010",
    # root 已于 2026-12-11 查库确认不存在，统一改用 admin（见 docs/19 §2.3）
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000",
    # 被测队列：默认租户物理队列名，需与 call_skill_group.queue_name 对应
    [string]$QueueName = "supporttest01",
    # 技能组 ID，留空则按 queue_name 反查
    [string]$GroupId = "",
    # 仿真中继上已配置的呼入号码（默认租户，路由按正则命中）
    [string]$SimDid = "027123456",
    [int]$Calls = 2,
    [int]$HoldSeconds = 30,
    # 是否要求「此刻排队」实时采集可用（--itxinfei-callcenter.monitor.queue-status.enabled=true）
    [switch]$ExpectLive = $true,
    # 跨租户拒绝场景：路由目标属于其他租户时，应明确拒绝且不进队列（原因码 CROSS_TENANT）
    [switch]$ExpectReject = $false
)

# 排队保持不放回归：sipp UAC 经 sim-carrier 发 INVITE → inbound-dialer → AGI 命中技能组路由
# → 队列成员均离线（paused/Unavailable）→ 呼叫留在队列 → 断言：
#   1) Asterisk 队列当前有 calls；2) call_queue_event 有 join 记录；
#   3) /monitor/wallboard 该队列 waiting >= 路数（需已开启 QueueStatus 采集开关）。
#
# 为什么改路由而不是新建：默认租户 DID 未配置会走 legacy 放行 + 路由正则匹配，
# 复用上已有的 027123456 路由，只把 route_type/route_value 临时改成技能组，
# 结束后按备份还原——不新增任何表记录，可逆、幂等。
$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_VM_PASSWORD', 'ITXINFEI_CALLCENTER_DB_PASSWORD', 'ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:checks = 0
$script:failures = 0
$script:backup = ""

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
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" $command 2>&1
    return ($output | Out-String).Trim()
}

function Invoke-MysqlScript([string]$sql, [string]$Database = "itxinfei_callcenter") {
    # 直接回原始输出：告警行以 [Warning] 开头，调用方按 ^\d 取数据行即可；
    # 不能在函数里按关键字过滤——Invoke-Ssh 返回的是单个多行字符串，命中关键字会把整块结果滤空
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sql; docker cp /tmp/q.sql mysql:/tmp/q.sql >/dev/null; docker exec -i mysql /usr/bin/mysql -uxf -p$DbPassword $Database < /tmp/q.sql"
}

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh >/dev/null; docker exec $Container sh /tmp/probe.sh"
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

function Wallboard([string]$token) {
    $headers = @{ "Authorization" = "itxinfei-callcenter $token" }
    $response = Invoke-WebRequest -Uri "$BootBase/itxinfei-callcenter-aster/monitor/wallboard" -Headers $headers -SkipHttpErrorCheck -TimeoutSec 20
    return ($response.Content | ConvertFrom-Json)
}

function Get-QueueRow([string]$token, [string]$queueName) {
    $board = Wallboard $token
    if ($board.code -ne 200) { return $null }
    return $board.data.queues | Where-Object { $_.queueName -eq $queueName } | Select-Object -First 1
}

try {
    # 1. 解析技能组（route_value 用技能组 ID），并推出 Asterisk 物理队列名
    # 物理名规则见 PhysicalNameResolver：默认租户保持逻辑名，其他租户加 t{tenantCode}_ 前缀
    if ([string]::IsNullOrWhiteSpace($GroupId)) {
        $raw = Invoke-MysqlScript "SELECT id,IFNULL(tenant_code,'') FROM call_skill_group WHERE queue_name='$QueueName' LIMIT 1"
        $line = ($raw -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 1)
        if (-not $line) { throw "技能组不存在：queue_name=$QueueName" }
        $cols = $line -split "`t"
        $GroupId = $cols[0].Trim()
        $groupTenant = $cols[1].Trim()
    } else {
        $tg = Invoke-MysqlScript "SELECT IFNULL(tenant_code,'') FROM call_skill_group WHERE id='$GroupId' LIMIT 1"
        $groupTenant = (($tg -split "`n" | Where-Object { $_ -match '\S' } | Select-Object -Last 1)).Trim()
    }
    $script:PhysicalQueue = if ($groupTenant -eq '000000' -or [string]::IsNullOrWhiteSpace($groupTenant)) { $QueueName } else { "t${groupTenant}_$QueueName" }
    Record "技能组解析（$QueueName）" $true "groupId=$GroupId, tenant=$groupTenant, physicalQueue=$script:PhysicalQueue"

    # 2. 前置：队列已在 Asterisk 且等待音乐类非空（避免「排队没声音」复现）
    $queueShow = Invoke-ContainerScript "asterisk -rx `"queue show $script:PhysicalQueue`" | head -2"
    Record "Asterisk 队列存在" ($queueShow -match [regex]::Escape($script:PhysicalQueue)) ($queueShow -replace "`n", ' | ')
    $moh = Invoke-MysqlScript "SELECT IFNULL(musiconhold,'') FROM queues WHERE name='$script:PhysicalQueue' LIMIT 1" "itxinfei_callcenter_asterisk"
    $mohValue = (($moh -split "`n" | Where-Object { $_ -match '\S' } | Select-Object -Last 1)).Trim()
    Record "队列等待音乐已下发" (-not [string]::IsNullOrWhiteSpace($mohValue)) "musiconhold=$mohValue"

    # 2b. 前置：队列要有「已注册且未暂停」的成员。无可用成员时 Asterisk 直接判空队列返回，
    # AGI 走 missed 分支立刻挂机，排队保持不放无从谈起——这是环境前置，不满足就明确 SKIP，不假通过。
    $memberText = Invoke-ContainerScript "asterisk -rx `"queue show $script:PhysicalQueue`" | grep -a '(PJSIP/'"
    $availableLines = @(($memberText -split "`n") | Where-Object { $_ -match '\(PJSIP/' -and $_ -notmatch 'Unavailable' -and $_ -notmatch 'paused' })
    $script:ready = $availableLines.Count -gt 0
    if ($script:ready) {
        Record "队列有可用成员" $true ("可用=" + $availableLines.Count + " / " + (($memberText -split "`n") | Where-Object { $_ -match '\(PJSIP/' }).Count)
    } else {
        Skip "排队保持不放" "队列无可用成员（全部 Unavailable/paused）：Asterisk 会直接判空队列挂断。请先注册一部软电话、签入坐席并保持空闲，再跑本脚本"
    }

    # 3. 备份并改路由为技能组（保持同一行 ID，call_did 绑定不断）
    $routeRaw = Invoke-MysqlScript "SELECT id,route_type,IFNULL(route_value,'') FROM call_route WHERE route_num='^$SimDid`$' AND type=1 ORDER BY level DESC LIMIT 1"
    $routeLine = ($routeRaw -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 1)
    if (-not $routeLine) { throw "路由不存在：^$SimDid`$" }
    $cols = $routeLine -split "`t"
    $routeId = $cols[0].Trim(); $script:backup = ($cols[1..2] -join '|')
    Invoke-MysqlScript "UPDATE call_route SET route_type=4, route_value='$GroupId', enabled=1 WHERE id=$routeId" | Out-Null
    $check = Invoke-MysqlScript "SELECT route_type,route_value FROM call_route WHERE id=$routeId"
    Record "路由已指向技能组" ($check -match "4\s*$GroupId") ($check -replace "`n", ' ')

    # 4. 登录 + 基线
    $script:token = Login
    Record "登录" $true "token 已获取"
    $eventBefore = Invoke-MysqlScript "SELECT COUNT(*) FROM call_queue_event WHERE queue_name='$script:PhysicalQueue' AND event_type='join'"
    $eventBefore = (($eventBefore -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -Last 1)).Trim()

    # 5. 发起 N 路呼入并保持（sipp 落盘后台执行，绕开 Windows→ssh 引号问题）
    if ($script:ready) {
    $pauseMs = $HoldSeconds * 1000
    $scenario = @"
<?xml version="1.0" encoding="UTF-8"?>
<scenario name="queue_hold_call">
  <send retrans="500">
    <![CDATA[INVITE sip:$SimDid@[remote_ip]:[remote_port] SIP/2.0
Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
From: "075588880000" <sip:075588880000@[local_ip]:[local_port]>
To: <sip:$SimDid@[remote_ip]:[remote_port]>
Call-ID: [call_id]
CSeq: 1 INVITE
Contact: <sip:075588880000@[local_ip]:[local_port]>
Content-Type: application/sdp
Content-Length: [len]

v=0
o=user 0 0 IN IP4 [local_ip]
s=itxinfei-callcenter queue hold sim
c=IN IP4 [local_ip]
t=0 0
m=audio [media_port] RTP/AVP 0 8 101
a=rtpmap:0 PCMU/8000
a=rtpmap:101 telephone-event/8000
]]>
  </send>
  <recv response="100" optional="true"/>
  <recv response="180" optional="true"/>
  <recv response="183" optional="true"/>
  <recv response="200" rtd="true"/>
  <send>
    <![CDATA[ACK sip:$SimDid@[remote_ip]:[remote_port] SIP/2.0
Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
From: "075588880000" <sip:075588880000@[local_ip]:[local_port]>
To: <sip:$SimDid@[remote_ip]:[remote_port]>[peer_tag_param]
Call-ID: [call_id]
CSeq: [cseq] ACK
Content-Length: 0
]]>
  </send>
  <pause milliseconds="$pauseMs"/>
  <send>
    <![CDATA[BYE sip:$SimDid@[remote_ip]:[remote_port] SIP/2.0
Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
From: "075588880000" <sip:075588880000@[local_ip]:[local_port]>
To: <sip:$SimDid@[remote_ip]:[remote_port]>[peer_tag_param]
Call-ID: [call_id]
CSeq: [cseq] BYE
Max-Forwards: 70
Content-Length: 0
]]>
  </send>
  <recv response="200"/>
</scenario>
"@
    $scenario = $scenario -replace "`r`n", "`n"
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scenario))
    Invoke-Ssh "echo $b64 | base64 -d > /tmp/queue_hold_uac.xml" | Out-Null
    $uac = @"
#!/bin/sh
cd /tmp
# -nostdin：后台运行时 stdin 会立刻 EOF，sipp 把它当成交互结束、pause 失效（实测 Failed call）；
# 必须显式忽略 stdin，呼入才能保持到 pause 毫秒数。
nohup sipp -sf /tmp/queue_hold_uac.xml 127.0.0.1:5060 -p 5062 -l $Calls -m $Calls -timeout 90 -nostdin -trace_msg -message_file /tmp/queue_hold_msgs.log >/tmp/queue_hold_uac.log 2>&1 </dev/null &
sleep 2
pgrep -x sipp | tail -1
"@
    $uac = $uac -replace "`r`n", "`n"
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($uac))
    $sippPid = Invoke-Ssh "echo $b64 | base64 -d > /tmp/uac_start.sh; sh /tmp/uac_start.sh"
    Record "模拟呼入已发起" ($sippPid.Trim() -match '^\d+$') "sipp pid=$sippPid, calls=$Calls, hold=${HoldSeconds}s"

    # 6. 结果断言：普通模式要求进队列；-ExpectReject 要求明确拒绝且不入队
    $seen = $false; $callsInQueue = ""
    for ($i = 0; $i -lt 8; $i++) {
        Start-Sleep -Seconds 5
        $show = Invoke-ContainerScript "asterisk -rx `"queue show $script:PhysicalQueue`" | head -1"
        if ($show -match 'has\s+(\d+)\s+call') { $callsInQueue = $Matches[1] }
        if ($callsInQueue -match '^[1-9]\d*$') { $seen = $true; break }
    }
    if ($ExpectReject) {
        Record "跨租户目标未入队" (-not $seen) "calls=$callsInQueue（应保持 0）"
    } else {
        Record "Asterisk 队列有排队" $seen "calls=$callsInQueue"
    }

    # 6b. 从 Asterisk 控制台抓 AGI 稳定原因码：拒绝模式必须明确报 CROSS_TENANT，不能静默挂断
    $agiResult = ""
    $agiLog = Invoke-Ssh "docker logs --tail 400 asterisk"
    $agiHits = @($agiLog -split "`n" | Where-Object { $_ -match 'ITXINFEI_CALLCENTER_ROUTE_RESULT' })
    if ($agiHits.Count -gt 0 -and $agiHits[-1] -match 'ITXINFEI_CALLCENTER_ROUTE_RESULT"\s+"([^"]+)"') {
        $agiResult = $Matches[1]
    }
    if ($ExpectReject) {
        Record "跨租户拒绝原因码" ($agiResult -match 'CROSS_TENANT') "ITXINFEI_CALLCENTER_ROUTE_RESULT=$agiResult"
    } else {
        Skip "AGI 路由原因码（参考）" "ITXINFEI_CALLCENTER_ROUTE_RESULT=$agiResult"
    }

    # 7. 「此刻排队」实时断言：仅普通模式有意义，拒绝模式根本不该进队列
    if ($ExpectReject) {
        Skip "大屏实时排队（waiting）" "跨租户拒绝场景不进队列"
    } else {
        $row = Get-QueueRow $script:token $script:PhysicalQueue
        if ($null -eq $row) {
            Record "大屏队列行" $false "wallboard 未返回队列 $script:PhysicalQueue"
        }
        elseif (-not $ExpectLive) {
            Skip "大屏实时排队（waiting）" "未指定 -ExpectLive，仅核对今日累计口径"
        }
        elseif ($null -eq $row.waiting) {
            Record "大屏实时排队（waiting）" $false ("collected=$($row.collected)；实时采集未开启。启用：启动参数 --itxinfei-callcenter.monitor.queue-status.enabled=true 或环境变量 ITXINFEI_CALLCENTER_MONITOR_QUEUESTATUS_ENABLED=true 后重启 itxinfei-callcenter-boot")
        }
        else {
            Record "大屏实时排队（waiting）" ([int]$row.waiting -ge $Calls) "waiting=$($row.waiting) >= $Calls"
        }
    }

    # 8. call_queue_event 必须有 join 增量（SLA/放弃率的原始数据）
    $eventAfter = Invoke-MysqlScript "SELECT COUNT(*) FROM call_queue_event WHERE queue_name='$script:PhysicalQueue' AND event_type='join'"
    $eventAfter = (($eventAfter -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -Last 1)).Trim()
    $joins = 0
    if ($eventAfter -match '^\d+$' -and $eventBefore -match '^\d+$') { $joins = [int]$eventAfter - [int]$eventBefore }
    if ($ExpectReject) {
        Record "队列进入事件未落库" ($joins -eq 0) "$eventBefore → $eventAfter（+$joins）"
    } else {
        Record "队列进入事件落库" ($joins -ge $Calls) "$eventBefore → $eventAfter（+$joins）"
    }

    # 9. 等 sipp 自然结束（保持时间到点自动 BYE）
    for ($i = 0; $i -lt [Math]::Ceiling($HoldSeconds / 5) + 6; $i++) {
        $alive = Invoke-Ssh "pgrep -x sipp >/dev/null && echo yes || echo no"
        if ($alive -notmatch 'yes') { break }
        Start-Sleep -Seconds 5
    }
    }
}
catch {
    Record "验收中断" $false $_.Exception.Message
}
finally {
    # 10. 清理：还原路由（按备份）、收 sipp、重载队列
    if ($script:backup -ne "" -and $routeId) {
        $parts = $script:backup -split '\|'
        Invoke-MysqlScript "UPDATE call_route SET route_type=$($parts[0]), route_value='$($parts[1])' WHERE id=$routeId" | Out-Null
        Record "路由已还原" $true "route $routeId → type=$($parts[0]) value=$($parts[1])"
    }
    Invoke-Ssh "pkill -f queue_hold_uac.xml || true" | Out-Null
    Invoke-ContainerScript "asterisk -rx `"queue reload all`"" | Out-Null
    Record "清理完成" $true "sipp 已结束，队列已重载"
}

if ($script:failures -gt 0) { exit 1 }
Write-Host "排队保持不放验收通过: $($script:checks) 项" -ForegroundColor Green
exit 0
