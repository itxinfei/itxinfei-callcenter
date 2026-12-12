# 网页点击拨号桥：把号码交给本机 MicroSIP（唯一基线见 docs/17 §2.8）
# 用法一（自定义协议）：注册 itxinfei-callcenter-dial:// 后，页面点 itxinfei-callcenter-dial:13800138000
# 用法二（命令行/调试）：.\dial-microsip.ps1 -Uri 13800138000
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Uri
)

$ErrorActionPreference = 'Stop'

# 换 MicroSIP 路径只改这一处，别指向别的副本
$MicroSipExe = 'D:\MyCode\itxinfei-callcenter\docs\MicroSIP-3.23.6\MicroSIP.exe'

$raw = $Uri -replace '^(itxinfei-callcenter-dial|microsip):(//)?', ''
$raw = [System.Uri]::UnescapeDataString($raw).Trim('/')

# 只允许号码本体 + 可选 DTMF 序列，挡掉引号、分号、空格等命令行注入字符
if ($raw -notmatch '^[0-9*#+][0-9*#+]{2,19}(,[0-9*#]{1,30})?$') {
    Write-Warning "非法号码: $raw"
    exit 2
}

if (-not (Test-Path -LiteralPath $MicroSipExe)) {
    Write-Warning "MicroSIP 不可执行文件不存在: $MicroSipExe"
    exit 3
}

# 同目录调用会转发给已运行实例，不会起第二个进程
Start-Process -FilePath $MicroSipExe -ArgumentList $raw -WorkingDirectory (Split-Path -LiteralPath $MicroSipExe)
