param(
    [string]$BackendPath = "",
    [string]$JdkHome = "D:\Program Files\Java\jdk-25.0.5.1",
    [string]$MavenHome = "D:\devops\apache-maven-3.9.16",
    [switch]$SkipBackend,
    [switch]$SkipFrontend,
    [switch]$AllowRunning
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$webRoot = Join-Path $repoRoot "xfhj-admin-web"
if (-not $BackendPath) {
    $BackendPath = $repoRoot
}

function Assert-Exists([string]$Path, [string]$Label) {
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "$Label 不存在：$Path"
    }
}

Assert-Exists $BackendPath "后端工程"
Assert-Exists (Join-Path $BackendPath "pom.xml") "后端根 pom.xml"
Assert-Exists (Join-Path $BackendPath "xfhj-boot\pom.xml") "xfhj-boot/pom.xml"

if (-not $SkipBackend) {
    Assert-Exists $JdkHome "JDK"
    Assert-Exists $MavenHome "Maven"

    if (-not $AllowRunning) {
        $runningPorts = @(9999, 19999) | ForEach-Object {
            $conn = Get-NetTCPConnection -LocalPort $_ -State Listen -ErrorAction SilentlyContinue
            if ($conn) { $_ }
        }
        if ($runningPorts.Count -gt 0) {
            $owners = @($runningPorts | ForEach-Object {
                $conn = Get-NetTCPConnection -LocalPort $_ -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
                $proc = Get-Process -Id $conn.OwningProcess -ErrorAction SilentlyContinue
                "$($_.ToString()) (PID $($conn.OwningProcess) $($proc.ProcessName))"
            }) -join '; '
            throw "检测到 boot 正在运行：$owners。打包会覆写运行中的 xfhj-boot-exec.jar，请先停止服务再构建（或加 -AllowRunning 跳过本检查）。"
        }

        $jarPath = Join-Path $BackendPath "xfhj-boot\target\xfhj-boot-exec.jar"
        if (Test-Path -LiteralPath $jarPath) {
            try {
                $fs = [System.IO.File]::Open($jarPath, [System.IO.FileMode]::Open, [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
                $fs.Dispose()
            } catch {
                throw "xfhj-boot-exec.jar 正被进程占用，无法安全覆写：$jarPath。请先停止服务再构建（或加 -AllowRunning 跳过本检查）。"
            }
        }
    }

    $env:JAVA_HOME = $JdkHome
    $env:Path = "$JdkHome\bin;$MavenHome\bin;$env:Path"

    Push-Location $BackendPath
    try {
        Write-Host "后端构建：mvn -B -o -pl xfhj-boot -am -DskipTests package" -ForegroundColor Cyan
        & "$MavenHome\bin\mvn.cmd" -B -o -pl xfhj-boot -am -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "后端构建失败，退出码 $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }

    $jar = Join-Path $BackendPath "xfhj-boot\target\xfhj-boot-exec.jar"
    Assert-Exists $jar "后端产物"
    Write-Host "后端产物：$jar" -ForegroundColor Green
}

if (-not $SkipFrontend) {
    Assert-Exists $webRoot "前端目录"
    Push-Location $webRoot
    try {
        Write-Host "前端构建：npm run build" -ForegroundColor Cyan
        & npm run build
        if ($LASTEXITCODE -ne 0) {
            throw "前端构建失败，退出码 $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }

    $dist = Join-Path $webRoot "dist\index.html"
    Assert-Exists $dist "前端产物"
    Write-Host "前端产物：$(Join-Path $webRoot 'dist')" -ForegroundColor Green
}

Write-Host "构建完成" -ForegroundColor Green
