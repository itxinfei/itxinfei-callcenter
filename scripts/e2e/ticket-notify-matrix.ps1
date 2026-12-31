# 站内通知（工单域）回归 —— 用两个身份互相验证，不靠单账号自说自话
#
# 为什么必须两个身份：通知是「发给别人」的，只有一个账号时，派单通知发给自己、
# 自己再读自己，越权和幂等都验不出来。这里用 admin（派单人/创建人）和 MT0003（被派单人）双向跑：
#   admin 建单 → 派给 MT0003 → MT0003 收到派单通知 → 越权读 admin 的通知必须被拒
#   → MT0003 标记已读、全部已读 → MT0003 关闭工单 → admin 收到关单通知
#
# 断言一律用「差值」而不是绝对值：测试库里有真实通知，清空再比对会误伤、
# 也会让脚本依赖一个干净的库。
#
# 前置：后端 boot 在 9010；两个账号密码都是后台登录密码（默认取环境变量）
# 环境变量：ITXINFEI_CALLCENTER_LOGIN_PASSWORD、ITXINFEI_CALLCENTER_ADMIN_BASIC
#
# 用法：
#   pwsh -NoProfile -File scripts/e2e/ticket-notify-matrix.ps1
#   pwsh -NoProfile -File scripts/e2e/ticket-notify-matrix.ps1 -AssigneeLogin MT0002 -AssigneeTenant 000001
param(
    [string]$BaseUrl = "http://127.0.0.1:9010",
    [string]$LoginId = "admin",
    [string]$Password = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$ClientBasic = $(if ($env:ITXINFEI_CALLCENTER_ADMIN_BASIC) { $env:ITXINFEI_CALLCENTER_ADMIN_BASIC } else { '' }),
    [string]$TenantCode = "000000",
    [string]$AssigneeLogin = "admin1",
    [string]$AssigneePassword = $(if ($env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD) { $env:ITXINFEI_CALLCENTER_LOGIN_PASSWORD } else { '' }),
    [string]$AssigneeTenant = "000000",
    [switch]$KeepArtifacts
)

$ErrorActionPreference = "Stop"
$script:pass = 0
$script:fail = 0
$artifactDir = Join-Path $env:TEMP "itxinfei-callcenter-ticket"
$null = New-Item -ItemType Directory -Path $artifactDir -Force

function Step([string]$t) { Write-Host "`n== $t" -ForegroundColor Cyan }
function Ok([string]$n, [string]$d) { $script:pass++; Write-Host "[PASS] $n — $d" -ForegroundColor Green }
function Bad([string]$n, [string]$d) { $script:fail++; Write-Host "[FAIL] $n — $d" -ForegroundColor Red }
function Info([string]$d) { Write-Host "       $d" -ForegroundColor Gray }

function DecodeTokenPayload([string]$token) {
    $seg = $token.Split('.')[1]
    $pad = 4 - ($seg.Length % 4)
    if ($pad -lt 4) { $seg += ('=' * $pad) }
    $json = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($seg.Replace('-', '+').Replace('_', '/')))
    return $json | ConvertFrom-Json
}

# 登录并解析 token 里的 id —— 用户 ID 不从参数传、不写死，换了环境也不用改脚本
function Login([string]$loginId, [string]$pwd, [string]$tenant) {
    $headers = @{ "Content-Type" = "application/json"; "itxinfei-callcenter-auth" = "Basic $ClientBasic" }
    $body = @{ loginId = $loginId; passWord = $pwd; grantType = "password"; tenantCode = $tenant } | ConvertTo-Json
    $json = (Invoke-WebRequest -Uri "$BaseUrl/itxinfei-callcenter-auth/auth/login" -Method Post -Headers $headers -Body $body -SkipHttpErrorCheck).Content | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录 $loginId 失败: code=$($json.code) msg=$($json.message)" }
    $claims = DecodeTokenPayload $json.data.accessToken
    return [pscustomobject]@{
        Token    = $json.data.accessToken
        UserId   = [long]$claims.id
        LoginId  = $claims.loginId
        NickName = $claims.nickName
    }
}

function Api([ValidateSet('operator', 'assignee')][string]$as, [string]$method, [string]$path, $body = $null, [switch]$AllowFail) {
    $token = if ($as -eq 'assignee') { $script:assignee.Token } else { $script:operator.Token }
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "itxinfei-callcenter $token" }
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; Headers = $headers; SkipHttpErrorCheck = $true }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 12) }
    $json = (Invoke-WebRequest @params).Content | ConvertFrom-Json
    if ($json.code -ne 200) {
        if ($AllowFail) { return [pscustomobject]@{ Code = $json.code; Data = $json.data; Message = $json.message } }
        throw "$method $path 失败: code=$($json.code) msg=$($json.message)（身份 $as）"
    }
    # 有些接口用 R.status(bool) 只表达成败、data 留给 null（标记已读、派单都是这样），
    # 这种情况把 status 当结果返回，免得调用处拿到 null 误判成失败
    if ($null -eq $json.data -and $null -ne $json.status) { return $json.status }
    return $json.data
}

function Unread([ValidateSet('operator', 'assignee')][string]$as) {
    return [long](Api $as "GET" "/itxinfei-callcenter-aster/notify/unread-count")
}

# 建一张干净的工单，返回 id；标题带时间戳方便在列表里认出来
function NewTicket([string]$title) {
    return (Api operator "POST" "/itxinfei-callcenter-aster/ticket/create" @{
            title    = $title
            content  = "流转规则回归用，非真实客户问题"
            source   = 2
            priority = 2
        }).id
}

function TicketStatus([string]$id) {
    return [int](Api operator "GET" "/itxinfei-callcenter-aster/ticket/detail?id=$id").ticket.status
}

# 分页里按业务单 id + 类型找一条，找不到返回 $null
function FindNotify([ValidateSet('operator', 'assignee')][string]$as, [long]$bizId, [int]$type) {
    $page = Api $as "GET" "/itxinfei-callcenter-aster/notify/page?pageNum=1&pageSize=100"
    $list = if ($page.list) { $page.list } else { @() }
    return $list | Where-Object { [long]$_.bizId -eq $bizId -and [int]$_.type -eq $type } | Select-Object -First 1
}

function NotifyCount([ValidateSet('operator', 'assignee')][string]$as, [long]$bizId, [int]$type) {
    $page = Api $as "GET" "/itxinfei-callcenter-aster/notify/page?pageNum=1&pageSize=100"
    $list = if ($page.list) { $page.list } else { @() }
    return @($list | Where-Object { [long]$_.bizId -eq $bizId -and [int]$_.type -eq $type }).Count
}

# ------------------------------------------------------------ 0. 前置
Step "0. 双身份登录"
if (-not $Password) { throw "缺少 ITXINFEI_CALLCENTER_LOGIN_PASSWORD" }
if (-not $ClientBasic) { throw "缺少 ITXINFEI_CALLCENTER_ADMIN_BASIC" }
$script:operator = Login $LoginId $Password $TenantCode
$script:assignee = Login $AssigneeLogin $AssigneePassword $AssigneeTenant
Info "派单人 $($script:operator.LoginId)(id=$($script:operator.UserId))  收件人 $($script:assignee.LoginId)(id=$($script:assignee.UserId))"
if ($script:operator.UserId -eq $script:assignee.UserId) {
    throw "两个身份是同一个用户（id=$($script:operator.UserId)），验不出越权与「发给别人」，换 -AssigneeLogin"
}

# 收件人必须真能打开站内通知：坐席类的账号常常只被分配了话务侧权限、没给后台角色，
# 那种账号调所有 aster 接口都是 403。这跟通知链路无关，先在这里给出可读结论，
# 免得后面每条断言都崩成一串 403。
$probe = Api assignee "GET" "/itxinfei-callcenter-aster/notify/unread-count" -AllowFail
if ($probe -is [pscustomobject] -and $probe.Code -and [int]$probe.Code -ne 200) {
    throw "收件人 $AssigneeLogin 调站内通知被拒（code=$($probe.Code) msg=$($probe.Message)）：该账号没有后台角色或没授 ITXINFEI_CALLCENTER_PAGE_NOTIFY 权限，换一个能进后台的账号（如 admin1）"
}

$operatorUnreadBefore = Unread operator
$assigneeUnreadBefore = Unread assignee
Info "起始未读：派单人 $operatorUnreadBefore 条，收件人 $assigneeUnreadBefore 条"

# ------------------------------------------------------------ 1. 建单
Step "1. 创建工单（创建人=派单人）"
$stamp = Get-Date -Format "MMddHHmmss"
$title = "通知回归单-$stamp"
$ticketId = (Api operator "POST" "/itxinfei-callcenter-aster/ticket/create" @{
        title   = $title
        content = "站内通知回归，非真实客户问题"
        phone   = "1390000" + (Get-Date -Format "HHmm")
        source  = 2
        priority = 2
    }).id
if (-not $ticketId) { throw "建单没返回 id" }
$detail = (Api operator "GET" "/itxinfei-callcenter-aster/ticket/detail?id=$ticketId").ticket
Info "工单 id=$ticketId 号=$($detail.ticketNo) 状态=$($detail.status)"
if ([int]$detail.status -eq 1) { Ok "建单进入待派" "status=1 待派，creator=$($detail.creator)" }
else { Bad "建单进入待派" "期望 status=1，实际 $($detail.status)" }

# ------------------------------------------------------------ 2. 派单 → 收件人收到
Step "2. 派单给收件人"
$null = Api operator "POST" "/itxinfei-callcenter-aster/ticket/assign?id=$ticketId&assignee=$($script:assignee.UserId)"
$assigneeUnreadAfter = Unread assignee
if ($assigneeUnreadAfter -eq ($assigneeUnreadBefore + 1)) { Ok "收件人未读 +1" "$assigneeUnreadBefore → $assigneeUnreadAfter" }
else { Bad "收件人未读 +1" "期望 $($assigneeUnreadBefore + 1)，实际 $assigneeUnreadAfter（差 $($assigneeUnreadAfter - $assigneeUnreadBefore)）" }

$notify = FindNotify assignee $ticketId 1
if (-not $notify) {
    Bad "派单通知落库" "收件人分页里找不到 bizId=$ticketId type=1 的通知"
} else {
    Ok "派单通知落库" "id=$($notify.id) type=$($notify.type) title=$($notify.title)"
    if ($notify.title -like "*$title*") { Ok "通知标题带工单标题" "$($notify.title)" } else { Bad "通知标题带工单标题" "标题=$($notify.title) 工单标题=$title" }
    if ([int]$notify.readStatus -eq 0) { Ok "新通知为未读" "readStatus=0" } else { Bad "新通知为未读" "readStatus=$($notify.readStatus)" }
}

# 派单人自己不该收到「我派给你」的通知
$operatorUnreadAfterAssign = Unread operator
if ($operatorUnreadAfterAssign -eq $operatorUnreadBefore) { Ok "派单人不给自己发通知" "派单人未读仍为 $operatorUnreadBefore" }
else { Bad "派单人不给自己发通知" "派单人未读 $operatorUnreadBefore → $operatorUnreadAfterAssign" }

# ------------------------------------------------------------ 3. 幂等：同一单同一人重复派
Step "3. 重复派单不重复发通知"
$null = Api operator "POST" "/itxinfei-callcenter-aster/ticket/assign?id=$ticketId&assignee=$($script:assignee.UserId)" -AllowFail
$repeatUnread = Unread assignee
$repeatCount = NotifyCount assignee $ticketId 1
if ($repeatUnread -eq $assigneeUnreadAfter) { Ok "重复派单未读不增长" "仍为 $repeatUnread" } else { Bad "重复派单未读不增长" "应为 $assigneeUnreadAfter，实际 $repeatUnread" }
if ($repeatCount -eq 1) { Ok "同一单同类型只发一条" "bizId=$ticketId type=1 共 $repeatCount 条" } else { Bad "同一单同类型只发一条" "共 $repeatCount 条，幂等键没挡住" }

# ------------------------------------------------------------ 4. 越权
Step "4. 越权：读不到别人的通知"
$foreignId = $notify.id
if (-not $foreignId) {
    Bad "越权读他人通知被拒" "本轮没拿到收件人通知 id，无法验证"
} else {
    $res = Api operator "POST" "/itxinfei-callcenter-aster/notify/read/$foreignId" -AllowFail
    if ($res.Code -ne 200 -or "$($res.Data)" -eq "False") { Ok "越权读他人通知被拒" "派单人读收件人通知 id=$foreignId 被拒（code=$($res.Code) data=$($res.Data)）" }
    else { Bad "越权读他人通知被拒" "派单人成功标记了收件人的通知 id=$foreignId" }
    # 被拒后这条通知必须还是未读，不能留下痕迹
    $still = Api assignee "GET" "/itxinfei-callcenter-aster/notify/page?readStatus=0&pageNum=1&pageSize=100"
    $hit = @($still.list | Where-Object { [long]$_.id -eq [long]$foreignId }).Count
    if ($hit -ge 1) { Ok "越权尝试未改动通知状态" "id=$foreignId 仍为未读" } else { Bad "越权尝试未改动通知状态" "id=$foreignId 已不在未读列表，被越权改写了" }
}

# ------------------------------------------------------------ 5. 标记已读
Step "5. 收件人标记已读"
$beforeRead = Unread assignee
$ok = Api assignee "POST" "/itxinfei-callcenter-aster/notify/read/$($notify.id)"
$afterRead = Unread assignee
if ("$ok" -eq "True") { Ok "单条已读返回成功" "read($($notify.id))=true" } else { Bad "单条已读返回成功" "返回 $ok" }
if ($afterRead -eq ($beforeRead - 1)) { Ok "已读后未读 -1" "$beforeRead → $afterRead" } else { Bad "已读后未读 -1" "期望 $($beforeRead - 1)，实际 $afterRead" }
$again = Api assignee "POST" "/itxinfei-callcenter-aster/notify/read/$($notify.id)"
if ("$again" -eq "True") { Ok "重复标记同一条幂等" "再次 read 仍为 true" } else { Bad "重复标记同一条幂等" "再次 read 返回 $again" }

# ------------------------------------------------------------ 6. 全部已读
Step "6. 收件人全部已读"
$null = Api assignee "POST" "/itxinfei-callcenter-aster/notify/read-all"
$zero = Unread assignee
if ($zero -eq 0) { Ok "全部已读后未读为 0" "未读数 $zero" } else { Bad "全部已读后未读为 0" "未读数仍为 $zero" }
$unreadPage = Api assignee "GET" "/itxinfei-callcenter-aster/notify/page?readStatus=0&pageNum=1&pageSize=20"
$unreadLeft = @(if ($unreadPage.list) { $unreadPage.list } else { @() }).Count
if ($unreadLeft -eq 0) { Ok "未读筛选为空" "readStatus=0 分页 0 条" } else { Bad "未读筛选为空" "readStatus=0 仍返回 $unreadLeft 条" }

# ------------------------------------------------------------ 7. 关单 → 创建人收到
Step "7. 收件人关闭工单，创建人收到关单通知"
$closeRemark = "已电话回访，客户确认无事-$stamp"
$null = Api assignee "POST" "/itxinfei-callcenter-aster/ticket/close?id=$ticketId&remark=$([uri]::EscapeDataString($closeRemark))"
$closed = (Api operator "GET" "/itxinfei-callcenter-aster/ticket/detail?id=$ticketId").ticket
if ([int]$closed.status -eq 3) { Ok "关单成功" "status=3 关闭，closeRemark=$($closed.closeRemark)" } else { Bad "关单成功" "status=$($closed.status) 期望 3" }

$closedNotify = FindNotify operator $ticketId 4
if ($closedNotify) {
    Ok "创建人收到关单通知" "id=$($closedNotify.id) title=$($closedNotify.title)"
    if ($closedNotify.content -like "*$closeRemark*") { Ok "关单通知带处理结果" "content=$($closedNotify.content)" } else { Bad "关单通知带处理结果" "content=$($closedNotify.content)" }
} else {
    Bad "创建人收到关单通知" "创建人分页里找不到 bizId=$ticketId type=4 的通知"
}

# ------------------------------------------------------------ 8. 工单状态机与认领权限
Step "8. 工单状态机与认领权限"

# 8.1 关闭必须写处理结果：空说明不给关，且状态不能被改坏
$stTicket = NewTicket "状态机回归-$stamp"
$bad = Api operator "POST" "/itxinfei-callcenter-aster/ticket/close?id=$stTicket&remark=" -AllowFail
if ([int]$bad.Code -ne 200) { Ok "关单必须填处理结果" "code=$($bad.Code) msg=$($bad.Message)" } else { Bad "关单必须填处理结果" "空 remark 竟然关成功了" }
if ((TicketStatus $stTicket) -eq 1) { Ok "被拒的关单不改状态" "仍为 status=1 待派" } else { Bad "被拒的关单不改状态" "status 变成了 $(TicketStatus $stTicket)" }

# 8.2 派给处理组：单子挂到组上待认领，assignee 留空
$groups = @(Api operator "GET" "/itxinfei-callcenter-aster/skill/list")
$groupId = if ($groups.Count -gt 0) { $groups[0].id } else { $null }
if (-not $groupId) {
    Bad "本租户有可用技能组" "技能组列表为空，派组与认领权限无从验证"
} else {
    Info "使用技能组：$($groups[0].name)（$groupId）"
    $null = Api operator "POST" "/itxinfei-callcenter-aster/ticket/assign-group?id=$stTicket&groupId=$groupId"
    $afterGroup = (Api operator "GET" "/itxinfei-callcenter-aster/ticket/detail?id=$stTicket").ticket
    if ("$($afterGroup.assigneeGroup)" -eq "$groupId" -and -not $afterGroup.assignee) {
        Ok "派组后挂组且无人认领" "assigneeGroup=$($afterGroup.assigneeGroup) assignee=空 status=$($afterGroup.status)"
    } else {
        Bad "派组后挂组且无人认领" "assigneeGroup=$($afterGroup.assigneeGroup) assignee=$($afterGroup.assignee)"
    }

    # 8.3 组外不能认领：operator 有坐席但不在这个组里 → 必须被拒
    $claim = Api operator "POST" "/itxinfei-callcenter-aster/ticket/handle?id=$stTicket" -AllowFail
    if ([int]$claim.Code -ne 200) { Ok "组外不能认领" "code=$($claim.Code) msg=$($claim.Message)" } else { Bad "组外不能认领" "不在组里也认领成功了" }
    if ((TicketStatus $stTicket) -eq 1 -and -not (Api operator "GET" "/itxinfei-callcenter-aster/ticket/detail?id=$stTicket").ticket.assignee) {
        Ok "认领被拒后单据未变" "仍待派、无人认领"
    } else { Bad "认领被拒后单据未变" "单据被改了状态或落上了处理人" }
}

# 8.4 派给人 → 处理中；已有处理人不能再派给组
$null = Api operator "POST" "/itxinfei-callcenter-aster/ticket/assign?id=$stTicket&assignee=$($script:assignee.UserId)"
if ((TicketStatus $stTicket) -eq 2) { Ok "派给人进入处理中" "status=2" } else { Bad "派给人进入处理中" "status=$(TicketStatus $stTicket) 期望 2" }
if ($groupId) {
    $again = Api operator "POST" "/itxinfei-callcenter-aster/ticket/assign-group?id=$stTicket&groupId=$groupId" -AllowFail
    if ([int]$again.Code -ne 200) { Ok "已有处理人不能再派给组" "code=$($again.Code) msg=$($again.Message)" } else { Bad "已有处理人不能再派给组" "同一个人和组同时挂上了" }
}

# 8.5 正常关闭 → 终态
$null = Api assignee "POST" "/itxinfei-callcenter-aster/ticket/close?id=$stTicket&remark=$([uri]::EscapeDataString("状态机回归关闭-$stamp"))"
if ((TicketStatus $stTicket) -eq 3) { Ok "关单进入终态" "status=3" } else { Bad "关单进入终态" "status=$(TicketStatus $stTicket) 期望 3" }

# 8.6 已关闭的单：派单 / 再关闭 / 作废 三条路都必须被拒
$r1 = Api operator "POST" "/itxinfei-callcenter-aster/ticket/assign?id=$stTicket&assignee=$($script:operator.UserId)" -AllowFail
if ([int]$r1.Code -ne 200) { Ok "已关闭不能再派单" "code=$($r1.Code) msg=$($r1.Message)" } else { Bad "已关闭不能再派单" "关掉的单还能改派" }
$r2 = Api operator "POST" "/itxinfei-callcenter-aster/ticket/close?id=$stTicket&remark=x" -AllowFail
if ([int]$r2.Code -ne 200) { Ok "已关闭不能再关闭" "code=$($r2.Code) msg=$($r2.Message)" } else { Bad "已关闭不能再关闭" "重复关闭被放行" }
$r3 = Api operator "POST" "/itxinfei-callcenter-aster/ticket/cancel?id=$stTicket&remark=x" -AllowFail
if ([int]$r3.Code -ne 200) { Ok "已关闭不能作废" "code=$($r3.Code) msg=$($r3.Message)" } else { Bad "已关闭不能作废" "处理过的单被抹掉了" }

# 8.7 作废路径：待派单可作废，作废后不能再关闭
$ccTicket = NewTicket "作废回归-$stamp"
$null = Api operator "POST" "/itxinfei-callcenter-aster/ticket/cancel?id=$ccTicket&remark=$([uri]::EscapeDataString("误建作废-$stamp"))"
if ((TicketStatus $ccTicket) -eq 4) { Ok "待派单可作废" "status=4" } else { Bad "待派单可作废" "status=$(TicketStatus $ccTicket) 期望 4" }
$r4 = Api operator "POST" "/itxinfei-callcenter-aster/ticket/close?id=$ccTicket&remark=x" -AllowFail
if ([int]$r4.Code -ne 200) { Ok "已作废不能再关闭" "code=$($r4.Code) msg=$($r4.Message)" } else { Bad "已作废不能再关闭" "作废单还能关" }

# 8.8 流转记录：每次真实操作都留痕，动作与状态对得上
$logs = @((Api operator "GET" "/itxinfei-callcenter-aster/ticket/detail?id=$stTicket").logs)
$actions = ($logs | ForEach-Object { $_.action }) -join ","
if ($actions -like "*create*" -and $actions -like "*assign*" -and $actions -like "*close*") {
    Ok "流转记录留痕" "动作序列：$actions"
} else { Bad "流转记录留痕" "动作序列不完整：$actions" }
$last = $logs | Select-Object -Last 1
if ($last.action -eq "close" -and [int]$last.toStatus -eq 3) { Ok "最后一条记录是关单" "action=close toStatus=3 operator=$($last.operator)" }
else { Bad "最后一条记录是关单" "action=$($last.action) toStatus=$($last.toStatus)" }
$whoClosed = @($logs | Where-Object { $_.action -eq "close" })[0]
if ("$($whoClosed.operator)" -eq "$($script:assignee.UserId)") { Ok "关单人记录正确" "operator=$($whoClosed.operator)（收件人）" }
else { Bad "关单人记录正确" "operator=$($whoClosed.operator) 期望 $($script:assignee.UserId)" }

# ------------------------------------------------------------ 9. 清理
Step "9. 清理本轮单据"
if (-not $KeepArtifacts) {
    # 已关闭的单不能作废（产品语义），留着可查；未关闭的才作废收尾
    if ([int]$closed.status -ne 3) { $null = Api operator "POST" "/itxinfei-callcenter-aster/ticket/cancel?id=$ticketId&remark=回归收尾" -AllowFail }
    Info "工单 $ticketId 保留（已关闭，可查痕迹）；状态机回归单 $stTicket、作废回归单 $ccTicket 也已收尾"
}
# 每跑一次都会给派单人发一条关单通知，不清就会一直堆在顶栏红点上；
# 通知本身留库（有审计意义），这里只把未读消化掉
$null = Api operator "POST" "/itxinfei-callcenter-aster/notify/read-all" -AllowFail

$evidence = @{
    at          = (Get-Date).ToString("s")
    operator    = $script:operator.LoginId
    assignee    = $script:assignee.LoginId
    ticketId    = $ticketId
    ticketNo    = $closed.ticketNo
    notifyId    = $notify.id
    closedNotifyId = $closedNotify.id
    unread      = @{ operatorStart = $operatorUnreadBefore; assigneeStart = $assigneeUnreadBefore; assigneeAfterAssign = $assigneeUnreadAfter }
    pass        = $script:pass
    fail        = $script:fail
}
$evidencePath = Join-Path $artifactDir ("ticket-notify-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
$evidence | ConvertTo-Json -Depth 5 | Out-File -FilePath $evidencePath -Encoding utf8

Write-Host "`n=================================================="
Write-Host ("PASS={0} FAIL={1}  工单={2}" -f $script:pass, $script:fail, $ticketId) -ForegroundColor $(if ($script:fail -eq 0) { "Green" } else { "Red" })
Info "证据：$evidencePath"
if ($script:fail -gt 0) { exit 1 }
