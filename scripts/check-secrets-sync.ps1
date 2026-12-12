# 凭据同步体检：配置里的账号/密码必须在 docs\19-账号与密码总表.md 中登记
# 用法：pwsh scripts/check-secrets-sync.ps1
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$docPath = Join-Path $root 'docs\19-账号与密码总表.md'
$ymlPath = Join-Path $root 'itxinfei-callcenter-boot\src\main\resources\application.yml'
$envPath = Join-Path $root '.env.vm'

if (-not (Test-Path -LiteralPath $docPath)) { throw "缺少 $docPath" }
$doc = Get-Content -LiteralPath $docPath -Raw

$pairs = [ordered]@{}

# 1) yml 里的 ${KEY:default} 默认值（只看账号/密码类键）
if (Test-Path -LiteralPath $ymlPath) {
    $yml = Get-Content -LiteralPath $ymlPath -Raw
    foreach ($m in [regex]::Matches($yml, '\$\{([A-Z0-9_]*(?:PASSWORD|USERNAME|USER)[A-Z0-9_]*):([^}]*)\}')) {
        $pairs[$m.Groups[1].Value] = $m.Groups[2].Value.Trim()
    }
}

# 2) .env.vm 的覆盖值（本地真实生效值）
if (Test-Path -LiteralPath $envPath) {
    Get-Content -LiteralPath $envPath | ForEach-Object {
        if ($_ -match '^([A-Z0-9_]*(?:PASSWORD|USERNAME)[A-Z0-9_]*)=(.+)$') {
            $pairs[$matches[1]] = $matches[2].Trim()
        }
    }
}

$missing = @()
$checked = 0
foreach ($k in $pairs.Keys) {
    $v = $pairs[$k]
    if ([string]::IsNullOrWhiteSpace($v)) { continue }
    $checked++
    if (-not $doc.Contains($v)) { $missing += "$k = $v" }
}

if ($missing.Count -gt 0) {
    Write-Host "✗ 以下凭据在文档中查不到，配置改了没同步 docs\19：" -ForegroundColor Red
    $missing | ForEach-Object { Write-Host ("  " + $_) }
    exit 1
}

Write-Host "✓ 已核对 $checked 项账号/密码，全部在 docs\19-账号与密码总表.md 中登记"
