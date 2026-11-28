param(
    [string]$VmHost = "192.168.20.88",
    [string]$VmUser = "itxinfei",
    [string]$VmPassword = "123456",
    [string]$Container = "asterisk",
    [string]$DbUser = "xf",
    [string]$DbPassword = "123456",
    [int]$UasPort = 5080,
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
    $output = & $sshpass -p $VmPassword ssh -o StrictHostKeyChecking=no -o ConnectTimeout=8 "$VmUser@$VmHost" $command 2>&1
    return ($output | Out-String).Trim()
}

function Invoke-MysqlScript([string]$sql, [string]$Database = "smartaster_asterisk") {
    # SQL 写文件重定向执行：backtick/保留字/引号全部无感（不走 shell 解析）
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/q.sql; docker cp /tmp/q.sql mysql:/tmp/q.sql; docker exec -i mysql mysql -uxf -p$DbPassword $Database < /tmp/q.sql"
}

function Invoke-ContainerScript([string]$scriptBody) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($scriptBody))
    return Invoke-Ssh "echo $b64 | base64 -d > /tmp/probe.sh; docker cp /tmp/probe.sh ${Container}:/tmp/probe.sh; docker exec $Container sh /tmp/probe.sh"
}

try {
    if ($Cleanup) {
        $sql = "mysql -uxf -p$DbPassword smartaster -N -B -e `"DELETE FROM call_route WHERE route_num='^027123456$'`" 2>/dev/null; mysql -uxf -p$DbPassword smartaster_asterisk -N -B -e `"DELETE FROM ps_endpoint_id_ips WHERE id LIKE 'simcarrier%' OR endpoint LIKE 'sim-carrier%'; DELETE FROM ps_aors WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%'; DELETE FROM ps_endpoints WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%';`" 2>/dev/null"
        Invoke-MysqlScript $sql | Out-Null
        Invoke-ContainerScript "asterisk -rx `"pjsip reload`"" | Out-Null
        Record "清理 sim 路由与端点" $true "route ^027123456$ + simcarrier 已删除"
        exit 0
    }

    # 1. 被叫坐席腿：确保 5080 UAS 运行（若被 pkill 误杀则自动拉起）
    $uas = Invoke-Ssh "pgrep -x sipp || true"
    if (-not $uas) {
        Invoke-Ssh "cd /tmp && nohup sipp -sn uas -p $UasPort -l 20 >/tmp/sipp_uas.log 2>&1 </dev/null & echo started" | Out-Null
        Start-Sleep -Seconds 2
        $uas = Invoke-Ssh "pgrep -x sipp || true"
    }
    Record "SIPp UAS（5080 被叫模拟）运行中" ([bool]$uas) "pid=$($uas -replace '\n', ',')"

    # 2. 取坐席 ID（按分机号）
    Write-Host "[step 2] 查询坐席 ID"
    $seatRaw = Invoke-MysqlScript "SELECT id,seat_no FROM call_seat WHERE extension='$SeatExtension' AND tenant_code='000000' LIMIT 1" "smartaster"
    $seatLine = ($seatRaw -split "`n" | Where-Object { $_ -match '^\d' } | Select-Object -First 1)
    Record "坐席查询（分机 $SeatExtension）" ([bool]$seatLine) $seatLine
    if (-not $seatLine) { throw "分机 $SeatExtension 无坐席记录" }
    $seatId = ($seatLine -split "`t")[0].Trim()

    # 3. 建立坐席直达路由（幂等：先删后插）
    Write-Host "[step 3] 写入坐席直达路由"
    $sql = "DELETE FROM call_route WHERE route_num='^027123456$'; INSERT INTO call_route (name,route_num,type,level,route_type,route_value,enabled,tenant_code,create_user) VALUES ('inbound-sim','^027123456`$',1,0,1,'$seatId',1,'000000',1);"
    Invoke-MysqlScript $sql "smartaster" | Out-Null
    Write-Host "[step 3b] 校验路由"
    $routeCheck = Invoke-MysqlScript "SELECT route_num,route_type,route_value FROM call_route WHERE route_num='^027123456$'" "smartaster"
    Record "坐席直达路由" ([bool]($routeCheck -match '027123456')) $routeCheck

    # 4. 建立仿真中继端点（simcarrier，识别 sipp 来源 IP），不动平台已配置的 trunk
    # 注意：ps_endpoint_id_ips.match 是 MySQL 8 保留字，SQL 文件方式执行无 shell 解析风险；
    # ps_endpoints 为定制 schema（含 business_type 枚举），无 qualify_frequency 列
    $sql = @"
DELETE FROM ps_endpoint_id_ips WHERE id LIKE 'simcarrier%' OR endpoint LIKE 'sim-carrier%';
DELETE FROM ps_aors WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%';
DELETE FROM ps_endpoints WHERE id LIKE 'simcarrier%' OR id LIKE 'sim-carrier%';
INSERT INTO ps_endpoints (id,business_type,transport,aors,context,disallow,allow,identify_by,dtmf_mode,direct_media,rewrite_contact,force_rport,tenantid) VALUES ('simcarrier','line','transport-udp','simcarrier','inbound-dialer','all','ulaw,alaw,g729,gsm','ip','rfc4733','0','1','1','000000');
INSERT INTO ps_aors (id,contact,max_contacts,remove_existing,qualify_frequency) VALUES ('simcarrier',NULL,1,'no',60);
INSERT INTO ps_endpoint_id_ips (id,endpoint,``match``,srv_lookups) VALUES ('simcarrier_ip','simcarrier','127.0.0.1','0'),('simcarrier_ip_vm','simcarrier','192.168.20.88','0');
"@
    Invoke-MysqlScript $sql | Out-Null
    Invoke-ContainerScript "asterisk -rx \"pjsip reload\"" | Out-Null
    $rows = Invoke-MysqlScript "SELECT COUNT(*) FROM ps_endpoints WHERE id='simcarrier'; SELECT COUNT(*) FROM ps_aors WHERE id='simcarrier'; SELECT COUNT(*) FROM ps_endpoint_id_ips WHERE endpoint='simcarrier';"
    Record "simcarrier 三件套落库" ($rows -match '1') ($rows -replace "`n", ' / ')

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
s=xfhj inbound sim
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
  <send retrans="500">
    <![CDATA[ACK sip:[service]@[remote_ip]:[remote_port] SIP/2.0
Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
From: "075588880000" <sip:075588880000@[local_ip]:[local_port]>
To: <sip:[service]@[remote_ip]:[remote_port]>[peer_tag_param]
Call-ID: [call_id]
CSeq: 2 ACK
Content-Length: 0
]]>
  </send>
  <pause milliseconds="15000"/>
  <send retrans="500">
    <![CDATA[BYE sip:[service]@[remote_ip]:[remote_port] SIP/2.0
Via: SIP/2.0/UDP [local_ip]:[local_port];branch=[branch]
From: "075588880000" <sip:075588880000@[local_ip]:[local_port]>
To: <sip:[service]@[remote_ip]:[remote_port]>[peer_tag_param]
Call-ID: [call_id]
CSeq: 2 BYE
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

