# dependency-audit.ps1 —— 多模块依赖体检（冲突 / 未使用声明 / 未声明使用）
# 作用：把"依赖臃肿"从人工排查变成一条命令，可挂 CI 做门禁。
#
# 用法：
#   .\scripts\dependency-audit.ps1                       # 全量诊断，只出报告
#   .\scripts\dependency-audit.ps1 -Only gateway,boot    # 只查指定模块（模块名关键字）
#   .\scripts\dependency-audit.ps1 -FailOnConflict       # 有冲突/重复类即退出码 1（CI 用）
#
# 注意：maven-dependency-plugin 必须 3.9.0+，3.7.0 在 JDK 25 下报
#       Unsupported class file major version 69。

param(
    [string[]]$Only = @(),
    [string]$MavenHome = "D:\devops\apache-maven-3.9.16",
    [string]$JdkHome = "C:\Program Files\Java\latest\jdk-25",
    [switch]$FailOnConflict,
    [string]$PluginVersion = "3.9.0"
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$mvn = Join-Path $MavenHome "bin\mvn.cmd"
if (-not (Test-Path $mvn)) { throw "Maven 不存在：$mvn" }
if (Test-Path $JdkHome) { $env:JAVA_HOME = $JdkHome }

$work = Join-Path $repoRoot "target\dependency-audit"
if (Test-Path $work) { Remove-Item $work -Recurse -Force }
New-Item -ItemType Directory -Path $work -Force | Out-Null

# 常见误报白名单：自动配置 / SPI / 反射加载 / 编译期注解 / 运行期替换实现
$warnWhitelist = @(
    'spring-boot-', 'spring-cloud-', 'spring-', 'jakarta.', 'jpower-core-',
    'nacos-', 'mybatis-flex-', 'jackson-', 'lombok', 'knife4j', 'springdoc-',
    'mysql-connector', 'HikariCP', 'druid', 'sharding', 'seata', 'spring-boot-admin',
    'micrometer', 'logback', 'slf4j', 'log4j', 'hutool', 'fastjson', 'gson',
    'commons-', 'guava', 'jsqlparser', 'druid-spring'
)

Write-Host "[1/2] 生成依赖树（verbose，含冲突/被降版信息）..." -ForegroundColor Cyan
$treeArgs = @("-B", "-o", "dependency:tree", "-Dverbose", "-DoutputType=text",
              "-DoutputFile=$work\tree-all.txt", "-DappendOutput=true",
              "-Dstyle.color=never")
$treeOut = & $mvn @treeArgs 2>&1 | Out-String
$treeFile = Join-Path $work "tree-all.txt"
if (-not (Test-Path $treeFile)) {
    # 单文件模式在部分版本不聚合，退化为逐模块抓 stdout
    $treeOut | Out-File -FilePath $treeFile -Encoding utf8
}

Write-Host "[2/2] 分析未使用声明 / 未声明使用 ..." -ForegroundColor Cyan
$analyzeArgs = @("-B", "-o", "org.apache.maven.plugins:maven-dependency-plugin:$PluginVersion`:analyze",
                 "-DoutputFile=$work\analyze.txt", "-DignoreNonCompile=true", "-Dstyle.color=never")
$analyzeOut = & $mvn @analyzeArgs 2>&1 | Out-String
$analyzeFile = Join-Path $work "analyze.txt"
if (-not (Test-Path $analyzeFile)) { $analyzeOut | Out-File -FilePath $analyzeFile -Encoding utf8 }

# ---- 解析：冲突与被降版 ----
$conflicts = @()
if (Test-Path $treeFile) {
    $conflicts = Get-Content $treeFile -Encoding utf8 |
        Where-Object { $_ -match 'omitted for conflict' -or $_ -match 'version managed from' } |
        ForEach-Object { ($_ -replace '\s+', ' ').Trim() } |
        Sort-Object -Unique
}

# ---- 解析：analyze 报告 ----
$unusedDeclared = @()
$usedUndeclared = @()
if (Test-Path $analyzeFile) {
    $lines = Get-Content $analyzeFile -Encoding utf8
    $section = ""
    foreach ($l in $lines) {
        if ($l -match 'Unused declared dependencies') { $section = "unused"; continue }
        if ($l -match 'Used undeclared dependencies') { $section = "used"; continue }
        if ($l -match 'Non-compile-scoped') { $section = "other"; continue }
        if ($l -match '^\s*-\s+') {
            $coord = ($l -replace '^\s*-\s+', '').Trim()
            $isWhite = $false
            foreach ($w in $warnWhitelist) { if ($coord -like "*$w*") { $isWhite = $true; break } }
            if ($section -eq "unused" -and -not $isWhite) { $unusedDeclared += $coord }
            if ($section -eq "used" -and -not $isWhite) { $usedUndeclared += $coord }
        }
    }
}

$report = Join-Path $work "report.md"

# ---- 打包体积画像：看每个可执行包的 BOOT-INF/lib 都被谁占满了 ----
Write-Host "[3/3] 打包体积画像 ..." -ForegroundColor Cyan
Add-Type -AssemblyName System.IO.Compression.FileSystem
$jarStats = @()
$jars = Get-ChildItem -Path $repoRoot -Recurse -Filter '*-exec.jar' -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -notmatch '\\target\\target\\' }
foreach ($j in $jars) {
    try {
        $z = [IO.Compression.ZipFile]::OpenRead($j.FullName)
        $libs = $z.Entries | Where-Object { $_.FullName -like 'BOOT-INF/lib/*' -and $_.Name -ne '' }
        $libSum = ($libs | Measure-Object Length -Sum).Sum
        $top = ($libs | Sort-Object Length -Descending | Select-Object -First 5 |
                ForEach-Object { "{0} {1:N1}MB" -f $_.Name, ($_.Length / 1MB) }) -join " / "
        $jarStats += [pscustomobject]@{
            Module   = $j.Directory.Parent.Name
            SizeMb   = [math]::Round($j.Length / 1MB, 1)
            LibMb    = [math]::Round($libSum / 1MB, 1)
            SelfMb   = [math]::Round(($j.Length - $libSum) / 1MB, 1)
            LibCount = $libs.Count
            Top5     = $top
        }
        $z.Dispose()
    } catch { Write-Host "  读取失败：$($j.FullName)" -ForegroundColor Yellow }
}

$md = @(
    "# 依赖体检报告",
    "",
    "生成时间：$(Get-Date -Format 'yyyy-MM-dd HH:mm')",
    "",
    "## 版本冲突 / 被传递依赖降版（$($conflicts.Count) 条）",
    "",
    '```',
    ($(if ($conflicts.Count) { $conflicts -join "`n" } else { "无" })),
    '```',
    "",
    "## 声明了但没用到（已滤白名单，$($unusedDeclared.Count) 条）",
    "",
    '```',
    ($(if ($unusedDeclared.Count) { $unusedDeclared -join "`n" } else { "无" })),
    '```',
    "",
    "## 用到但没声明（已滤白名单，$($usedUndeclared.Count) 条）",
    "",
    '```',
    ($(if ($usedUndeclared.Count) { $usedUndeclared -join "`n" } else { "无" })),
    '```',
    "",
    "## 打包体积画像（依赖体积 vs 自身代码）",
    "",
    "| 模块 | 包体(MB) | 依赖(MB) | 自身(MB) | 依赖数 | Top5 依赖 |",
    "|---|---|---|---|---|---|"
)
foreach ($s in ($jarStats | Sort-Object SizeMb -Descending)) {
    $md += "| $($s.Module) | $($s.SizeMb) | $($s.LibMb) | $($s.SelfMb) | $($s.LibCount) | $($s.Top5) |"
}
$md += @(
    "",
    "原始文件：tree-all.txt（全量依赖树）、analyze.txt（插件原始输出）"
)
$md -join "`n" | Out-File -FilePath $report -Encoding utf8

Write-Host "`n结果：" -ForegroundColor Green
Write-Host ("  冲突/被降版 : " + $conflicts.Count) -ForegroundColor $(if ($conflicts.Count) { "Yellow" } else { "Green" })
Write-Host ("  未使用声明  : " + $unusedDeclared.Count) -ForegroundColor $(if ($unusedDeclared.Count) { "Yellow" } else { "Green" })
Write-Host ("  未声明使用  : " + $usedUndeclared.Count) -ForegroundColor $(if ($usedUndeclared.Count) { "Yellow" } else { "Green" })
Write-Host "报告：$report" -ForegroundColor Cyan

if ($FailOnConflict -and $conflicts.Count -gt 0) {
    Write-Host "门禁失败：存在版本冲突/被降版依赖。" -ForegroundColor Red
    exit 1
}
exit 0
