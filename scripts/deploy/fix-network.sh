#!/bin/bash
# =============================================================================
# 88 测试环境重启后网络自愈：ufw routed 策略回退 + Docker 端口映射失效
# 用途：机器重启后外部访问 3306/6379/8848/9200/9000 等端口不通时跑一遍。
# 用法： bash scripts/deploy/fix-network.sh
# 幂等：可重复执行；未检测到 ufw 回退时不会重启 Docker。
# 前置：执行者需有 sudo 权限且能交互输入 sudo 密码（88 的 itxinfei 非免密）。
# =============================================================================
set -uo pipefail

# 放行端口白名单与 docs/50 §3 的实测清单一致；新增服务端口在此维护
PORTS=(3306 6379 8848 9848 9200 9000 9001 4573 8091 8089 8443 8092 8093)
# L7 真机中继段：SIP 信令 + Asterisk RTP（rtp.conf rtpstart=10000 rtpend=20000，host 网络）
# 范围规则由 ufw 一条搞定；正式部署建议按并发上限收窄 RTP 段（每路 2 个端口）
SIP_RULES=("5060/tcp" "5060/udp" "10000:20000/udp")
CORE_CONTAINERS=(mysql redis nacos asterisk seata seata-namingserver)

FAIL=0
ok()    { printf '  OK   %s\n' "$*"; }
bad()   { printf '  FAIL %s\n' "$*"; FAIL=$((FAIL+1)); }
warn()  { printf '  WARN %s\n' "$*"; }
step()  { printf '\n== %s ==\n' "$*"; }

SUDO=""
[ "$(id -u)" -ne 0 ] && SUDO="sudo"

# --- 1. ufw 默认策略 -------------------------------------------------------
step "1. ufw 状态与默认策略"
UFW_ACTIVE=0
if command -v ufw >/dev/null 2>&1 && $SUDO ufw status 2>/dev/null | grep -q '^Status: active'; then
  UFW_ACTIVE=1
  DEFAULT_LINE=$($SUDO ufw status verbose 2>/dev/null | grep '^Default:')
  if echo "$DEFAULT_LINE" | grep -q 'allow (routed)'; then
    ok "ufw active，routed 已是 allow：$DEFAULT_LINE"
  elif echo "$DEFAULT_LINE" | grep -q 'routed'; then
    warn "ufw active，但 routed 被回退为 deny：$DEFAULT_LINE"
    $SUDO ufw default allow routed >/dev/null
    $SUDO ufw reload >/dev/null
    ok "已恢复 default allow routed 并 reload"
  else
    warn "ufw active，但版本输出不含 routed 项，请人工确认：$DEFAULT_LINE"
  fi
else
  warn "ufw 未安装或非 active，跳过 ufw 段（若端口仍不通再查其它防火墙）"
fi

# --- 2. 端口放行（幂等） ---------------------------------------------------
step "2. 端口放行"
if [ "$UFW_ACTIVE" = 1 ]; then
  for p in "${PORTS[@]}"; do
    out=$($SUDO ufw allow "$p/tcp" 2>&1 || true)
    if echo "$out" | grep -qi 'already exists'; then
      ok "port $p/tcp 规则已存在"
    elif echo "$out" | grep -qi 'added'; then
      ok "port $p/tcp 已放行"
    else
      warn "port $p/tcp 放行结果待确认：$out"
    fi
  done
  for spec in "${SIP_RULES[@]}"; do
    out=$($SUDO ufw allow "$spec" 2>&1 || true)
    if echo "$out" | grep -qi 'already exists'; then
      ok "sip rule $spec 已存在"
    elif echo "$out" | grep -qi 'added'; then
      ok "sip rule $spec 已放行"
    else
      warn "sip rule $spec 放行结果待确认：$out"
    fi
  done
  $SUDO ufw reload >/dev/null 2>&1 || warn "ufw reload 返回非 0，忽略"
else
  warn "ufw 未 active，跳过端口放行"
fi

# --- 3. 按需重启 Docker ----------------------------------------------------
step "3. Docker 网络"
NEED_RESTART=0
if [ "$UFW_ACTIVE" = 1 ]; then
  DEFAULT_LINE=$($SUDO ufw status verbose 2>/dev/null | grep '^Default:')
  echo "$DEFAULT_LINE" | grep -q 'allow (routed)' || NEED_RESTART=1
fi
# ufw 段不可用时，只要核心容器有缺失/退出就重启一次
missing=0
for c in "${CORE_CONTAINERS[@]}"; do
  st=$(docker inspect -f '{{.State.Status}}' "$c" 2>/dev/null || echo missing)
  [ "$st" != "running" ] && missing=$((missing+1))
done
[ "$missing" -gt 0 ] && NEED_RESTART=1

if [ "$NEED_RESTART" = 1 ]; then
  warn "需要重建 Docker 网络（ufw 回退或核心容器异常，异常数 $missing）"
  $SUDO systemctl restart docker >/dev/null 2>&1 \
    && ok "systemctl restart docker 完成" \
    || { bad "systemctl restart docker 失败，检查 sudo 权限"; exit 1; }
  echo "  等待核心容器拉起（最多 90s）…"
  ready=0
  for _ in $(seq 1 30); do
    ready=0
    for c in "${CORE_CONTAINERS[@]}"; do
      st=$(docker inspect -f '{{.State.Status}}' "$c" 2>/dev/null || echo missing)
      [ "$st" = "running" ] && ready=$((ready+1))
    done
    [ "$ready" -eq "${#CORE_CONTAINERS[@]}" ] && break
    sleep 3
  done
  if [ "$ready" -eq "${#CORE_CONTAINERS[@]}" ]; then
    ok "核心容器全部 running"
  else
    bad "仍有 $(( ${#CORE_CONTAINERS[@]} - ready )) 个核心容器未 running，看 docker ps / docker logs"
  fi
else
  ok "未检测到回退，跳过 Docker 重启"
fi

# --- 4. 复验端口监听 -------------------------------------------------------
step "4. 端口监听复验"
for p in "${PORTS[@]}"; do
  if ss -lnt 2>/dev/null | grep -q ":$p "; then
    ok "port $p listen"
  else
    bad "port $p 未监听"
  fi
done

step "结果"
if [ "$FAIL" = 0 ]; then
  echo "网络自愈完成。接着跑全量自检： bash scripts/deploy/check-env.sh"
else
  echo "有 $FAIL 项失败，先按上面 FAIL 项排查，再跑 check-env.sh 复核"
fi
exit 0
