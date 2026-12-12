param(
    [string]$Version = "",
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$serverRoot = $repoRoot
$webRoot = Join-Path $repoRoot "itxinfei-callcenter-admin-web"
$releaseRoot = Join-Path $repoRoot "release"
$jar = Join-Path $serverRoot "itxinfei-callcenter-boot\target\itxinfei-callcenter-boot-exec.jar"
$webDist = Join-Path $webRoot "dist"
$appYml = Join-Path $serverRoot "itxinfei-callcenter-boot\src\main\resources\application.yml"

if (-not $SkipBuild) {
    & (Join-Path $PSScriptRoot "build.ps1")
    if ($LASTEXITCODE -ne 0) {
        throw "构建失败，停止打包。"
    }
}

foreach ($path in @($jar, (Join-Path $webDist "index.html"), $appYml)) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "缺少打包输入：$path"
    }
}

if (-not $Version) {
    $Version = Get-Date -Format "yyyyMMdd-HHmm"
}
$stage = Join-Path $releaseRoot "itxinfei-callcenter-$Version"
if (Test-Path -LiteralPath $stage) {
    Remove-Item -LiteralPath $stage -Recurse -Force
}
New-Item -ItemType Directory -Path (Join-Path $stage "app") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage "config") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage "web") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage "sql\base") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage "sql\itxinfei-callcenter") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage "docs") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage "bin") -Force | Out-Null

Copy-Item -LiteralPath $jar -Destination (Join-Path $stage "app\itxinfei-callcenter-app.jar")
Copy-Item -LiteralPath $appYml -Destination (Join-Path $stage "config\application.yml")
Copy-Item -Path (Join-Path $webDist "*") -Destination (Join-Path $stage "web") -Recurse -Force
Copy-Item -Path (Join-Path $serverRoot "sql\base\*") -Destination (Join-Path $stage "sql\base") -Recurse -Force
Get-ChildItem -LiteralPath (Join-Path $repoRoot "sql") -File -Filter "*.sql" | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $stage "sql\itxinfei-callcenter")
}
Copy-Item -Path (Join-Path $repoRoot "docs\*.md") -Destination (Join-Path $stage "docs")
Copy-Item -LiteralPath (Join-Path $repoRoot "README.md") -Destination (Join-Path $stage "README.md")

$startPs1 = @'
param(
    [string]$JavaHome = "",
    [int]$Port = 9999
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (-not $JavaHome) { $JavaHome = $env:JAVA_HOME }
if (-not $JavaHome) { throw "Set JAVA_HOME or pass -JavaHome." }
$java = Join-Path $JavaHome "bin\java.exe"
if (-not (Test-Path -LiteralPath $java)) { throw "java.exe not found: $java" }
Push-Location $root
try {
    & $java -jar "app\itxinfei-callcenter-app.jar" "--server.port=$Port" "--spring.config.additional-location=optional:file:./config/"
} finally {
    Pop-Location
}
'@
Set-Content -LiteralPath (Join-Path $stage "bin\start.ps1") -Value $startPs1 -Encoding UTF8

$startBat = @'
@echo off
setlocal
cd /d "%~dp0.."
if "%JAVA_HOME%"=="" (
  echo Please set JAVA_HOME first.
  exit /b 1
)
"%JAVA_HOME%\bin\java.exe" -jar app\itxinfei-callcenter-app.jar --server.port=9999 --spring.config.additional-location=optional:file:./config/
'@
Set-Content -LiteralPath (Join-Path $stage "bin\start.bat") -Value $startBat -Encoding ASCII

$stopPs1 = @'
param([int]$Port = 9999)
$conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
if (-not $conn) { Write-Host "port $Port is not listening"; exit 0 }
$pidList = @($conn | Select-Object -ExpandProperty OwningProcess -Unique)
foreach ($id in $pidList) {
    $p = Get-Process -Id $id -ErrorAction SilentlyContinue
    if ($p) { Stop-Process -Id $id -Force; Write-Host "stopped PID=$id $($p.ProcessName)" }
}
'@
Set-Content -LiteralPath (Join-Path $stage "bin\stop.ps1") -Value $stopPs1 -Encoding UTF8

$deployDoc = @'
# 心飞呼叫部署包

## 目录

- `app/itxinfei-callcenter-app.jar`：后端可执行 JAR
- `config/application.yml`：外部配置，优先级高于 JAR 内配置
- `web/`：前端静态产物
- `sql/base/`：底座建库脚本
- `sql/itxinfei-callcenter/`：呼叫中心业务表与增量迁移
- `bin/start.ps1`、`bin/start.bat`、`bin/stop.ps1`

## 部署步骤

1. 安装 JDK 25、MySQL 8.4.13、Redis 8.10.3；需要话务时再装 Asterisk 22。
2. 建库并导入 SQL：先 `sql/base`（底座，必导），再 `sql/itxinfei-callcenter`。
   - `itxinfei-callcenter-db-call-center*.sql` 是全量建表脚本，**全新环境必导一次**（幂等 `IF NOT EXISTS`）；
   - 其余 `itxinfei-callcenter-db-*.sql` 是按版本累积的增量迁移，**升级对应版本时才按需执行**，不要全量倒腾；
   - `itxinfei-callcenter-db-menu-pages-*.sql` 决定侧栏菜单可见性，缺它页面几乎全空，**换环境必导**。
3. 修改 `config/application.yml` 中的 MySQL、Redis 与外部服务配置。
4. 设置环境变量（至少数据库密码、AI Key），例如：

```powershell
$env:DB_MASTER_PASSWORD = "你的密码"
$env:DB_ASTERISK_PASSWORD = "你的密码"
$env:DASHSCOPE_API_KEY = "你的 Key"
$env:DEEPSEEK_API_KEY = "你的 Key"
```

5. 启动后端：

```powershell
.\bin\start.ps1 -JavaHome "C:\Program Files\Java\jdk-25"
```

6. 用 Nginx 或其他静态服务发布 `web/`，并把 `/api` 反向代理到 `http://127.0.0.1:9999`。

```nginx
location / {
    root /opt/itxinfei-callcenter/web;
    try_files $uri $uri/ /index.html;
}
location /api/ {
    proxy_pass http://127.0.0.1:9999/;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
```

默认后端地址 `http://127.0.0.1:9999`。生产环境不要把数据库密码、AI Key 写进仓库。

## 从旧版升级

本包把 Java 包名从 `com.itxinfei.smart` 迁到了 `com.itxinfei.callcenter`。如果目标环境的 Redis 里还有旧版缓存，首次启动前先清空应用使用的 Redis 库；否则登录会因旧 Kryo 数据无法反序列化而返回 500：

```powershell
redis-cli -h 127.0.0.1 -p 6379 -a 你的密码 FLUSHDB
```

MySQL 业务数据不需要迁移。全新部署没有旧缓存时，可以跳过这一步。
'@
Set-Content -LiteralPath (Join-Path $stage "DEPLOY.md") -Value $deployDoc -Encoding UTF8

$commit = (& git -C $repoRoot rev-parse --short HEAD 2>$null)
$versionText = @(
    "version=$Version",
    "commit=$commit",
    "built_at=$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')",
    "jdk=25",
    "node=$(node --version 2>$null)",
    "maven=3.9.16"
)
Set-Content -LiteralPath (Join-Path $stage "VERSION.txt") -Value $versionText -Encoding UTF8

$zip = Join-Path $releaseRoot "itxinfei-callcenter-$Version.zip"
if (Test-Path -LiteralPath $zip) { Remove-Item -LiteralPath $zip -Force }
Compress-Archive -LiteralPath $stage -DestinationPath $zip -CompressionLevel Optimal
Write-Host "部署包：$zip" -ForegroundColor Green
Write-Host ("大小：{0:N1} MB" -f ((Get-Item $zip).Length / 1MB)) -ForegroundColor Green
Remove-Item -LiteralPath $stage -Recurse -Force
