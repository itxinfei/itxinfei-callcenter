param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = $(if ($env:ITXINFEI_CALLCENTER_VM_PASSWORD) { $env:ITXINFEI_CALLCENTER_VM_PASSWORD } else { '123456' }),
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '123456' }),
    [int]$UasPort = 5080,
    # UAS 槽位（sipp -l）：脚本总把在线实例对齐到该值（不一致才重启）。注意该参数对 uas 场景不构成并发限制（-l 1 打 5 路仍全通），见 docs/54 §2
    [int]$UasLimit = 20,
    [int]$UacPort = 5062,
    [string]$SeatExtension = "3001",
    [string]$SimDid = "027123456",
    [switch]$Cleanup
)

# 呼入方向仿真准备：simcarrier 中继端点（identify 按 IP）+ 坐席直达路由 + sipp UAC 场景下发。
# 被叫坐席腿复用 prepare-call-control-sim.ps1 的 5080 UAS 与模拟联系人。
# 命令一律走 base64 脚本传输，绕开 Windows ssh 的嵌套引号剥除。
$ErrorActionPreference = "Stop"
$script:checks = 0
$script:failures = 0

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}

function Invoke-Ssh([string]$command) {
    $sshpass = (Get-Command sshpass.exe -ErrorAction SilentlyContinue).Source
    # ServerAlive 防远端 shell 被杀后 ssh 无限挂起（实测无此参数时整脚本卡死在 4 分钟超时）
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 -o ServerAliveInterval=5 -o ServerAliveCountMax=2 "$VmUser@$VmHost" $command 2>&1
    return ($output | Out-String).Trim()
}

function Invoke-MysqlScript([string]$sql, [string]$Database = "itxinfei_callcenter_asterisk") {
    # SQL 写文件重定向执行：backtick/保留字/引号全部无感（不走 shell 解析）
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sql; docker cp /tmp/q.sql mysql:/tmp/q.sql; docker exec -i mysql /usr/bin/mysql -uxf -p$DbPassword $Database < /tmp/q.sql"
}

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh; docker exec $Container sh /tmp/probe.sh"
}

try {
    if ($Cleanup) {
        $sql = "/usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter -N -B -e `"DELETE FROM call_route WHERE route_num='^027123456$'`" 2>/dev/null; /usr/bin/mysql -uxf -p$DbPassword itxinfei_callcenter_asterisk -N -B -e `"DELETE FROM ps_endpoint_id_ips WHERE id LIKE 'simcarrier%' OR endpoint LIKE 'sim-carrier%'; DELETE FROM ps_aors WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%'; DELETE FROM ps_endpoints WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%';`" 2>/dev/null"
        Invoke-MysqlScript $sql | Out-Null
        Invoke-ContainerScript "asterisk -rx `"pjsip reload`"" | Out-Null
        Record "清理 sim 路由与端点" $true "route ^027123456$ + simcarrier 已删除"
        exit 0
    }

    # 1. 被叫坐席腿：确保 5080 UAS 运行，且槽位数符合预期（若被 pkill 误杀则自动拉起）
    function Get-UasArgs {
        $out = Invoke-Ssh "for p in `$(pgrep -x sipp); do ps -o args= -p `$p; done"
        return ($out -split "`n") | Where-Object { $_ -match 'sipp' }
    }
    function Get-UasPid { return (Invoke-Ssh "pgrep -x sipp || true") -split "`n" | Where-Object { $_ -match '^\d+$' } }

    $uasPids = @(Get-UasPid)
    $curLimit = 0
    foreach ($line in Get-UasArgs) { if ($line -match '-l\s+(\d+)') { $curLimit = [int]$Matches[1]; break } }

    # 始终把在线 UAS 对齐到目标槽位（默认 20 也是目标）：
    # 只在线值与目标不一致时重启，避免无谓打断；不区分类似"仅显式传参才对齐"的口径——
    # 否则默认参数遇到上轮遗留的异常槽位（如 -l 1）既不纠正又校验失败。
    if ($uasPids.Count -gt 0 -and $curLimit -ne $UasLimit) {
        # 注意：PID 必须在 PowerShell 侧展开进命令文本；写成 "kill `$old" 会把 $old 转义成字面量，
        # 远端 shell 展开自己的空变量 → kill 无参数，旧 UAS 永远杀不掉、新实例又因端口占用起不来。
        # sipp 实测对 SIGTERM 不敏感，直接 KILL 并轮询确认进程消失后再启动。
        foreach ($old in $uasPids) { Invoke-Ssh "kill -9 $old" | Out-Null }
        for ($i = 0; $i -lt 10 -and @(Get-UasPid).Count -gt 0; $i++) { Start-Sleep -Milliseconds 500 }
        $uasPids = @()
        Write-Host "[info] UAS 槽位 $curLimit → $UasLimit，已按新槽位重启"
    }

    if ($uasPids.Count -eq 0) {
        # nohup 后台进程若继承 ssh 的 stdout 句柄，ssh 会等 EOF 一直挂住（实测整脚本卡到 4 分钟超时）；
        # 与 prepare-call-control-sim.ps1 同套路：base64 落盘启动脚本，ssh 立即可返回。
        $startScript = @'
#!/bin/sh
cd /tmp
nohup sipp -sn uas -p UAS_PORT_PLACEHOLDER -l UAS_LIMIT_PLACEHOLDER >/tmp/sipp_uas.log 2>&1 </dev/null &
sleep 2
pgrep -x sipp | head -1
'@
        $startScript = $startScript -replace 'UAS_PORT_PLACEHOLDER', $UasPort -replace 'UAS_LIMIT_PLACEHOLDER', $UasLimit -replace "`r`n", "`n"
        $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($startScript))
        Invoke-Ssh "echo $b64 | base64 -d > /tmp/uas_start.sh; sh /tmp/uas_start.sh" | Out-Null
        Start-Sleep -Seconds 1
        $uasPids = @(Get-UasPid)
    }
    # 复核在线实例真实槽位：pgrep 拿到未死透的旧 pid 会让 Record 文案误报，以 /proc 实参为准
    $liveLimit = 0
    foreach ($line in Get-UasArgs) { if ($line -match '-l\s+(\d+)') { $liveLimit = [int]$Matches[1]; break } }
    if ($liveLimit -ne $UasLimit) { throw "UAS 槽位未生效：期望 -l $UasLimit，实际 -l $liveLimit" }
    Record "SIPp UAS（$($UasPort) 被叫模拟）运行中" ($uasPids.Count -gt 0) "pid=$($uasPids -join ',')，槽位 -l=$liveLimit"

    # 2. 取坐席 ID（按分机号）
    Write-Host "[step 2] 查询坐席 ID"
    $seatRaw = Invoke-MysqlScript "SELECT id,seat_no FROM call_seat WHERE extension='$SeatExtension' AND tenant_code='000000' LIMIT 1" "itxinfei_callcenter"
    $seatLine = ($seatRaw -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 1)
    Record "坐席查询（分机 $SeatExtension）" ([bool]$seatLine) $seatLine
    if (-not $seatLine) { throw "分机 $SeatExtension 无坐席记录" }
    $seatId = ($seatLine -split "`t")[0].Trim()

    # 3. 建立坐席直达路由（幂等：先删后插）
    Write-Host "[step 3] 写入坐席直达路由"
    # 必须先删后插会产生新自增ID；call_did.route_id 若还指向旧路由，InboundDidGuard 会报
    # DID_ROUTE_NOT_FOUND，呼入直接被拒。因此插入后立刻回写 call_did。
    $sql = "DELETE FROM call_route WHERE route_num='^027123456$'; INSERT INTO call_route (name,route_num,type,level,route_type,route_value,enabled,tenant_code,create_user) VALUES ('inbound-sim','^027123456`$',1,0,1,'$seatId',1,'000000',1); UPDATE call_did SET route_id=(SELECT id FROM call_route WHERE route_num='^027123456$' LIMIT 1) WHERE phone='027123456' AND tenant_code='000000';"
    Invoke-MysqlScript $sql "itxinfei_callcenter" | Out-Null
    Write-Host "[step 3b] 校验路由"
    $routeCheck = Invoke-MysqlScript "SELECT r.id,r.route_num,r.route_type,r.route_value,d.trunk_id,d.route_id AS did_route_id FROM call_route r JOIN call_did d ON d.phone='027123456' AND d.tenant_code='000000' WHERE r.route_num='^027123456$'" "itxinfei_callcenter"
    $dataLine = ($routeCheck -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 1)
    # Invoke-MysqlScript 会把 mysql 的密码告警一起带回来，必须先剔除告警行再按列取数
    $didRouteOk = ([bool]$dataLine) -and (($dataLine -split "`t")[0].Trim() -eq ($dataLine -split "`t")[5].Trim())
    Record "坐席直达路由 + call_did 绑定" $didRouteOk $dataLine

    # 4. 入站端点识别：UAC(127.0.0.1) 必须落到 call_did 已绑定的 trunk_* 端点上。
    # 不能再新建 simcarrier 端点——identify by ip 会与 trunk 的 127.0.0.1 条目冲突并抢占，
    # 而 call_did.trunk_id 指向 trunk_115099999999999901，命中 simcarrier 会被
    # InboundDidGuard 以 DID_TRUNK_MISMATCH 直接拒掉（实测：AGI returning 4、INVITE 只收到 100）。
    # ps_endpoints/ps_aors/ps_endpoint_id_ips 均为 realtime 表，改完需 pjsip reload 生效。
    $sql = @"
DELETE FROM ps_endpoint_id_ips WHERE id LIKE 'simcarrier%' OR endpoint LIKE 'sim-carrier%';
DELETE FROM ps_aors WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%';
DELETE FROM ps_endpoints WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%';
INSERT INTO ps_endpoint_id_ips (id,endpoint,``match``,srv_lookups) VALUES ('trunk_115099999999999901_ip','trunk_115099999999999901','127.0.0.1','0') ON DUPLICATE KEY UPDATE ``match``='127.0.0.1';
"@
    Invoke-MysqlScript $sql | Out-Null
    Invoke-ContainerScript "asterisk -rx \"pjsip reload\"" | Out-Null
    $rows = Invoke-MysqlScript "SELECT COUNT(*) FROM ps_endpoints WHERE id='trunk_115099999999999901'; SELECT COUNT(*) FROM ps_endpoint_id_ips WHERE endpoint='trunk_115099999999999901' AND ``match``='127.0.0.1'; SELECT COUNT(*) FROM ps_endpoint_id_ips WHERE endpoint='simcarrier';"
    Record "呼入端点识别（trunk_115099999999999901@127.0.0.1）" (($rows -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 2) -join '/' -match '^[1-9]') ($rows -replace "`n", ' / ')

    # 5. 下发 sipp UAC 呼入场景（INVITE → 接通 → 保持 15s → BYE）
    $scenario = @"
<?xml version="1.0" encoding="UTF-8"?>
<scenario name="inbound_call">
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
s=itxinfei-callcenter inbound sim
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
  <pause milliseconds="15000"/>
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
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scenario))
    Invoke-Ssh "echo $b64 | base64 -d > /tmp/inbound_uac.xml" | Out-Null
    Record "UAC 场景下发" $true "/tmp/inbound_uac.xml，被叫号码=$SimDid"

    Write-Host "呼入仿真已就绪，可运行 scripts/verify-inbound-sim.ps1（被叫 $SimDid → 坐席 $SeatExtension/$seatId）" -ForegroundColor Cyan
}
catch {
    Record "准备失败" $false $_.Exception.Message
    exit 1
}

if ($script:failures > 0) { exit 1 }
Write-Host "准备完成: $($script:checks) 项" -ForegroundColor Green
exit 0

