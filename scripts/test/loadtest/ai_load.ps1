param(
  [int]$N = 50,
  [int]$JavaPid = 0,
  [int]$Seconds = 22,
  [int]$Port = 5079,
  [int]$Rate = 0
)
$ErrorActionPreference = 'Continue'
$sshpass = 'C:\Users\itxinfei\scoop\shims\sshpass.exe'
$log = 'D:\MyCode\itxinfei-callcenter\logs\log\log.log'
if ($Rate -le 0) { $Rate = $N }

$remote = "cd /home/itxinfei/loadtest/scenarios && sipp -sf uac_trunk.xml -s 8000 -l $N -m $N -r $Rate -d 12000 -au test -ap 123test -i 192.168.20.88 -p $Port 192.168.20.88:5060 > /tmp/ai_$N.log 2>&1"
$b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($remote))
$cmd = "echo $b64 | base64 -d | bash"

Start-Process -FilePath $sshpass -ArgumentList @('-p',$env:ITXINFEI_CALLCENTER_VM_PASSWORD,'ssh','-o','StrictHostKeyChecking=no','-o','NumberOfPasswordPrompts=1','itxinfei@192.168.20.88',$cmd) -WindowStyle Hidden | Out-Null
Start-Sleep -Milliseconds 600

$p = Get-Process -Id $JavaPid -ErrorAction SilentlyContinue
if (-not $p) { "JAVA_NOT_RUNNING pid=$JavaPid"; exit 1 }
$lastCpu = $p.CPU
$lastT = Get-Date
$samples = @()
for ($i = 0; $i -lt $Seconds; $i++) {
  Start-Sleep -Seconds 1
  $p = Get-Process -Id $JavaPid -ErrorAction SilentlyContinue
  if (-not $p) { break }
  $now = Get-Date
  $dCpu = $p.CPU - $lastCpu
  $dt = ($now - $lastT).TotalSeconds
  if ($dt -le 0) { $dt = 1 }
  $samples += [pscustomobject]@{
    Sec     = $i + 1
    Threads = $p.Threads.Count
    WS_MB   = [math]::Round($p.WorkingSet64 / 1MB)
    CPUpct  = [math]::Round($dCpu / $dt * 100, 1)
  }
  $lastCpu = $p.CPU
  $lastT = $now
}

"=== N=$N samples ==="
$samples | Where-Object { $_.Sec % 3 -eq 0 } | Format-Table -AutoSize
$peakT = ($samples | Measure-Object -Property Threads -Maximum).Maximum
$peakW = ($samples | Measure-Object -Property WS_MB -Maximum).Maximum
$peakC = ($samples | Measure-Object -Property CPUpct -Maximum).Maximum
$baseT = $samples[0].Threads
"peakThreads=$peakT  baseThreads=$baseT  peakWS_MB=$peakW  peakCPU%=$peakC"

"=== java realtime summary ==="
$done = Select-String -Path $log -Pattern '端对端实时对话结束' | Measure-Object
$errs = Select-String -Path $log -Pattern '端对端实时对话结束.*错误=true' | Measure-Object
"realtimeDoneTotal=$($done.Count)  errTotal=$($errs.Count)"

"=== sipp stats ==="
& $sshpass -p $env:ITXINFEI_CALLCENTER_VM_PASSWORD ssh -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 itxinfei@192.168.20.88 "tail -14 /tmp/ai_$N.log"
