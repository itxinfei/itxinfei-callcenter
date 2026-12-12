<#
.SYNOPSIS
    itxinfei-callcenter 业务主线单元测试一键跑。

.DESCRIPTION
    默认跑本轮修的三条业务缺陷对应的用例：
      - SeatQueueAvailabilityTest      坐席状态 → queue_members.paused 联动
      - CallRecordRecorderTest         外呼通话记录（拨号落库 + 挂机收尾）
      - SeatStatusSyncListenerTest     坐席通话状态扫描（通道快照解析 + 话后处理回收）

    结果同时打到控制台和 logs/unit-test-<时间>.log。下面三种情况退出码都是 1：
    有用例失败、构建失败、预期用例没产出报告（防止"没真正跑"却看起来通过）。

    默认先 clean 再跑。这个仓库的增量编译会留脏 class（旧签名 class 顶新源码、
    主类目录缺文件导致 NoClassDefFoundError），都遇到过，clean 一次换可靠值得。

.PARAMETER All
    跑整个 itxinfei-callcenter-aster 模块的全部测试，不限于默认三组。

.PARAMETER Tests
    指定测试类名，逗号分隔。默认是上面三组。

.PARAMETER Fast
    跳过 clean 用增量构建；构建失败会自动 clean 重试一次。

.PARAMETER Online
    联网构建（去掉 -o）。本地依赖齐全时默认离线，快一截。

.EXAMPLE
    pwsh scripts/test/biz-tests.ps1

.EXAMPLE
    pwsh scripts/test/biz-tests.ps1 -All

.EXAMPLE
    pwsh scripts/test/biz-tests.ps1 -Tests CallRecordRecorderTest -Fast
#>
param(
    [switch]$All,
    [string[]]$Tests,
    [switch]$Fast,
    [switch]$Online,
    [string]$Module = "itxinfei-callcenter-aster"
)

$ErrorActionPreference = "Stop"

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$defaultTests = @("SeatQueueAvailabilityTest", "CallRecordRecorderTest", "SeatStatusSyncListenerTest")
if (-not $All -and (-not $PSBoundParameters.ContainsKey('Tests') -or $null -eq $Tests -or $Tests.Count -eq 0)) {
    $Tests = $defaultTests
}

$mvn = (Get-Command mvn -ErrorAction SilentlyContinue | Select-Object -First 1).Source
if (-not $mvn) {
    $mvn = @('D:\devops\apache-maven-3.9.16\bin\mvn.cmd', 'C:\devops\apache-maven-3.9.16\bin\mvn.cmd') |
        Where-Object { Test-Path $_ } | Select-Object -First 1
}
if (-not $mvn) { throw "找不到 mvn：请把 Maven 加进 PATH，或改脚本里的候选路径" }

$reportDir = Join-Path $repo "$Module\target\surefire-reports"

$commonArgs = @('-pl', $Module, '-am')
if (-not $All) {
    $commonArgs += "-Dtest=$($Tests -join ',')"
    $commonArgs += '-DfailIfNoTests=false'
    $commonArgs += '-Dsurefire.failIfNoSpecifiedTests=false'
}
if (-not $Online) { $commonArgs += '-o' }

$logDir = Join-Path $repo 'logs'
if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }
$log = Join-Path $logDir "unit-test-$(Get-Date -Format 'yyyyMMdd-HHmmss').log"

Write-Host ""
Write-Host "仓库   : $repo" -ForegroundColor DarkGray
Write-Host "模块   : $Module" -ForegroundColor DarkGray
Write-Host "范围   : $(if ($All) { '模块全部用例' } else { $Tests -join ', ' })" -ForegroundColor DarkGray
Write-Host "日志   : $log" -ForegroundColor DarkGray
Write-Host ""

function Invoke-Build {
    param([bool]$withClean)
    if (Test-Path $reportDir) { Remove-Item $reportDir -Recurse -Force }
    $goals = if ($withClean) { @('clean', 'test') } else { @('test') }
    $all = $commonArgs + $goals
    & $mvn @all 2>&1 | Tee-Object -FilePath $log -Append
    $script:lastBuildCode = $LASTEXITCODE
}

Invoke-Build -withClean:(-not $Fast)
if ($Fast -and $script:lastBuildCode -ne 0) {
    Write-Host ""
    Write-Host "增量构建失败，按脏 class 处理，clean 后重试一次" -ForegroundColor Yellow
    Invoke-Build -withClean $true
}
$buildCode = $script:lastBuildCode

$rows = @()
if (Test-Path $reportDir) {
    foreach ($report in Get-ChildItem -Path $reportDir -Filter '*.txt') {
        $text = Get-Content $report.FullName -Raw -Encoding utf8
        if ($text -match 'Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)') {
            $rows += [pscustomobject]@{
                Class = ($report.BaseName -split '\.')[-1]
                Run   = [int]$Matches[1]
                Fail  = [int]$Matches[2]
                Error = [int]$Matches[3]
                Skip  = [int]$Matches[4]
                Bad   = (([int]$Matches[2] + [int]$Matches[3]) -gt 0)
            }
        }
    }
}

Write-Host ""
if ($rows.Count -gt 0) {
    $rows | Sort-Object Class | Format-Table Class, Run, Fail, Error, Skip -AutoSize | Out-String | Write-Host
    $total = ($rows | Measure-Object Run -Sum).Sum
    $bad = ($rows | Where-Object { $_.Bad }).Count
    $color = if ($bad -eq 0 -and $buildCode -eq 0) { 'Green' } else { 'Red' }
    Write-Host ("合计 {0} 个用例，失败类 {1} 个，构建退出码 {2}" -f $total, $bad, $buildCode) -ForegroundColor $color
} else {
    Write-Host "没有产出任何测试报告，测试没跑到" -ForegroundColor Red
}

# 预期用例必须真的有报告：以前踩过构建失败被过滤条件吃掉、拿着旧 jar 反复"验证"的坑
$missing = @()
if (-not $All) {
    foreach ($name in $Tests) {
        if (-not ($rows.Class -contains $name)) { $missing += $name }
    }
}
foreach ($name in $missing) {
    Write-Host "[MISS] $name 没有产出报告，可能没真正执行" -ForegroundColor Red
}

Write-Host ""
if ($buildCode -ne 0 -or $missing.Count -gt 0) {
    Write-Host "结果：失败。完整输出见 $log" -ForegroundColor Red
    exit 1
}
Write-Host "结果：全部通过。" -ForegroundColor Green
exit 0
