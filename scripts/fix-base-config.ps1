param(
    [string]$BasePath = "D:\MyCode\SmartCall",
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
$appYml = Join-Path $BasePath "smart-boot\src\main\resources\application.yml"

if (-not (Test-Path -LiteralPath $appYml)) {
    throw "找不到 application.yml：$appYml"
}

$content = Get-Content -LiteralPath $appYml -Raw
$bad = 'port: ${ASTERISK_MEDIA_HOST:8091}'
$good = 'port: ${ASTERISK_MEDIA_PORT:8091}'

if ($content -notmatch [regex]::Escape($bad)) {
    if ($content -match [regex]::Escape($good)) {
        Write-Host "AudioSocket 端口变量已经是正确写法，无需修改。" -ForegroundColor Green
        exit 0
    }
    Write-Host "未找到预期配置行，请人工核对：$appYml" -ForegroundColor Yellow
    exit 1
}

if ($DryRun) {
    Write-Host "[DRYRUN] 将把 $bad 改为 $good" -ForegroundColor Yellow
    exit 0
}

$updated = $content.Replace($bad, $good)
Set-Content -LiteralPath $appYml -Value $updated -NoNewline
Write-Host "已修正 AudioSocket 端口变量：$appYml" -ForegroundColor Green
