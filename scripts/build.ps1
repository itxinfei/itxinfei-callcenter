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
$webRoot = Join-Path $repoRoot "itxinfei-callcenter-admin-web"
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
Assert-Exists (Join-Path $BackendPath "itxinfei-callcenter-boot\pom.xml") "itxinfei-callcenter-boot/pom.xml"

if (-not $SkipBackend) {
    Assert-Exists $JdkHome "JDK"
    Assert-Exists $MavenHome "Maven"

    if (-not $AllowRunning) {
        # 运行中的 java -jar 会独占 jar 句柄（实测 FileShare.None 打不开），
        # 此时 mvn package 覆写 target jar 会让在跑的实例后续类加载损坏，直接拦停。
        # 只看文件占用，不按端口猜（9999/19999 可能被其它项目进程占用）。
        $jarPath = Join-Path $BackendPath "itxinfei-callcenter-boot\target\itxinfei-callcenter-boot-exec.jar"
        if (Test-Path -LiteralPath $jarPath) {
            try {
                $fs = [System.IO.File]::Open($jarPath, [System.IO.FileMode]::Open, [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
                $fs.Dispose()
            } catch {
                throw "itxinfei-callcenter-boot-exec.jar 正被进程占用，无法安全覆写：$jarPath。请先停止服务再构建（或加 -AllowRunning 跳过本检查）。"
            }
        }
    }

    $env:JAVA_HOME = $JdkHome
    $env:Path = "$JdkHome\bin;$MavenHome\bin;$env:Path"

    Push-Location $BackendPath
    try {
        # -pl 用「:artifactId」选择器：裸模块名在本工程 reactor 里解析不到
        # （实测报 Could not find the selected project in the reactor）。
        Write-Host "后端构建：mvn -B -o -pl :itxinfei-callcenter-boot -am -DskipTests package" -ForegroundColor Cyan
        & "$MavenHome\bin\mvn.cmd" -B -o -pl ":itxinfei-callcenter-boot" -am -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "后端构建失败，退出码 $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }

    $jar = Join-Path $BackendPath "itxinfei-callcenter-boot\target\itxinfei-callcenter-boot-exec.jar"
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
