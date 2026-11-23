param(
    [string]$BasePath = "D:\MyCode\SmartCall",
    [string]$JdkHome = "D:\Program Files\Java\jdk-25.0.3",
    [string]$MavenHome = "D:\devops\apache-maven-3.9.16",
    [switch]$SkipBackend,
    [switch]$SkipFrontend,
    [switch]$SkipPatchSync
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$webRoot = Join-Path $repoRoot "xfhj-admin-web"

function Assert-Exists([string]$Path, [string]$Label) {
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "$Label 不存在：$Path"
    }
}

Assert-Exists $BasePath "SmartCall 底座"
Assert-Exists (Join-Path $BasePath "smart-boot\pom.xml") "底座 smart-boot/pom.xml"

if (-not $SkipPatchSync) {
    & (Join-Path $PSScriptRoot "sync-patch.ps1") -BasePath $BasePath
    if ($LASTEXITCODE -ne 0) {
        throw "补丁同步失败，停止构建。"
    }
}

if (-not $SkipBackend) {
    Assert-Exists $JdkHome "JDK"
    Assert-Exists $MavenHome "Maven"
    $env:JAVA_HOME = $JdkHome
    $env:Path = "$JdkHome\bin;$MavenHome\bin;$env:Path"

    Push-Location $BasePath
    try {
        Write-Host "后端构建：mvn -B -o -pl smart-boot -am -DskipTests package" -ForegroundColor Cyan
        & "$MavenHome\bin\mvn.cmd" -B -o -pl smart-boot -am -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "后端构建失败，退出码 $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }

    $jar = Join-Path $BasePath "smart-boot\target\smart-boot-exec.jar"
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
