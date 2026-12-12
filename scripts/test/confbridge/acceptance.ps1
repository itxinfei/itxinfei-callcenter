#requires -Version 7.0
<#
.SYNOPSIS
    验证 Asterisk 服务端 ConfBridge：H5 3001 + MicroSIP 2002 进入同一会议桥。

.DESCRIPTION
    半自动验收。H5 仍由人工在页面拨号，脚本负责：
      1. 检查 confbridge.conf 的 itxinfei-callcenter_user / itxinfei-callcenter_admin / itxinfei-callcenter_bridge 段；
      2. 检查 _7XXXX 拨号规则；
      3. 等 H5 进入会议后，用 MicroSIP.exe 拨同一会议号；
      4. 断言两名成员、同一 softmix 桥、ulaw、0 丢包、录音文件持续增长；
      5. 挂断后断言会议清空，并查询 CDR。

    默认交互式；CI 或快速复测可加 -H5Ready -StartMicroSip -SkipTeardown。

.EXAMPLE
    pwsh -File .\acceptance.ps1

.EXAMPLE
    pwsh -File .\acceptance.ps1 -H5Ready -StartMicroSip -HangupMicroSip -SkipTeardown
#>
[CmdletBinding()]
param(
    [string]$SshHost = '192.168.20.88',
    [string]$SshUser = 'itxinfei',
    [string]$SshPass = $env:ITXINFEI_CALLCENTER_VM_PASSWORD,
    [string]$Container = 'asterisk',
    [string]$DbContainer = 'mysql',
    [string]$DbUser = 'root',
    [string]$DbPass = $(if ($env:ITXINFEI_CALLCENTER_DB_PASSWORD) { $env:ITXINFEI_CALLCENTER_DB_PASSWORD } else { '123456' }),
    [string]$Tenant = '000000',
    [string]$Room = '70001',
    [string]$MicroSipExe = 'D:\MyCode\itxinfei-callcenter\docs\MicroSIP-3.23.6\MicroSIP.exe',
    [switch]$StartMicroSip,
    [switch]$H5Ready,
    [switch]$HangupMicroSip,
    [switch]$SkipTeardown,
    [int]$WaitSeconds = 15
)

$ErrorActionPreference = 'Stop'
$Bridge = "itxinfei-callcenter_${Tenant}_${Room}"
$Remote = "$SshUser@$SshHost"

function Invoke-Remote {
    param([Parameter(Mandatory)][string]$Command)
    $output = & sshpass -p $SshPass ssh -o StrictHostKeyChecking=no $Remote $Command 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "远程命令失败（exit=$LASTEXITCODE）：$Command`n$($output -join "`n")"
    }
    return ($output -join "`n")
}

function Invoke-Asterisk {
    param([Parameter(Mandatory)][string]$Cli)
    return Invoke-Remote "docker exec $Container asterisk -rx '$Cli'"
}

function Get-MemberChannels {
    $text = Invoke-Asterisk "confbridge list $Bridge"
    $channels = @()
    foreach ($line in ($text -split "`n")) {
        $trimmed = $line.Trim()
        if ($trimmed -match '^PJSIP/') {
            $channels += ($trimmed -split '\s+')[0]
        }
    }
    return $channels
}

function Wait-MemberCount {
    param(
        [Parameter(Mandatory)][int]$Expected,
        [int]$TimeoutSeconds = $WaitSeconds
    )
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        $channels = @(Get-MemberChannels)
        if ($channels.Count -ge $Expected) { return $channels }
        Start-Sleep -Seconds 1
    } while ((Get-Date) -lt $deadline)
    throw "会议 $Bridge 未达到 $Expected 名成员；当前：$(@(Get-MemberChannels) -join ', ')"
}

function Wait-EmptyBridge {
    param([int]$TimeoutSeconds = 15)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        $channels = @(Get-MemberChannels)
        if ($channels.Count -eq 0) { return }
        Start-Sleep -Seconds 1
    } while ((Get-Date) -lt $deadline)
    throw "会议 $Bridge 未清空；当前：$(@(Get-MemberChannels) -join ', ')"
}

function Get-RecordingPath {
    $text = Invoke-Remote "docker exec $Container sh -c 'ls -1t /var/spool/asterisk/monitor/confbridge-$Bridge-*.wav 2>/dev/null | head -1'"
    $path = ($text -split "`n" | Where-Object { $_.Trim() } | Select-Object -Last 1)
    if (-not $path) { throw "未找到会议录音：confbridge-$Bridge-*.wav" }
    return $path.Trim()
}

function Get-RemoteFileSize {
    param([Parameter(Mandatory)][string]$Path)
    $text = Invoke-Remote "docker exec $Container stat -c %s '$Path'"
    return [long]($text.Trim())
}

function Invoke-MySql {
    param([Parameter(Mandatory)][string]$Sql)
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($Sql))
    return Invoke-Remote "echo $b64 | base64 -d | docker exec -i $DbContainer /usr/bin/mysql -u$DbUser -p$DbPass -N"
}

Write-Host "== ConfBridge 验收：$Bridge ==" -ForegroundColor Cyan

# 1. 版本与配置预检
$version = (Invoke-Asterisk 'core show version').Trim()
if ($version -notmatch 'Asterisk 22\.') { throw "Asterisk 版本不符合预期：$version" }
Write-Host "[OK] $version"

$profiles = Invoke-Remote "docker exec $Container grep -E '^\[itxinfei-callcenter_(user|admin|bridge)\]' /etc/asterisk/confbridge.conf"
$profileCount = @($profiles -split "`n" | Where-Object { $_ -match '^\[itxinfei-callcenter_' }).Count
if ($profileCount -lt 3) { throw "confbridge.conf 缺少 itxinfei-callcenter_user / itxinfei-callcenter_admin / itxinfei-callcenter_bridge 段" }
Write-Host "[OK] confbridge.conf 三个自定义段已存在"

$dialplan = Invoke-Asterisk "dialplan show $Room@from-internal"
if ($dialplan -notmatch 'ConfBridge' -or $dialplan -notmatch 'itxinfei-callcenter_bridge' -or $dialplan -notmatch 'itxinfei-callcenter_user') {
    throw "$Room@from-internal 未加载 ConfBridge 拨号规则"
}
Write-Host "[OK] _7XXXX 拨号规则已加载"

# 2. 等 H5 进入会议
if (-not $H5Ready) {
    $active = (Invoke-Asterisk 'core show channels count').Trim()
    if ($active -notmatch '0 active channels') {
        throw "验收开始前存在活动通话，请先清理：$active"
    }
    Write-Host "请在 H5 页面拨 $Room，确认页面显示 Established 后按回车..." -ForegroundColor Yellow
    Read-Host | Out-Null
}

$initial = @(Wait-MemberCount -Expected 1)
Write-Host "[OK] 会议已有 1 名成员：$($initial -join ', ')"

# 3. 让 MicroSIP 拨入
if ($StartMicroSip) {
    if (-not (Test-Path -LiteralPath $MicroSipExe)) { throw "找不到 MicroSIP：$MicroSipExe" }
    Start-Process -FilePath $MicroSipExe -ArgumentList $Room -WorkingDirectory (Split-Path -Parent $MicroSipExe)
    Write-Host "[..] 已启动 MicroSIP 拨 $Room，等待第二名成员"
} else {
    Write-Host "请在 MicroSIP 2002 拨 $Room，确认通话建立后按回车..." -ForegroundColor Yellow
    Read-Host | Out-Null
}

$members = @(Wait-MemberCount -Expected 2)
Write-Host "[OK] 会议成员：$($members -join ', ')"

# 4. 成员与 profile 断言
$memberText = Invoke-Asterisk "confbridge list $Bridge"
if (($memberText -notmatch 'PJSIP/3001web-') -or ($memberText -notmatch 'PJSIP/2002-')) {
    throw "会议成员不是预期的 3001web + 2002：`n$memberText"
}
$userProfileHits = ([regex]::Matches($memberText, 'itxinfei-callcenter_user')).Count
$bridgeProfileHits = ([regex]::Matches($memberText, 'itxinfei-callcenter_bridge')).Count
if ($userProfileHits -lt 2 -or $bridgeProfileHits -lt 2) {
    throw "成员未同时使用 itxinfei-callcenter_user/itxinfei-callcenter_bridge：`n$memberText"
}
Write-Host "[OK] 两名成员均使用 itxinfei-callcenter_user + itxinfei-callcenter_bridge"

# 5. 同一 softmix 桥、编码与丢包
$stats = Invoke-Asterisk 'pjsip show channelstats'
$rows = @()
foreach ($line in ($stats -split "`n")) {
    if ($line -match '^\s*[0-9a-fA-F]+\s+(3001web-|2002-)') {
        $p = $line.Trim() -split '\s+'
        if ($p.Count -ge 11) {
            $rows += [pscustomobject]@{
                Bridge  = $p[0]
                Channel = $p[1]
                Codec   = $p[3]
                RxPct   = [double]$p[6]
                TxPct   = [double]$p[10]
            }
        }
    }
}
$h5 = $rows | Where-Object { $_.Channel -like '3001web-*' } | Select-Object -First 1
$ms = $rows | Where-Object { $_.Channel -like '2002-*' } | Select-Object -First 1
if (-not $h5 -or -not $ms) { throw "channelstats 中找不到 3001web / 2002 通道" }
if ($h5.Bridge -ne $ms.Bridge) { throw "两条腿不在同一桥：$($h5.Bridge) vs $($ms.Bridge)" }
if ($h5.Codec -ne 'ulaw' -or $ms.Codec -ne 'ulaw') { throw "编码不是 ulaw：$($h5.Codec) / $($ms.Codec)" }
if ($h5.RxPct -ne 0 -or $h5.TxPct -ne 0 -or $ms.RxPct -ne 0 -or $ms.TxPct -ne 0) {
    throw "存在 RTP 丢包：H5 rx=$($h5.RxPct)% tx=$($h5.TxPct)%；2002 rx=$($ms.RxPct)% tx=$($ms.TxPct)%"
}
Write-Host "[OK] 同一 softmix 桥 $($h5.Bridge)，ulaw，双向 0 丢包"

# 6. 录音文件存在且持续增长
$recording = Get-RecordingPath
$size1 = Get-RemoteFileSize -Path $recording
Start-Sleep -Seconds 3
$size2 = Get-RemoteFileSize -Path $recording
if ($size2 -le $size1) { throw "录音未增长：$recording（$size1 -> $size2）" }
Write-Host "[OK] 录音增长：$recording（$size1 -> $size2 bytes）"

if ($SkipTeardown) {
    Write-Host "[PASS] 会议侧断言完成；已跳过挂断与 CDR 检查" -ForegroundColor Green
    exit 0
}

# 7. 挂断与收尾
if ($HangupMicroSip) {
    Start-Process -FilePath $MicroSipExe -ArgumentList '/hangupall' -WorkingDirectory (Split-Path -Parent $MicroSipExe)
    Start-Sleep -Seconds 1
}
Write-Host "请挂断 H5（以及仍在线的 MicroSIP 通话），确认会议清空后按回车..." -ForegroundColor Yellow
Read-Host | Out-Null
Wait-EmptyBridge -TimeoutSeconds 15
Write-Host "[OK] 会议已清空"

$finalSize = Get-RemoteFileSize -Path $recording
Write-Host "[OK] 录音已落盘：$recording（$finalSize bytes）"

# 8. CDR 至少应有两腿 ANSWERED 记录
$sql = "SELECT calldate,src,dst,duration,billsec,disposition FROM itxinfei_callcenter_asterisk.cdr WHERE dst='$Room' AND calldate >= NOW() - INTERVAL 10 MINUTE ORDER BY calldate DESC LIMIT 10;"
$cdrText = Invoke-MySql -Sql $sql
$cdrRows = @($cdrText -split "`n" | Where-Object { $_ -match '^\d{4}-\d{2}-\d{2}' })
if ($cdrRows.Count -lt 2) { throw "CDR 记录不足 2 条：`n$cdrText" }
if (-not ($cdrRows | Where-Object { $_ -match 'ANSWERED' })) { throw "CDR 中没有 ANSWERED：`n$cdrText" }
Write-Host "[OK] CDR：" -NoNewline
$cdrRows | ForEach-Object { Write-Host "`n  $_" }

Write-Host "[PASS] H5 3001 + MicroSIP 2002 服务端会议验收通过" -ForegroundColor Green
