# 坐席 / 通话记录 只读接口契约抽验（真实 HTTP，BOOT 模式 /itxinfei-callcenter-aster/**）。
# 只做 GET（外加无副作用的 client-profile）：坐席与话单均为敏感/流水数据，不新建、不编辑、不改状态、不触发转写重试。
# 列表为空时对应详情链按前置 SKIP。
# 运行：pwsh -NoProfile -File scripts/verify-api-contract-readonly.ps1 [-BaseUrl http://127.0.0.1:9010]
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000"
)

$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) { Write-Host "[PASS] $name — $detail" -ForegroundColor Green }
    else { $script:failures++; Write-Host "[FAIL] $name — $detail" -ForegroundColor Red }
}

function Skip([string]$name, [string]$reason) {
    $script:skips++
    Write-Host "[SKIP] $name — $reason" -ForegroundColor Yellow
}

$script:checks = 0; $script:failures = 0; $script:skips = 0

# 平台客户端固定密钥（itxinfei-callcenter-auth 头），与 verify-api-contract.ps1 口径一致
$script:ClientBasic = $ClientBasic

function Call($method, $path, $token, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $script:ClientBasic" }
    if ($null -ne $token) { $headers.Authorization = "itxinfei-callcenter $token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $body) { $params.Body = $body | ConvertTo-Json -Depth 8 }
    try {
        $resp = Invoke-WebRequest @params
        # 口径与 verify-api-contract.ps1 / smoke-test.ps1 一致：响应体不强制解析
        $json = $null
        try { $json = $resp.Content | ConvertFrom-Json } catch { }
        return [pscustomobject]@{ Status = [int]$resp.StatusCode; Json = $json; Content = $resp.Content }
    } catch {
        # 服务不可达或返回非 JSON 错误体时：保留原始状态码与原文，Json=null，断言记 FAIL；
        # 不再把异常文案直接喂给 ConvertFrom-Json（原实现遇到「连接被拒」会崩在解析上，掩盖真实原因）
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode.value__ }
        $text = $_.ErrorDetails.Message
        if (-not $text -and $_.Exception.Response) {
            try { $text = $_.Exception.Response.Content.ReadAsStringAsync().Result } catch { }
        }
        $json = $null
        if ($text) { try { $json = $text | ConvertFrom-Json } catch { } }
        return [pscustomobject]@{ Status = $status; Json = $json; Content = $text }
    }
}

try {
    # ---- 登录 ----
    $loginBody = @{ loginId = "admin"; passWord = $Password; tenantCode = $TenantCode; grantType = "password" }
    $login = Call POST "/itxinfei-callcenter-auth/auth/login" $null $loginBody
    if ($login.Status -ne 200 -or $login.Json.code -ne 200) {
        throw "登录失败: HTTP $($login.Status), body=$($login.Json | ConvertTo-Json -Compress)"
    }
    $script:token = $login.Json.data.accessToken
    Write-Host "[INFO] 已登录 admin / $TenantCode" -ForegroundColor Cyan

    # ================= 坐席（只读） =================
    $seatPage = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10" $script:token
    $seatOk = $seatPage.Status -eq 200 -and $seatPage.Json.code -eq 200 -and $null -ne $seatPage.Json.data.list
    Record "坐席分页" $seatOk "total=$($seatPage.Json.data.total)"

    $board = Call GET "/itxinfei-callcenter-aster/seat/workbench/board" $script:token
    Record "坐席工作台看板" ($board.Status -eq 200 -and $board.Json.code -eq 200) "code=$($board.Json.code)"

    if (@($seatPage.Json.data.list).Count -gt 0) {
        $seatId = $seatPage.Json.data.list[0].id
        $seatExt = $seatPage.Json.data.list[0].extension

        $seatDetail = Call GET "/itxinfei-callcenter-aster/seat/$seatId" $script:token
        Record "坐席详情回读一致" ($seatDetail.Status -eq 200 -and $seatDetail.Json.code -eq 200 -and $seatDetail.Json.data.id -eq $seatId) `
            "id=$seatId, ext=$seatExt"

        $cred = Call GET "/itxinfei-callcenter-aster/seat/$seatId/extension" $script:token
        Record "分机注册凭据" ($cred.Status -eq 200 -and $cred.Json.code -eq 200) "code=$($cred.Json.code)"

        $profile = Call POST "/itxinfei-callcenter-aster/seat/$seatId/client-profile" $script:token
        Record "SIP 客户端配置下发（只读生成）" ($profile.Status -eq 200 -and $profile.Json.code -eq 200) "code=$($profile.Json.code)"
    } else {
        Skip "坐席详情链（详情/凭据/客户端配置）" "当前无坐席数据"
    }

    $missingSeat = Call GET "/itxinfei-callcenter-aster/seat/999999999" $script:token
    # 口径与 verify-api-contract-outbound.ps1 的「不存在任务」一致：资源不存在由全局异常包成 HTTP 200 + 业务码非 200。
    # 原断言期望 code=200/data=null，与实现惯例矛盾，导致每次抽验固定挂一条假 FAIL。
    Record "不存在坐席返回业务码" ($missingSeat.Status -eq 200 -and $missingSeat.Json.code -ne 200) `
        "code=$($missingSeat.Json.code)"

    # ================= 通话记录（只读） =================
    $cdrPage = Call GET "/itxinfei-callcenter-aster/cdr/page?pageNum=1&pageSize=10" $script:token
    $cdrOk = $cdrPage.Status -eq 200 -and $cdrPage.Json.code -eq 200 -and $null -ne $cdrPage.Json.data.list
    Record "通话记录分页" $cdrOk "total=$($cdrPage.Json.data.total)"

    foreach ($ep in @(@('通话概览统计', '/itxinfei-callcenter-aster/cdr/stats'), @('AI 与人工占比', '/itxinfei-callcenter-aster/cdr/ai-share'),
                       @('坐席工时', '/itxinfei-callcenter-aster/cdr/seat-worktime'), @('坐席维度报表', '/itxinfei-callcenter-aster/cdr/report?dimension=seat'))) {
        $r = Call GET $ep[1] $script:token
        Record $ep[0] ($r.Status -eq 200 -and $r.Json.code -eq 200) "code=$($r.Json.code)"
    }

    if (@($cdrPage.Json.data.list).Count -gt 0) {
        $callId = $cdrPage.Json.data.list[0].id

        $detail = Call GET "/itxinfei-callcenter-aster/cdr/$callId" $script:token
        Record "话单详情回读一致" ($detail.Status -eq 200 -and $detail.Json.code -eq 200 -and $null -ne $detail.Json.data) `
            "id=$callId"

        foreach ($sub in @('messages', 'transfers', 'turns', 'recording', 'transcript')) {
            $r = Call GET "/itxinfei-callcenter-aster/cdr/$callId/$sub" $script:token
            Record "话单子资源 $sub" ($r.Status -eq 200 -and $r.Json.code -eq 200) "n=$(@($r.Json.data).Count)"
        }
    } else {
        Skip "话单详情链（详情/对话/转接/轮次/录音/转写）" "当前无通话记录"
    }

    $missingCdr = Call GET "/itxinfei-callcenter-aster/cdr/999999999" $script:token
    Record "不存在话单返回业务码" ($missingCdr.Status -eq 200 -and $missingCdr.Json.code -ne 200) `
        "code=$($missingCdr.Json.code)"

    # ---- 无 token 受保护接口 ----
    $noAuth = Call GET "/itxinfei-callcenter-aster/seat/page?pageNum=1&pageSize=10" $null
    Record "缺令牌拒绝" ($noAuth.Status -eq 401) "status=$($noAuth.Status), code=$($noAuth.Json.code)"
}
catch {
    Write-Host "[FAIL] 脚本异常 — $($_.Exception.Message)" -ForegroundColor Red
    $script:failures++
}
finally {
    Write-Host ""
    if ($script:failures -gt 0) {
        Write-Host "只读域契约抽验存在 FAIL: $script:checks 项中失败 $script:failures 项（跳过 $script:skips）" -ForegroundColor Red
        exit 1
    } else {
        Write-Host "只读域契约抽验通过: $script:checks 项（跳过 $script:skips）" -ForegroundColor Green
        exit 0
    }
}
