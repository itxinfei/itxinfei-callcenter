# aot-cache.ps1 —— JDK 25 AOT Cache 生成与启动耗时基准
# 依据：Spring Boot 4 官方 AOT Cache 文档（JDK 25+ 用 AOT Cache，JDK 24 及以下才用 CDS）
# 用法：
#   .\scripts\aot-cache.ps1 -Modules itxinfei-callcenter-gateway
#   .\scripts\aot-cache.ps1 -Modules itxinfei-callcenter-gateway,itxinfei-callcenter-boot,itxinfei-callcenter-aster
#   .\scripts\aot-cache.ps1 -Modules itxinfei-callcenter-boot -SkipBuild
#
# 前置：应用必须能在本机正常启动（能连上 192.168.20.88 的 MySQL / Redis / Nacos），
#       否则训练运行刷不到 context，脚本会如实报"基线超时"而不是假装成功。

param(
    [string[]]$Modules = @("itxinfei-callcenter-gateway"),
    [string]$JdkHome = "",
    [string]$MavenHome = "D:\devops\apache-maven-3.9.16",
    [int]$StartupTimeoutSec = 180,
    [switch]$SkipBuild,
    [switch]$KeepWork
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot

function Resolve-Jdk {
    if ($JdkHome) { if (Test-Path $JdkHome) { return $JdkHome } else { throw "JDK 不存在：$JdkHome" } }
    $candidates = @(
        "D:\Program Files\Java\jdk-25.0.5.1",
        "C:\Program Files\Java\latest\jdk-25"
    )
    foreach ($c in $candidates) { if (Test-Path (Join-Path $c "bin\java.exe")) { return $c } }
    throw "找不到 JDK 25，请用 -JdkHome 指定"
}

$jdk = Resolve-Jdk
$java = Join-Path $jdk "bin\java.exe"
$mvn = Join-Path $MavenHome "bin\mvn.cmd"
if (-not (Test-Path $mvn)) { throw "Maven 不存在：$mvn" }
$env:JAVA_HOME = $jdk

Write-Host "JDK: $jdk" -ForegroundColor Cyan
Write-Host "Maven: $mvn" -ForegroundColor Cyan

# 验证 AOT 参数可用（JDK 25 才有 AOTCache）
$flags = & $java -XX:+PrintFlagsFinal -version 2>&1 | Select-String -Pattern 'AOTCache '
if (-not $flags) { throw "当前 JDK 不支持 AOTCache（需要 JDK 25+）" }

$rows = @()

foreach ($module in $Modules) {
    $moduleDir = Join-Path $repoRoot $module
    if (-not (Test-Path $moduleDir)) { Write-Host "[跳过] 模块不存在：$module" -ForegroundColor Yellow; continue }

    Write-Host "`n===== $module =====" -ForegroundColor Green

    if (-not $SkipBuild) {
        Write-Host "[1/5] 打包 $module ..." -ForegroundColor Cyan
        Push-Location $repoRoot
        try {
            & $mvn -B -o -pl $module -am -DskipTests package 2>&1 | Select-String -Pattern 'BUILD SUCCESS|BUILD FAILURE' | ForEach-Object { $_.Line.Trim() }
            if ($LASTEXITCODE -ne 0) { throw "打包失败：$module" }
        } finally { Pop-Location }
    }

    $jar = Get-ChildItem (Join-Path $moduleDir "target") -Filter "*-exec.jar" -ErrorAction SilentlyContinue |
           Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $jar) { throw "找不到 $module/target/*-exec.jar（确认模块用了 spring-boot-maven-plugin）" }

    $work = Join-Path (Join-Path $moduleDir "target") "aot-work"
    if (Test-Path $work) { Remove-Item $work -Recurse -Force }
    New-Item -ItemType Directory -Path $work -Force | Out-Null

    Write-Host "[2/5] 解压为提取布局（AOT Cache 必须用解压形式）..." -ForegroundColor Cyan
    & $java "-Djarmode=tools" -jar $jar.FullName extract --destination $work 2>&1 | Out-Null
    $thinJar = Get-ChildItem $work -Filter "*.jar" | Select-Object -First 1
    if (-not $thinJar) { throw "解压失败：$work 下没有启动 jar" }

    $outLog = Join-Path $work "run.out"
    $errLog = Join-Path $work "run.err"

    function Measure-Startup {
        param([string[]]$ExtraArgs, [string]$Tag)
        Remove-Item $outLog, $errLog -ErrorAction SilentlyContinue
        $javaArgs = @($ExtraArgs) + @("-Dspring.context.exit=onRefresh", "-Dserver.port=0", "-jar", $thinJar.Name)
        $sw = [Diagnostics.Stopwatch]::StartNew()
        $p = Start-Process -FilePath $java -ArgumentList $javaArgs -WorkingDirectory $work `
             -RedirectStandardOutput $outLog -RedirectStandardError $errLog -NoNewWindow -PassThru
        $exited = $p.WaitForExit($StartupTimeoutSec * 1000)
        $sw.Stop()
        if (-not $exited) {
            Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue
            return [pscustomobject]@{ Tag = $Tag; Seconds = $null; Status = "超时($StartupTimeoutSec s)" }
        }
        $status = if ($p.ExitCode -eq 0) { "完成" } else { "退出码 $($p.ExitCode)" }
        return [pscustomobject]@{ Tag = $Tag; Seconds = [math]::Round($sw.Elapsed.TotalSeconds, 2); Status = $status }
    }

    Write-Host "[3/5] 基线：无缓存启动计时 ..." -ForegroundColor Cyan
    $baseline = Measure-Startup -ExtraArgs @() -Tag "baseline"

    Write-Host "[4/5] 训练运行，生成 app.aot ..." -ForegroundColor Cyan
    $aotFile = Join-Path $work "app.aot"
    Remove-Item $aotFile -ErrorAction SilentlyContinue
    $train = Measure-Startup -ExtraArgs @("-XX:AOTCacheOutput=$aotFile") -Tag "train"
    $aotOk = Test-Path $aotFile
    $aotSizeMb = if ($aotOk) { [math]::Round((Get-Item $aotFile).Length / 1MB, 1) } else { 0 }

    $cached = $null
    if ($aotOk) {
        Write-Host "[5/5] 加载 AOT Cache 复跑计时 ..." -ForegroundColor Cyan
        $cached = Measure-Startup -ExtraArgs @("-XX:AOTCache=$aotFile") -Tag "aot"
    } else {
        Write-Host "训练未产出 app.aot，跳过复跑。先修启动问题。" -ForegroundColor Yellow
    }

    $speedup = if ($baseline.Seconds -and $cached.Seconds -and $cached.Seconds -gt 0) {
        [math]::Round(($baseline.Seconds - $cached.Seconds) / $baseline.Seconds * 100, 1)
    } else { $null }

    $rows += [pscustomobject]@{
        Module = $module
        BaselineSec = $baseline.Seconds
        AotSec = if ($cached) { $cached.Seconds } else { $null }
        GainPct = $speedup
        AotSizeMb = $aotSizeMb
        BaselineStatus = $baseline.Status
        AotStatus = if ($cached) { $cached.Status } else { "未生成" }
    }

    if (-not $KeepWork) {
        # 只保留 aot 文件供 jib 打包用，其余临时产物清掉
        Get-ChildItem $work -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -ne "app.aot" } | Remove-Item -Recurse -Force
    }
}

Write-Host "`n===== 结果 =====" -ForegroundColor Green
$rows | Format-Table -AutoSize | Out-String | Write-Host

$report = Join-Path $repoRoot "target\aot-report.md"
New-Item -ItemType Directory -Path (Split-Path -Parent $report) -Force | Out-Null
$md = @("# AOT Cache 实测报告", "", "生成时间：$(Get-Date -Format 'yyyy-MM-dd HH:mm')", "", "| 模块 | 基线(s) | AOT(s) | 提升 | AOT 大小(MB) | 状态 |", "|---|---|---|---|---|---|")
foreach ($r in $rows) {
    $md += "| $($r.Module) | $($r.BaselineSec) | $($r.AotSec) | $(if($r.GainPct){"$($r.GainPct)%"}else{"-"}) | $($r.AotSizeMb) | $($r.BaselineStatus) / $($r.AotStatus) |"
}
$md -join "`n" | Out-File -FilePath $report -Encoding utf8
Write-Host "报告：$report" -ForegroundColor Cyan

if ($rows | Where-Object { $_.BaselineStatus -ne "完成" }) {
    Write-Host "`n注意：有模块基线启动未完成。AOT Cache 只优化 JVM 层，不会修外部依赖（Nacos/MySQL/Redis）握手慢的问题。" -ForegroundColor Yellow
    Write-Host "先看 target\aot-work\run.out / run.err 与 logs\ 目录定位卡点，再重跑。" -ForegroundColor Yellow
}
