param(
    [string]$BasePath = "D:\MyCode\SmartCall",
    [string]$PatchPath = "",
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($PatchPath)) {
    $PatchPath = Join-Path $repoRoot "xfhj-call-server"
}

$patchJavaRoot = Join-Path $PatchPath "smart-aster\src\main\java"
$baseJavaRoot = Join-Path $BasePath "smart-aster\src\main\java"

if (-not (Test-Path -LiteralPath $patchJavaRoot)) {
    throw "补丁目录不存在：$patchJavaRoot"
}
if (-not (Test-Path -LiteralPath $baseJavaRoot)) {
    throw "底座目录不存在：$baseJavaRoot。先确认 SmartCall 已克隆。"
}
if (-not (Test-Path -LiteralPath (Join-Path $BasePath "smart-boot\pom.xml"))) {
    throw "底座缺少 smart-boot/pom.xml：$BasePath"
}

$files = Get-ChildItem -LiteralPath $patchJavaRoot -Recurse -File -Filter "*.java" | Sort-Object FullName
if ($files.Count -eq 0) {
    throw "补丁目录没有 Java 文件：$patchJavaRoot"
}

$copied = 0
$skipped = 0
$overwritten = 0
$failed = @()

foreach ($file in $files) {
    $relative = $file.FullName.Substring($patchJavaRoot.Length).TrimStart("\")
    $target = Join-Path $baseJavaRoot $relative
    $targetDir = Split-Path -Parent $target

    if (-not (Test-Path -LiteralPath $targetDir)) {
        if ($DryRun) {
            Write-Host "[DRYRUN] 将创建目录：$targetDir"
        } else {
            New-Item -ItemType Directory -Path $targetDir -Force | Out-Null
        }
    }

    if (Test-Path -LiteralPath $target) {
        $sourceHash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        $targetHash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
        if ($sourceHash -eq $targetHash) {
            $skipped++
            continue
        }
        $overwritten++
        if ($DryRun) {
            Write-Host "[DRYRUN] 将覆盖：$relative"
            continue
        }
    }

    if ($DryRun) {
        Write-Host "[DRYRUN] 将新增：$relative"
        $copied++
        continue
    }

    try {
        Copy-Item -LiteralPath $file.FullName -Destination $target -Force
        $sourceHash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        $targetHash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
        if ($sourceHash -ne $targetHash) {
            throw "哈希不一致：$relative"
        }
        $copied++
    } catch {
        $failed += "$relative -> $($_.Exception.Message)"
    }
}

Write-Host ""
Write-Host "补丁同步结果" -ForegroundColor Cyan
Write-Host "  源目录：$patchJavaRoot"
Write-Host "  目标：  $baseJavaRoot"
Write-Host "  文件数：$($files.Count)"
Write-Host "  写入：  $copied"
Write-Host "  覆盖：  $overwritten"
Write-Host "  相同跳过：$skipped"

if ($failed.Count -gt 0) {
    Write-Host "  失败：$($failed.Count)" -ForegroundColor Red
    $failed | ForEach-Object { Write-Host "    $_" -ForegroundColor Red }
    exit 1
}

if ($DryRun) {
    Write-Host "  DRYRUN，未写入任何文件" -ForegroundColor Yellow
}
