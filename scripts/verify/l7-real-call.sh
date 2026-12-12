#!/bin/bash
# =============================================================================
# L7 真机验收执行器：配置下发 + 外呼拨测 + 证据采集判定，全程只调后台 HTTP API
# 用途：真实中继/外线号码到位后，用本脚本一键完成 docs/49 §4.2/§4.3。
#
# 子命令：
#   login     登录取 token（其余子命令自动复用缓存）
#   setup     幂等建中继（同名更新）+ 绑定 DID → 已有路由；输出 trunkId/didId
#   outbound  建外呼任务 → 导入测试号码 → 启动 → 轮询 stats
#   collect   拉窗口内 CDR，判定呼入/呼出/录音三类硬判据并出报告
#   report    重新打印上次 collect 的报告
#
# 预留参数（环境变量）：
#   L7_BASE        后端地址，默认 http://127.0.0.1:9999
#   L7_USER        登录账号，默认 admin
#   L7_PWD         登录密码（必填）
#   L7_TRUNK_NAME  中继名，默认 l7-real-<yyyymmdd>
#   L7_TRUNK_HOST  运营商中继地址（必填）
#   L7_TRUNK_PORT  默认 5060
#   L7_TRUNK_USER / L7_TRUNK_PASS  账号认证时填（connectType=2）
#   L7_TRUNK_LINE  外线号码（主叫显号）（必填）
#   L7_TRUNK_TYPE  1呼入 2呼出 3双向，默认 3
#   L7_DID         被叫号码（真实外线号，必填）
#   L7_ROUTE_ID    既有路由 ID（必填；脚本不建路由，process/flow 语义请在页面确认）
#   L7_TEST_PHONE  测试手机号（外呼被叫 / 呼入主叫，必填）
#   L7_TIMES       允许拨打时段，JSON 数组字符串，默认 ["09:00-21:00"]
#   L7_TASK_JSON  整体覆盖外呼任务请求体（调试用）
#   L7_WINDOW_MIN collect 回溯窗口分钟数，默认 60
#   L7_STATE       token/资源状态文件，默认 ${TMPDIR:-/tmp}/l7-real-call.state.json
#   L7_OUT         报告输出文件（collect 用）
#
# 前置：目标环境 curl + jq；执行者有后台账号（admin 或被授予中继/DID/外呼权限的角色）。
# 口径：全部经后台接口增删改查，禁止 SQL 改配置（项目约定）。
# =============================================================================
set -uo pipefail

BASE=${L7_BASE:-http://127.0.0.1:9999}
STATE=${L7_STATE:-${TMPDIR:-/tmp}/l7-real-call.state.json}
SUCCESS_CODE=200

FAIL=0
ok()   { printf '  OK   %s\n' "$*"; }
bad()  { printf '  FAIL %s\n' "$*"; FAIL=$((FAIL+1)); }
warn() { printf '  WARN %s\n' "$*"; }
step() { printf '\n== %s ==\n' "$*"; }
die()  { printf 'FATAL %s\n' "$*" >&2; exit 2; }

need() { # need VARNAME —— 校验必填
  local v=${!1-}
  [ -n "$v" ] || die "缺少必填环境变量 $1"
}

state_get() { [ -f "$STATE" ] && jq -r ".$1 // empty" "$STATE" 2>/dev/null; }
state_set() { # state_set KEY VALUE
  if [ -f "$STATE" ]; then
    tmp=$(mktemp); jq --arg k "$1" --arg v "$2" '.[$k]=$v' "$STATE" > "$tmp" && mv "$tmp" "$STATE"
  else
    printf '{\n  "%s": "%s"\n}\n' "$1" "$2" > "$STATE"
  fi
}

api() { # api METHOD PATH [JSON_BODY] → stdout 响应体
  local m=$1 p=$2 b=${3-} tok hdr=(-s -H "Content-Type: application/json")
  tok=$(state_get accessToken)
  [ -n "$tok" ] && hdr+=(-H "itxinfei-callcenter-auth: $(state_get tokenType) $tok")
  if [ -n "$b" ]; then
    curl "${hdr[@]}" -X "$m" "$BASE$p" -d "$b"
  else
    curl "${hdr[@]}" -X "$m" "$BASE$p"
  fi
}

api_data() { # api_data METHOD PATH [BODY] → data 字段；失败打印 message 并退出 2
  local m=$1 p=$2 resp code
  resp=$(api "$@")
  code=$(jq -r '.code // -1' <<<"$resp" 2>/dev/null)
  if [ "$code" != "$SUCCESS_CODE" ]; then
    die "接口失败 [$m $p] → $(jq -r '.message // .' <<<"$resp" 2>/dev/null)"
  fi
  jq -c '.data // null' <<<"$resp"
}

jnum() { jq -r 'if type=="object" then (.code // .value // .type // "null") elif type=="null" then "null" else . end'; }

to_epoch() { # 兼容 "yyyy-MM-dd HH:mm:ss"、13 位毫秒与 10 位秒级时间戳
  local s=${1:-}
  [ -z "$s" ] && { echo ""; return; }
  if [[ "$s" =~ ^[0-9]{13}$ ]]; then echo $((s/1000));
  elif [[ "$s" =~ ^[0-9]{10}$ ]]; then echo "$s";
  else date -d "$s" +%s 2>/dev/null || echo ""; fi
}

urlenc() { printf %s "$1" | sed 's/ /%20/g'; }

# ---------------------------------------------------------------- login -----
cmd_login() {
  step "登录 $BASE"
  need L7_PWD
  local user=${L7_USER:-admin} body resp code
  body=$(jq -nc --arg u "$user" --arg p "$L7_PWD" \
    '{loginId:$u, passWord:$p, grantType:"password"}')
  resp=$(curl -s -H "Content-Type: application/json" -X POST "$BASE/auth/login" -d "$body")
  code=$(jq -r '.code // -1' <<<"$resp")
  if [ "$code" != "$SUCCESS_CODE" ]; then
    bad "登录失败：$(jq -r '.message // .' <<<"$resp")"
    exit 1
  fi
  state_set accessToken "$(jq -r '.data.accessToken' <<<"$resp")"
  state_set tokenType "$(jq -r '.data.tokenType // "Bearer"' <<<"$resp")"
  ok "已取 token（$(state_get tokenType) …）"
}

# ---------------------------------------------------------------- setup -----
cmd_setup() {
  step "下发真实中继 + 绑定 DID"
  need L7_TRUNK_HOST; need L7_TRUNK_LINE; need L7_DID; need L7_ROUTE_ID
  [ -n "$(state_get accessToken)" ] || cmd_login
  local tname=${L7_TRUNK_NAME:-l7-real-$(date +%Y%m%d)}
  local tport=${L7_TRUNK_PORT:-5060} ttype=${L7_TRUNK_TYPE:-3} connect=1
  [ -n "${L7_TRUNK_USER:-}" ] && connect=2

  local list tid tbody r
  list=$(api GET /trunk/list)
  tid=$(jq -r --arg n "$tname" '[.data[]? | select(.name==$n)][0].id // empty' <<<"$list")
  tbody=$(jq -nc --arg n "$tname" --arg h "$L7_TRUNK_HOST" --argjson pt "$tport" \
    --arg ln "$L7_TRUNK_LINE" --arg u "${L7_TRUNK_USER:-}" --arg p "${L7_TRUNK_PASS:-}" \
    --argjson ct "$connect" --argjson tt "$ttype" \
    '{name:$n, host:$h, port:$pt, lineNumber:$ln, authUsername:$u, authPassword:$p,
      connectType:$ct, trunkType:$tt, enabled:true}')
  if [ -n "$tid" ]; then
    api_data PUT /trunk "$(jq -nc --argjson id "$tid" --argjson b "$tbody" '$b + {id:$id}')" >/dev/null \
      && ok "更新中继 $tname (id=$tid)" || bad "更新中继失败"
  else
    api_data POST /trunk "$tbody" >/dev/null \
      && ok "新建中继 $tname" || bad "新建中继失败"
    tid=$(jq -r --arg n "$tname" '[.data[]? | select(.name==$n)][0].id // empty' <<<"$(api GET /trunk/list)")
  fi
  state_set trunkId "$tid"

  local dlist dbody
  dlist=$(api GET "/did/page?pageNum=1&pageSize=20&phone=$(urlenc "$L7_DID")")
  local did; did=$(jq -r --arg p "$L7_DID" '.data.list[]? | select(.phone==$p) | .id' <<<"$dlist" | head -1)
  dbody=$(jq -nc --arg p "$L7_DID" --argjson t "$tid" --argjson r "$L7_ROUTE_ID" \
    '{phone:$p, trunkId:$t, routeId:$r, enabled:true}')
  if [ -n "$did" ]; then
    api_data PUT /did "$(jq -nc --argjson id "$did" --argjson b "$dbody" '$b + {id:$id}')" >/dev/null \
      && ok "更新 DID $L7_DID → trunk=$tid route=$L7_ROUTE_ID (id=$did)"
  else
    api_data POST /did "$dbody" >/dev/null \
      && ok "新建 DID $L7_DID → trunk=$tid route=$L7_ROUTE_ID"
  fi
  state_set didPhone "$L7_DID"
  cat <<EOF
配置完成：
  trunkId=$tid（保存即下发 Asterisk pjsip，可在「中继管理」页核对同步状态）
  DID=$L7_DID → routeId=$L7_ROUTE_ID
下一步：人工用测试手机拨 $L7_DID 做一次呼入，然后跑 collect 取证。
EOF
}

# ------------------------------------------------------------- outbound -----
cmd_outbound() {
  step "外呼任务拨测"
  need L7_TEST_PHONE
  local tid; tid=$(state_get trunkId)
  [ -n "$tid" ] || die "缺少 trunkId，请先跑 setup"
  [ -n "$(state_get accessToken)" ] || cmd_login
  local name="l7-verify-$(date +%Y%m%d-%H%M)"
  local times=${L7_TIMES:-'["09:00-21:00"]'}
  local body=${L7_TASK_JSON:-$(jq -nc --arg n "$name" --argjson l "$tid" --argjson ts "$times" \
    '{name:$n, startWay:1, lineId:($l|tostring), times:$ts}')}
  local r task_id st
  r=$(api_data POST /outbound "$body")
  task_id=$(jq -r 'if .==null or .==false then empty else tostring end' <<<"$r")
  [ -n "$task_id" ] || die "创建任务未返回 id：$r"
  state_set taskId "$task_id"
  ok "任务 $name (id=$task_id)"

  api_data POST "/outbound/$task_id/phones" \
    "$(jq -nc --arg p "$L7_TEST_PHONE" '{phones:$p}')" >/dev/null
  ok "已导入测试号码 $L7_TEST_PHONE"

  api_data POST "/outbound/$task_id/start" >/dev/null && ok "任务已启动"
  echo "  轮询任务状态（最多 60s）…"
  for i in $(seq 1 12); do
    sleep 5
    st=$(api GET "/outbound/$task_id/stats")
    printf '  [%02ds] %s\n' "$((i*5))" "$(jq -c '.data // {}' <<<"$st")"
    local fin; fin=$(jq -r '.data.finishCount // 0' <<<"$st")
    [ "${fin:-0}" -gt 0 ] 2>/dev/null && break
  done
  cat <<EOF
外呼拨测结束：任务 id=$task_id。
  若未产生 CDR：检查中继注册（ps_endpoints）、拨号计划与并发配置。
  接着跑 collect 查看判定结果。
EOF
}

# -------------------------------------------------------------- collect -----
cmd_collect() {
  step "CDR 取证与判定"
  local win=${L7_WINDOW_MIN:-60}
  local phone=${L7_TEST_PHONE:-$(state_get didPhone)}
  [ -n "$phone" ] || die "collect 需要 L7_TEST_PHONE"
  [ -n "$(state_get accessToken)" ] || cmd_login
  local begin end resp total
  begin=$(date -d "-$win minutes" "+%Y-%m-%d %H:%M:%S")
  end=$(date "+%Y-%m-%d %H:%M:%S")
  resp=$(api GET "/cdr/page?pageNum=1&pageSize=50&beginTime=$(urlenc "$begin")&endTime=$(urlenc "$end")&phone=$(urlenc "$phone")")
  total=$(jq -r '.data.total // 0' <<<"$resp")
  [ "${total:-0}" = "0" ] && warn "窗口内无 CDR（$begin ~ $end，phone=$phone）"

  local report; report=$(mktemp)
  {
    echo "# L7 验收证据（$begin ~ $end）"
    echo
    echo "过滤 phone=$phone，共 $total 条。判据：接通=answerTime 非空且时长≥10s；录音=GET /cdr/{id}/recording.url 非空。"
    echo
    echo "| id | 类型 | 状态 | 挂断码 | 号码 | 振铃 | 接听 | 挂断 | 时长s | 录音 | 转接 | AI轮次 |"
    echo "|---|---|---|---|---|---|---|---|---|---|---|---|"
  } > "$report"

  # 明细行 + 汇总计数（同一循环完成，避免管道子 shell 丢计数）
  local pass_in=0 fail_in=0 pass_out=0 fail_out=0 rec_ok=0 rec_miss=0
  while read -r row; do
    [ -z "$row" ] && continue
    local id type state hs ans ring hang dur="" rec="无" tr="-" tn="-" ae he
    id=$(jq -r '.id' <<<"$row"); type=$(jq -r '.type' <<<"$row"|jnum)
    state=$(jq -r '.state' <<<"$row"|jnum); hs=$(jq -r '.hangupState' <<<"$row"|jnum)
    ring=$(jq -r '.ringTime // ""' <<<"$row"); ans=$(jq -r '.answerTime // ""' <<<"$row")
    hang=$(jq -r '.hangupTime // ""' <<<"$row")
    ae=$(to_epoch "$ans"); he=$(to_epoch "$hang")
    [ -n "$ae" ] && [ -n "$he" ] && dur=$((he-ae))
    if [ -n "$dur" ] && [ "$dur" -ge 10 ]; then
      local rv; rv=$(api GET "/cdr/$id/recording")
      [ "$(jq -r '.data.url // ""' <<<"$rv")" != "" ] && rec="有"
    fi
    [ "${type:-0}" = "1" ] && tr=$(jq -r '(.data|length)//"-"' <<<"$(api GET "/cdr/$id/transfers")")
    [ "${type:-0}" = "2" ] && tn=$(jq -r '(.data|length)//"-"' <<<"$(api GET "/cdr/$id/turns")")
    printf '| %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | %s |\n' \
      "$id" "$type" "$state" "$hs" "$(jq -r '.phone // ""' <<<"$row")" \
      "$ring" "$ans" "$hang" "${dur:--}" "$rec" "$tr" "$tn" >> "$report"
    if [ "${type:-0}" = "1" ]; then
      [ -n "$dur" ] && [ "$dur" -ge 10 ] && pass_in=$((pass_in+1)) || fail_in=$((fail_in+1))
    elif [ "${type:-0}" = "2" ]; then
      [ -n "$dur" ] && [ "$dur" -ge 10 ] && pass_out=$((pass_out+1)) || fail_out=$((fail_out+1))
    fi
    [ "$rec" = "有" ] && rec_ok=$((rec_ok+1)) || rec_miss=$((rec_miss+1))
  done < <(jq -c '.data.list[]?' <<<"$resp")

  {
    echo
    echo "## 判定汇总"
    echo
    echo "- 呼入接通（U1）：PASS=$pass_in FAIL=$fail_in"
    echo "- 呼出接通（U3）：PASS=$pass_out FAIL=$fail_out"
    echo "- 录音留存（U6）：有=$rec_ok 无=$rec_miss"
    echo "- U2 保持/咨询/三方、U4 队列/SLA、U5 AI、U7 租户隔离：看表中证据列人工对照 docs/49 §4.3。"
    echo
    if [ "$pass_in" -gt 0 ] && [ "$pass_out" -gt 0 ] && [ "$rec_miss" -eq 0 ]; then
      echo "**硬判据全过：呼入、呼出、录音均达标。**"
    else
      echo "**硬判据未全过**：按 FAIL 项排查（上方证据行）。"
    fi
  } >> "$report"

  cat "$report"
  [ -n "${L7_OUT:-}" ] && cp "$report" "$L7_OUT" && printf '\n报告已写入 %s\n' "$L7_OUT"
  rm -f "$report"
  [ "$FAIL" = 0 ]
}

cmd_report() {
  [ -n "${L7_OUT:-}" ] && [ -f "$L7_OUT" ] && cat "$L7_OUT" || die "没有报告文件（collect 时用 L7_OUT=... 指定）"
}

case "${1:-}" in
  login)    cmd_login ;;
  setup)    cmd_setup ;;
  outbound) cmd_outbound ;;
  collect)  cmd_collect ;;
  report)   cmd_report ;;
  ""|-h|--help) sed -n '3,34p' "$0" | sed 's/^# \{0,1\}//' ;;
  *) die "未知子命令 $1（可用：login setup outbound collect report）" ;;
esac

exit 0
