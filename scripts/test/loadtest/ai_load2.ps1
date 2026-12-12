param(
  [int]$N = 200,
  [int]$JavaPid = 0,
  [int]$Port = 5079,
  [int]$Rate = 15,
  [int]$HoldMs = 15000,
  [int]$MaxWaitSec = 180
)
$ErrorActionPreference = 'Continue'
$sshpass = 'C:\Users\itxinfei\scoop\shims\sshpass.exe'
$log = 'D:\MyCode\itxinfei-callcenter\logs\log\log.log'
if ($Rate -le 0) { $Rate = $N }
$startStamp = (Get-Date).ToString('yyyy-MM-dd HH:mm:ss')

function Invoke-Remote([string]$script) {
  $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($script))
  & $sshpass -p $env:ITXINFEI_CALLCENTER_VM_PASSWORD ssh -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=15 itxinfei@192.168.20.88 "echo $b64 | base64 -d | bash"
}

$p = Get-Process -Id $JavaPid -ErrorAction SilentlyContinue
if (-not $p) { "JAVA_NOT_RUNNING pid=$JavaPid"; exit 1 }

# 起呼：SIPp 冒充中继 88888888 打 8000（智能体直连号）
$remote = "cd /home/itxinfei/loadtest/scenarios && nohup sipp -sf uac_trunk.xml -s 8000 -l $N -m $N -r $Rate -d 0 -au test -ap 123test -i 192.168.20.88 -p $Port 192.168.20.88:5060 > /tmp/ai2_$N.log 2>&1 & echo started pid=$!"
Invoke-Remote $remote | Out-Null
Start-Sleep -Milliseconds 800

$samples = @()
$lastCpu = $p.CPU
$lastT = Get-Date
$elapsed = 0
while ($elapsed -lt $MaxWaitSec) {
  Start-Sleep -Seconds 1
  $elapsed++
  $p = Get-Process -Id $JavaPid -ErrorAction SilentlyContinue
  if (-not $p) {
    # 采样偶发取不到进程时不退出，仅记一条空样本，避免把整轮数据截断
    $samples += [pscustomobject]@{ Sec = $elapsed; Threads = 0; WS_MB = 0; CPUpct = 0 }
    continue
  }
  $now = Get-Date
  $dt = ($now - $lastT).TotalSeconds
  if ($dt -le 0) { $dt = 1 }
  $samples += [pscustomobject]@{
    Sec     = $elapsed
    Threads = $p.Threads.Count
    WS_MB   = [math]::Round($p.WorkingSet64 / 1MB)
    CPUpct  = [math]::Round(($p.CPU - $lastCpu) / $dt * 100, 1)
  }
  $lastCpu = $p.CPU
  $lastT = $now
  # 每 5 秒看远端 sipp 是否跑完：以日志里的 Test Terminated 标记为准（pgrep 在这台机器上不可靠）
  if ($elapsed % 5 -eq 0) {
    $alive = Invoke-Remote "grep -q 'Test Terminated' /tmp/ai2_$N.log && echo GONE || echo ALIVE"
    if (($alive | Out-String) -match 'GONE') { break }
  }
}

"=== N=$N rate=${Rate}cps samples ==="
$samples | Where-Object { $_.Sec % 4 -eq 0 } | Format-Table -AutoSize
$peakT = ($samples | Measure-Object -Property Threads -Maximum).Maximum
$peakW = ($samples | Measure-Object -Property WS_MB -Maximum).Maximum
$peakC = ($samples | Measure-Object -Property CPUpct -Maximum).Maximum
$baseT = $samples[0].Threads
"peakThreads=$peakT  baseThreads=$baseT  peakWS_MB=$peakW  peakCPU%=$peakC  elapsedSec=$elapsed"

"=== 本轮日志增量（自 $startStamp）==="
$tail = Get-Content $log -Tail 60000
$cur = $tail | Where-Object { $_.Length -ge 23 -and $_.Substring(0, 23) -ge $startStamp }
"建立失败=" + ($cur | Select-String -SimpleMatch '实时媒体流建立失败').Count
"对话结束=" + ($cur | Select-String -SimpleMatch '端对端实时对话结束').Count
"错误=true=" + ($cur | Select-String -SimpleMatch '错误=true').Count
"静默引导=" + ($cur | Select-String -SimpleMatch '静默超时').Count

"=== sipp 统计 ==="
Invoke-Remote "tail -18 /tmp/ai2_$N.log"
