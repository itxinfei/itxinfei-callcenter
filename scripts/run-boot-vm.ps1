param(
    [switch]$Restart
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env.vm'
$jar = Join-Path $root 'itxinfei-callcenter-boot\target\itxinfei-callcenter-boot-exec.jar'
$logDir = Join-Path $root 'logs'

if (-not (Test-Path -LiteralPath $envFile)) {
    throw "缺少 $envFile，请先按 scripts/deploy/middleware/README.md 配置虚拟机连接"
}
if (-not (Test-Path -LiteralPath $jar)) {
    throw "缺少 $jar，请先执行 mvn -pl itxinfei-callcenter-boot -am -DskipTests package"
}
if (-not (Test-Path -LiteralPath $logDir)) {
    New-Item -ItemType Directory -Path $logDir | Out-Null
}

Get-Content -LiteralPath $envFile | ForEach-Object {
    if ($_ -match '^([A-Za-z_][A-Za-z0-9_]*)=(.+)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}

if ($Restart) {
    Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" |
        Where-Object { $_.CommandLine -like '*itxinfei-callcenter-boot-exec.jar*' } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
    Start-Sleep -Seconds 3
}

$java = (Get-Command java.exe -ErrorAction Stop).Source
$process = Start-Process -FilePath $java `
    -ArgumentList '-jar', $jar `
    -WorkingDirectory $root `
    -RedirectStandardOutput (Join-Path $logDir 'itxinfei-callcenter-run-vm.out.log') `
    -RedirectStandardError (Join-Path $logDir 'itxinfei-callcenter-run-vm.err.log') `
    -PassThru

Write-Output "itxinfei-callcenter-boot started, pid=$($process.Id), db=$($env:DB_MASTER_ADDRESS)/$($env:DB_MASTER_NAME), redis=$($env:REDIS_HOST):$($env:REDIS_PORT)"
