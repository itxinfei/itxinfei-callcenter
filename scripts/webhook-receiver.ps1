param(
    [int]$Port = 8899,
    [string]$LogPath = "",
    [string]$Secret = ""
)

# Webhook 回调接收端（仅本机回环验证用，不监听公网）。
# 每收到一条 POST 就把 时间/路径/关键头/正文 追加到日志；固定回 200 {"ok":true}。
# 用法（人工或验收脚本起独立进程）：
#   pwsh -File scripts/webhook-receiver.ps1 -Port 8899 -LogPath scripts/logs/webhook-receiver.log
$ErrorActionPreference = "Stop"

if (!$LogPath) {
    $dir = Join-Path $PSScriptRoot "logs"
    if (!(Test-Path $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
    $LogPath = Join-Path $dir "webhook-receiver.log"
}

$listener = [System.Net.HttpListener]::new()
$listener.Prefixes.Add("http://127.0.0.1:$Port/")
try {
    $listener.Start()
} catch {
    Write-Error "接收端启动失败（端口 $Port 可能被占用）：$($_.Exception.Message)"
    exit 1
}
Write-Host "[receiver] listening on http://127.0.0.1:$Port/ log=$LogPath"

while ($listener.IsListening) {
    $context = $listener.GetContext()
    $request = $context.Request
    $body = ""
    try {
        if ($request.HasEntityBody) {
            $reader = [System.IO.StreamReader]::new($request.InputStream, $request.ContentEncoding)
            $body = $reader.ReadToEnd()
            $reader.Close()
        }
    } catch {
        $body = "<read-error: $($_.Exception.Message)>"
    }

    $stamp = (Get-Date).ToString("yyyy-MM-dd HH:mm:ss")
    $headers = @{}
    foreach ($key in $request.Headers.AllKeys) {
        if ($key -match "^X-ITXINFEI-" -or $key -eq "Content-Type") {
            $headers[$key] = $request.Headers[$key]
        }
    }
    $headerLine = ($headers.GetEnumerator() | Sort-Object Name | ForEach-Object { "$($_.Key)=$($_.Value)" }) -join "; "
    # body 可能带缩进换行（服务端 ObjectMapper 开了 INDENT_OUTPUT），也可能含竖线；
    # 统一转义成单行记录，否则按行读取会把一条报文拆成多行、后续解析全乱
    $flat = $body -replace '\r\n', '\n' -replace '\r', '\n' -replace '\n', '\n' -replace '\|', '\|'
    # 收到即验签：直接对原始 body 算 HMAC，避开日志转义链造成伪差异
    $verifyTag = ""
    if ($Secret) {
        $sigInHeader = $request.Headers["X-ITXINFEI-Signature"]
        $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($Secret))
        $hex = ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($body)) | ForEach-Object { $_.ToString('x2') }) -join ''
        $ok = ($sigInHeader -eq "sha256=$hex")
        $tag = if ($ok) { 'OK' } else { 'FAIL' }
        $verifyTag = "|verify=$tag|hdrSig=$sigInHeader|localSign=sha256=$hex"
    }
    Add-Content -Path $LogPath -Value "$stamp|POST|$($request.Url.AbsolutePath)|$headerLine|$flat$verifyTag" -Encoding utf8

    $payload = '{"ok":true}'
    $buffer = [Text.Encoding]::UTF8.GetBytes($payload)
    $context.Response.StatusCode = 200
    $context.Response.ContentType = "application/json; charset=utf-8"
    $context.Response.ContentLength64 = $buffer.Length
    $context.Response.OutputStream.Write($buffer, 0, $buffer.Length)
    $context.Response.OutputStream.Close()
}
