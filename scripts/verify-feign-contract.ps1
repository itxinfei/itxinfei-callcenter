# Feign 契约对拍（静态源码对拍，无需起服务）。
#
# 背景：RCP 迁移后服务间调用仍是 OpenFeign；BOOT（单体）模式下 BootFeignConfig 会把 @FeignClient
# 的 JDK 代理换成"本地直调代理"，委托给容器里 implements 该接口的 @RestController —— 所以：
#   1) 本地直调类：签名一致性由「Controller implements Client」在编译期保证，运行期零 HTTP；
#      对拍只需确认每个 client 都有 implements 它的 @RestController，且类级 path 前缀一致。
#   2) 动态远程类（configuration=DynamicFeignConfig + contextId，按 serviceName 选实例发 HTTP）：
#      没有也不该有 implements，改为同 path 端点的方法级签名比对。
#   3) 两者都没有：BOOT 模式首次调用会抛 IllegalStateException，直接判 FAIL。
#
# 运行：pwsh -NoProfile -File scripts/verify-feign-contract.ps1 [-RepoRoot <仓库根>] [-Strict]
#   -Strict：动态远程类的签名差异按 FAIL 计（默认只报 WARN，便于先收口再收紧）
param(
    [string]$RepoRoot = "",
    [switch]$Strict
)

$ErrorActionPreference = "Stop"
# Windows 控制台默认 OEM 代码页会让中文输出变乱码，统一走 UTF-8
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

if ([string]::IsNullOrWhiteSpace($RepoRoot)) {
    $RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
}

function Normalize-Path([string]$p) {
    return "/" + ($p -replace "/+", "/" -replace "^\s*/" -replace "/\s*$").Trim("/")
}

function Warn-Record([string]$name, [string]$detail) {
    $script:warns++
    Write-Host "[WARN] $name — $detail" -ForegroundColor Yellow
}
function Fail-Record([string]$name, [string]$detail) {
    $script:failures++
    Write-Host "[FAIL] $name — $detail" -ForegroundColor Red
}
function Pass-Record([string]$name, [string]$detail) {
    $script:checks++
    Write-Host "[PASS] $name — $detail" -ForegroundColor Green
}

$script:checks = 0; $script:failures = 0; $script:warns = 0

# ---------- 1. 收集 @FeignClient 接口 ----------
$clientFiles = Get-ChildItem -Path $RepoRoot -Recurse -Filter *.java -File |
    Where-Object { $_.FullName -notmatch "\\target\\" -and $_.Name -notmatch "Fallback|FeignConfig" } |
    Where-Object { (Get-Content $_.FullName -Raw) -match "@FeignClient\s*\(" }

$clients = foreach ($f in $clientFiles) {
    $text = Get-Content $f.FullName -Raw
    $iface = if ($text -match "public\s+interface\s+(\w+)") { $Matches[1] } else { $f.BaseName }
    $service = if ($text -match "(?:value|name)\s*=\s*(?:AppConstant\.)?(\w+)") { $Matches[1] } else { "" }
    $path = if ($text -match "path\s*=\s*""([^""]+)""") { $Matches[1] } else { "/" }
    $ctx = if ($text -match "contextId\s*=\s*""([^""]+)""") { $Matches[1] } else { "" }
    $cfg = if ($text -match "configuration\s*=\s*([\w.]+)") { $Matches[1] } else { "" }
    # 方法签名：返回类型 + 方法名（供动态远程类做方法级比对）
    $methods = @{}
    foreach ($m in [regex]::Matches($text, "R<([^>]+)>\s+(\w+)\s*\(")) {
        $methods[$m.Groups[2].Value] = $m.Groups[1].Value
    }
    [pscustomobject]@{
        Interface = $iface
        File      = $f.FullName.Substring($RepoRoot.Length + 1)
        Service   = $service
        Path      = $path
        ContextId = $ctx
        Config    = $cfg
        IsDynamic = ($cfg -match "DynamicFeignConfig") -or ($ctx -ne "")
        Methods   = $methods
    }
}

# ---------- 2. 收集服务端实现（controller/api 下的 @RestController） ----------
$serverFiles = Get-ChildItem -Path $RepoRoot -Recurse -Filter *.java -File |
    Where-Object { $_.FullName -match "controller\\api\\" -and $_.FullName -notmatch "\\target\\" }

$servers = foreach ($f in $serverFiles) {
    $text = Get-Content $f.FullName -Raw
    if ($text -notmatch "@RestController") { continue }
    $cls = if ($text -match "public\s+class\s+(\w+)") { $Matches[1] } else { $f.BaseName }
    $impl = @()
    if ($text -match "implements\s+([^{\r\n]+)") {
        $impl = ($Matches[1] -split "," | ForEach-Object { ($_ -replace "\s.*", "").Trim() }) | Where-Object { $_ }
    }
    $reqMap = if ($text -match '@RequestMapping\s*\(\s*"([^"]+)"') { $Matches[1] } else { "/" }
    $methods = @{}
    foreach ($m in [regex]::Matches($text, "R<([^>]+)>\s+(\w+)\s*\(")) {
        $methods[$m.Groups[2].Value] = $m.Groups[1].Value
    }
    [pscustomobject]@{
        Class      = $cls
        File       = $f.FullName.Substring($RepoRoot.Length + 1)
        Implements = $impl
        Path       = $reqMap
        Methods    = $methods
    }
}

# ---------- 3. 逐 client 判定 ----------
foreach ($c in $clients) {
    $impl = $servers | Where-Object { $_.Implements -contains $c.Interface } | Select-Object -First 1

    if ($impl) {
        # 本地直调：类级 path 必须与 client 声明一致，否则请求会打错前缀
        if ((Normalize-Path $impl.Path) -ne (Normalize-Path $c.Path)) {
            Fail-Record $c.Interface ("本地直调实现 $($impl.Class) 的 @RequestMapping($($impl.Path)) 与 client path($($c.Path)) 不一致")
        } else {
            Pass-Record $c.Interface "本地直调 -> $($impl.Class)（$($impl.File)），path=$($c.Path)"
        }
        continue
    }

    # 未 implements：找同 path 的端点候选
    $endpoint = $servers | Where-Object { (Normalize-Path $_.Path) -eq (Normalize-Path $c.Path) } | Select-Object -First 1
    if (-not $endpoint) {
        Fail-Record $c.Interface "既无 implements 的实现类，也无同 path($($c.Path)) 端点；BOOT 模式首次调用会抛 IllegalStateException"
        continue
    }

    if ($c.IsDynamic) {
        # 动态远程：方法级签名比对（返回泛型 / 参数个数）
        $diffs = @()
        foreach ($name in $c.Methods.Keys) {
            if (-not $endpoint.Methods.ContainsKey($name)) {
                $diffs += "缺方法 $name"
                continue
            }
            if ($endpoint.Methods[$name] -ne $c.Methods[$name]) {
                $diffs += "$name 返回 R<$($c.Methods[$name])> vs R<$($endpoint.Methods[$name])>"
            }
        }
        if ($diffs.Count -gt 0) {
            # 返回类型可以直接比；参数个数与名称受泛型逗号影响不做机械判定，提示人工核对
            $detail = "动态远程端点 $($endpoint.Class)：$($diffs -join "；")；参数个数/名称请人工核对"
            if ($Strict) { Fail-Record $c.Interface $detail } else { Warn-Record $c.Interface $detail }
        } else {
            Pass-Record $c.Interface "动态远程 -> $($endpoint.Class)（$($endpoint.File)），方法签名一致"
        }
        continue
    }

    Fail-Record $c.Interface "无 implements 实现，且非动态远程配置；BOOT 模式首次调用会抛 IllegalStateException（端点候选 $($endpoint.Class)）"
}

# ---------- 4. 汇总 ----------
Write-Host ""
Write-Host "Feign 契约对拍：本地/远程通过 $script:checks 项，警告 $script:warns 项，失败 $script:failures 项（client 总数 $($clients.Count)）"
if ($script:failures -gt 0) { exit 1 }
