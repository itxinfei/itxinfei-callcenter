param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$TenantCode = "000000"
)

# 核心后台接口契约抽验：真实 HTTP 增删改查闭环 + 鉴权/错误语义。
# 只动自建测试数据（E2E_CT_ 前缀），结束即清理，不碰现网配置。

$ErrorActionPreference = "Stop"
# DEC-01（2026-12-26）：凭据只从环境变量取，脚本不再写死默认值；缺哪个就报哪个。
foreach ($need in @('ITXINFEI_CALLCENTER_ADMIN_BASIC', 'ITXINFEI_CALLCENTER_LOGIN_PASSWORD')) {
    if ([string]::IsNullOrEmpty((Get-Item "env:$need" -ErrorAction SilentlyContinue).Value)) { throw "缺少环境变量 $need" }
}
$script:failures = 0
$script:checks = 0

function Record([string]$name, [bool]$ok, [string]$detail) {
    $script:checks++
    if ($ok) {
        Write-Host "[PASS] $name — $detail" -ForegroundColor Green
    } else {
        $script:failures++
        Write-Host "[FAIL] $name — $detail" -ForegroundColor Red
    }
}

$script:ClientBasic = $ClientBasic

function Login {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $script:ClientBasic" }
    $body = @{ loginId = $LoginId; passWord = $Password; tenantCode = $TenantCode; grantType = "password" } |
        ConvertTo-Json
    $response = Invoke-RestMethod -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body
    if ($response.code -ne 200 -or -not $response.data.accessToken) {
        throw "登录失败：$LoginId / $TenantCode"
    }
    return $response.data.accessToken
}

function Call($method, $path, $token, $body = $null) {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $script:ClientBasic" }
    # token 为 $null 时不带 Authorization 头，用于验证缺令牌拒绝
    if ($null -ne $token) { $headers.Authorization = "itxinfei-callcenter $token" }
    $params = @{
        Uri = "$BaseUrl$path"
        Method = $method
        Headers = $headers
        UseBasicParsing = $true
    }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 6) }
    try {
        $response = Invoke-WebRequest @params
        return [pscustomobject]@{
            Status = [int]$response.StatusCode
            Json = ($response.Content | ConvertFrom-Json)
        }
    } catch {
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode.value__ }
        $text = $_.ErrorDetails.Message
        if (-not $text -and $_.Exception.Response) {
            try { $text = $_.Exception.Response.Content.ReadAsStringAsync().Result } catch { }
        }
        $json = $null
        if ($text) { try { $json = $text | ConvertFrom-Json } catch { } }
        return [pscustomobject]@{ Status = $status; Body = $text; Json = $json }
    }
}

$script:token = Login
Write-Host "[INFO] 已登录 $LoginId / $TenantCode" -ForegroundColor Cyan

$suffix = Get-Date -Format "HHmmss"
$typeCode = "E2E_CT_$suffix"
$createdTypeId = $null
$createdDictIds = @()

try {
    # ---- 只读面 ----
    $tree = Call GET "/itxinfei-callcenter-system/core/dict/dictTypeTree" $script:token
    Record "字典类型树" ($tree.Status -eq 200 -and $tree.Json.code -eq 200 -and @($tree.Json.data).Count -gt 0) `
        "status=$($tree.Status), count=$(@($tree.Json.data).Count)"

    # ---- 类型 CRUD 闭环 ----
    $add = Call POST "/itxinfei-callcenter-system/core/dict/add" $script:token @{
        dictTypeCode = $typeCode
        dictTypeName = "E2E 契约测试类型"
        note = "接口契约抽验自动创建，跑完即删"
        delEnabled = $true
        isTree = $false
        sortNum = 99
        parentId = -1
    }
    $createdTypeId = $add.Json.data
    Record "新建字典类型" ($add.Status -eq 200 -and $add.Json.code -eq 200 -and $createdTypeId) `
        "id=$createdTypeId, code=$typeCode"

    $detail = Call GET "/itxinfei-callcenter-system/core/dict/getDictType/$createdTypeId" $script:token
    Record "类型详情回读一致" ($detail.Status -eq 200 -and $detail.Json.data.dictTypeCode -eq $typeCode) `
        "code=$($detail.Json.data.dictTypeCode)"

    $update = Call PUT "/itxinfei-callcenter-system/core/dict/update" $script:token @{
        id = $createdTypeId
        dictTypeCode = $typeCode
        dictTypeName = "E2E 契约测试类型(改)"
        note = "更新后备注"
        delEnabled = $true
        isTree = $false
        sortNum = 99
        parentId = -1
    }
    # 写操作现状：data=null，成功语义在 code=200 且 status=true
    Record "更新类型" ($update.Status -eq 200 -and $update.Json.code -eq 200 -and $update.Json.status -eq $true) `
        "status=$($update.Status), code=$($update.Json.code), msg=$($update.Json.message)"

    # ---- 字典项挂在自建类型下 ----
    for ($i = 1; $i -le 2; $i++) {
        $save = Call POST "/itxinfei-callcenter-system/core/dict/saveDict" $script:token @{
            dictTypeCode = $typeCode
            code = "item_$i"
            name = "测试项$i"
            locale = "zh-CN"
            isStop = $false
            sortNum = $i
            parentId = -1
        }
        if ($save.Status -eq 200 -and $save.Json.code -eq 200 -and $save.Json.data) {
            $createdDictIds += $save.Json.data
        }
    }
    Record "新建字典项 x2" ($createdDictIds.Count -eq 2) "ids=$($createdDictIds -join ',')"

    $list = Call GET "/itxinfei-callcenter-system/core/dict/listByType?dictTypeCode_eq=$typeCode&pageNum=1&pageSize=10" $script:token
    $listCodes = @($list.Json.data.list | ForEach-Object { $_.code })
    Record "按类型列出字典项" ($list.Status -eq 200 -and (@($listCodes | Where-Object { $_ -in @('item_1','item_2') }).Count -eq 2)) `
        "codes=$($listCodes -join ',')"

    if ($createdDictIds.Count -gt 0) {
        $delDict = Call DELETE "/itxinfei-callcenter-system/core/dict/deleteDict?ids=$($createdDictIds -join ',')" $script:token
        Record "删除字典项" ($delDict.Status -eq 200 -and $delDict.Json.code -eq 200 -and $delDict.Json.status -eq $true) `
            "ids=$($createdDictIds -join ','), msg=$($delDict.Json.message)"

        $afterDel = Call GET "/itxinfei-callcenter-system/core/dict/listByType?dictTypeCode_eq=$typeCode&pageNum=1&pageSize=10" $script:token
        Record "删除后列表不含测试项" (-not (@($afterDel.Json.data.list | ForEach-Object { $_.code }) -contains 'item_1')) `
            "remaining=$(@($afterDel.Json.data.list).Count)"
    }

    # ---- 错误语义 ----
    # 不存在主键：现状返回 200 + data=null（可解析、不抛 500）
    $missing = Call GET "/itxinfei-callcenter-system/core/dict/getDictType/999999999" $script:token
    Record "不存在主键返回可解析结构" ($missing.Status -eq 200 -and $missing.Json.code -eq 200 -and $null -eq $missing.Json.data) `
        "status=$($missing.Status), code=$($missing.Json.code), data=$($missing.Json.data)"

    # 缺必填参数：应返回可解析的错误结构而不是 500
    $badArg = Call GET "/itxinfei-callcenter-system/core/dict/listByType?pageNum=1&pageSize=10" $script:token
    Record "缺必填参数返回错误结构" ($badArg.Status -eq 200 -and $badArg.Json.code -ne 200) `
        "status=$($badArg.Status), code=$($badArg.Json.code), msg=$($badArg.Json.msg)"

    # ---- 无 token 受保护接口 ----
    $noAuth = Call GET "/itxinfei-callcenter-system/core/dict/dictTypeTree" $null
    Record "缺令牌拒绝" ($noAuth.Status -eq 401) `
        "status=$($noAuth.Status), code=$($noAuth.Json.code)"
}
finally {
    # 清理自建类型（连带其下字典项）
    if ($createdTypeId) {
        $cleanup = Call DELETE "/itxinfei-callcenter-system/core/dict/deleteDictType?ids=$createdTypeId" $script:token
        Write-Host "[INFO] 清理类型 $typeCode(id=$createdTypeId) → $($cleanup.Json.code)" -ForegroundColor Cyan
    }
}

Write-Host ""
if ($script:failures -eq 0) {
    Write-Host "接口契约抽验通过: $script:checks 项" -ForegroundColor Green
} else {
    Write-Host "接口契约抽验存在 FAIL: $script:checks 项中失败 $($script:failures) 项" -ForegroundColor Red
    exit 1
}
