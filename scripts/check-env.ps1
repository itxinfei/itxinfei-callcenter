param(
    [string]$BasePath = "D:\MyCode\SmartCall",
    [string]$JdkHome = "D:\Program Files\Java\jdk-25.0.3",
    [string]$MavenHome = "D:\devops\apache-maven-3.9.16",
    [string]$NodeHome = ""
)

$ErrorActionPreference = "Continue"
$repoRoot = Split-Path -Parent $PSScriptRoot
$results = @()
$failCount = 0
$warnCount = 0

function Add-Result([string]$Level, [string]$Item, [string]$Detail) {
    $script:results += [pscustomobject]@{ Level = $Level; Item = $Item; Detail = $Detail }
    if ($Level -eq "FAIL") { $script:failCount++ }
    if ($Level -eq "WARN") { $script:warnCount++ }
}

function Test-TcpPort([int]$Port, [int]$TimeoutMs = 800) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect("127.0.0.1", $Port, $null, $null)
        if ($async.AsyncWaitHandle.WaitOne($TimeoutMs)) {
            $client.EndConnect($async)
            return $true
        }
        return $false
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

function Test-PathRequired([string]$Path, [string]$Label) {
    if (Test-Path -LiteralPath $Path) {
        Add-Result "PASS" $Label $Path
    } else {
        Add-Result "FAIL" $Label "缺少：$Path"
    }
}

Write-Host "心飞呼叫 · 环境自检" -ForegroundColor Cyan
Write-Host "仓库：$repoRoot"
Write-Host "底座：$BasePath"
Write-Host ""

Test-PathRequired (Join-Path $JdkHome "bin\java.exe") "JDK 25"
Test-PathRequired (Join-Path $MavenHome "bin\mvn.cmd") "Maven 3.9.x"
Test-PathRequired (Join-Path $BasePath "smart-boot\pom.xml") "底座 smart-boot/pom.xml"
Test-PathRequired (Join-Path $BasePath "smart-aster\src\main\java\com\qidiangk\smart\aster\constants\TaskStatusEnum.java") "底座 TaskStatusEnum"
Test-PathRequired (Join-Path $BasePath "smart-aster\src\main\java\com\qidiangk\smart\aster\handler\AgiHandler.java") "底座 AgiHandler"

$patchRoot = Join-Path $repoRoot "xfhj-call-server\smart-aster\src\main\java"
if (Test-Path -LiteralPath $patchRoot) {
    $patchCount = (Get-ChildItem -LiteralPath $patchRoot -Recurse -File -Filter "*.java").Count
    if ($patchCount -ge 100) {
        Add-Result "PASS" "补丁文件数" "$patchCount 个 Java 文件"
    } else {
        Add-Result "WARN" "补丁文件数" "只有 $patchCount 个，确认补丁目录完整"
    }
} else {
    Add-Result "FAIL" "补丁目录" "缺少：$patchRoot"
}

$webRoot = Join-Path $repoRoot "xfhj-admin-web"
Test-PathRequired (Join-Path $webRoot "package.json") "管理端 package.json"

$appYml = Join-Path $BasePath "smart-boot\src\main\resources\application.yml"
if (Test-Path -LiteralPath $appYml) {
    $yml = Get-Content -LiteralPath $appYml -Raw
    if ($yml -match 'port:\s*\$\{ASTERISK_MEDIA_HOST:') {
        Add-Result "FAIL" "AudioSocket 端口变量" "application.yml 把 ASTERISK_MEDIA_HOST 当端口用，必须改为 ASTERISK_MEDIA_PORT"
    } else {
        Add-Result "PASS" "AudioSocket 端口变量" "未发现主机变量误用"
    }
} else {
    Add-Result "FAIL" "application.yml" "缺少：$appYml"
}

$extConf = Join-Path $BasePath "script\asterisk\image\conf\extensions.conf"
if (Test-Path -LiteralPath $extConf) {
    $conf = Get-Content -LiteralPath $extConf -Raw
    if ($conf -match 'call\.agi\?type=1' -and $conf -notmatch 'routeId') {
        Add-Result "WARN" "呼入 routeId" "extensions.conf 未传 routeId，AGI 只能在代码里按 call_route 兜底"
    } else {
        Add-Result "PASS" "呼入 routeId" "拨号计划已显式传 routeId"
    }
} else {
    Add-Result "WARN" "extensions.conf" "缺少：$extConf（不使用内置镜像时可忽略）"
}

if (Get-Command git -ErrorAction SilentlyContinue) {
    Push-Location $BasePath
    try {
        $head = (& git rev-parse --short HEAD 2>$null)
        $dirty = (& git status --porcelain 2>$null)
        if ($LASTEXITCODE -ne 0) {
            Add-Result "WARN" "底座 Git" "无法读取版本，确认目录是 Git 仓库"
        } elseif ($dirty) {
            $changed = ($dirty -split "`n" | Where-Object { $_ -ne "" }).Count
            Add-Result "WARN" "底座工作区" "HEAD=$head，有 $changed 个未提交改动；构建结果只能算本地验证"
        } else {
            Add-Result "PASS" "底座工作区" "HEAD=$head，工作区干净"
        }
    } finally {
        Pop-Location
    }
} else {
    Add-Result "WARN" "Git" "未安装 git，无法记录底座版本"
}

$ports = @(
    @{ Port = 3306; Name = "MySQL" },
    @{ Port = 6379; Name = "Redis" },
    @{ Port = 5038; Name = "AMI" },
    @{ Port = 4573; Name = "AGI" },
    @{ Port = 8091; Name = "AudioSocket" },
    @{ Port = 9999; Name = "后端" }
)
foreach ($item in $ports) {
    if (Test-TcpPort $item.Port) {
        Add-Result "PASS" "$($item.Name) $($item.Port)" "可连接"
    } else {
        Add-Result "WARN" "$($item.Name) $($item.Port)" "未监听；未启动或未安装"
    }
}

Write-Host ""
$results | Format-Table -AutoSize | Out-String | Write-Host

Write-Host "结果：FAIL=$failCount  WARN=$warnCount  PASS=$(($results | Where-Object { $_.Level -eq 'PASS' }).Count)" -ForegroundColor $(if ($failCount -gt 0) { "Red" } elseif ($warnCount -gt 0) { "Yellow" } else { "Green" })

if ($failCount -gt 0) {
    exit 1
}
