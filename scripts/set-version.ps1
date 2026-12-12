param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Version,
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot

if ($Version -notmatch '^\d+\.\d+\.\d+$') {
    throw "版本号必须是 x.y.z 三段数字，收到：$Version"
}

$utf8 = New-Object System.Text.UTF8Encoding($false)

function Read-Text([string]$Path) {
    [System.IO.File]::ReadAllText($Path, $utf8)
}

function Write-Text([string]$Path, [string]$Text) {
    if ($DryRun) { return }
    [System.IO.File]::WriteAllText($Path, $Text, $utf8)
}

# 只替换前 $Limit 处；$Build 收到 Match，必须自己拼最终文本
# （MatchEvaluator 的返回值是字面量，$1 / ${1} 不会展开，别用分组引用写法）
function Replace-Limited([string]$Text, [string]$Pattern, [scriptblock]$Build, [int]$Limit = 1) {
    $state = @{ n = 0 }
    return [regex]::Replace($Text, $Pattern, {
            param($m)
            if ($state.n -ge $Limit) { return $m.Value }
            $state.n++
            return (& $Build $m)
        })
}

# 1) 根 pom：只改 </parent> 之后第一个 <version>，parent 里的 Boot 版本和下面的 BOM、依赖版本一律不动
$rootPom = Join-Path $repoRoot "pom.xml"
$raw = Read-Text $rootPom
$parent = [regex]::Match($raw, '<parent>[\s\S]*?</parent>')
if (-not $parent.Success) { throw "根 pom 里找不到 <parent> 块：$rootPom" }
$head = $raw.Substring(0, $parent.Index + $parent.Length)
$tail = $raw.Substring($parent.Index + $parent.Length)
$oldVersion = ([regex]::Match($tail, '<version>(\d+\.\d+\.\d+)</version>')).Groups[1].Value
if (-not $oldVersion) { throw "根 pom 里找不到项目自身版本号：$rootPom" }

$pomBuilder = { param($m) "<version>$Version</version>" }
$tailNew = Replace-Limited $tail '<version>\d+\.\d+\.\d+</version>' $pomBuilder 1
Write-Text $rootPom ($head + $tailNew)
$changed = 1

# 2) 子模块 pom：只改等于旧版本号的那一处（都在 <parent> 块内）
$childBuilder = { param($m) "<version>$Version</version>" }
Get-ChildItem -Path $repoRoot -Recurse -Filter pom.xml -File |
    Where-Object { $_.FullName -notmatch '\\target\\' -and $_.FullName -ne $rootPom } |
    ForEach-Object {
        $text = Read-Text $_.FullName
        $new = Replace-Limited $text "<version>$([regex]::Escape($oldVersion))</version>" $childBuilder 1
        if ($new -ne $text) {
            Write-Text $_.FullName $new
            $changed++
        }
    }

# 3) 前端 package.json（1 处）与 package-lock.json（2 处）的顶层版本，其余依赖版本不动
$jsonBuilder = { param($m) $m.Groups[1].Value + $Version + $m.Groups[2].Value }
$jsonPattern = '("version"\s*:\s*")\d+\.\d+\.\d+(")'

$pkgPath = Join-Path $repoRoot "itxinfei-callcenter-admin-web\package.json"
$pkg = Read-Text $pkgPath
$pkgNew = Replace-Limited $pkg $jsonPattern $jsonBuilder 1
if ($pkgNew -ne $pkg) { Write-Text $pkgPath $pkgNew; $changed++ }

$lockPath = Join-Path $repoRoot "itxinfei-callcenter-admin-web\package-lock.json"
$lock = Read-Text $lockPath
$lockNew = Replace-Limited $lock $jsonPattern $jsonBuilder 2
if ($lockNew -ne $lock) { Write-Text $lockPath $lockNew; $changed++ }

# 4) README 徽章
$readmePath = Join-Path $repoRoot "README.md"
$readme = Read-Text $readmePath
$readmeNew = $readme -replace 'status-v\d+\.\d+\.\d+%20', "status-v$Version%20"
if ($readmeNew -ne $readme) { Write-Text $readmePath $readmeNew; $changed++ }

$mode = if ($DryRun) { "（演练，未写盘）" } else { "" }
Write-Host "版本 $oldVersion -> $Version，改动文件 $changed 个$mode"
Write-Host "改完必须核对：git diff -- pom.xml 与 package-lock.json 只该有版本号那几行变化"