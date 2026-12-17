#!/usr/bin/env bash
#
# claude-doctor.sh — Claude Code / AI 工具链本地体检与安全修复
#
# 默认只体检、不修改；--fix 仅做安全修复（先备份，绝不删除 MCP/skill）。
# 兼容 macOS 自带 bash 3.2 与常见 Linux bash；只依赖 coreutils + grep/sed/awk，
# JSON 解析优先 jq，其次 python3。
#
# 用法：bash scripts/claude-doctor.sh [--fix] [--json] [--report <path>] [--project <dir>]

set -o pipefail

SCRIPT_VERSION="1.0.0"
MODE="report"
OUTPUT_JSON=0
PROJECT_ROOT=""
REPORT_FILE=""
BACKUP_BASE="${HOME:-/tmp}/.claude-doctor-backup"
TMP_DIR=""
FINDINGS_TSV=""
CHECKS_TSV=""
FIX_LOG_TSV=""
SKILLS_TSV=""
ALL_MCP_TSV=""
SECRET_LIST=""
BACKUP_DIR=""

usage() {
  cat <<'EOF'
claude-doctor.sh — Claude Code 本地体检与安全修复

用法:
  bash scripts/claude-doctor.sh [选项]

模式:
  （默认）report   只体检并输出报告，不修改任何文件
  --fix            仅做安全修复（修改前先备份），绝不删除 MCP / skill

选项:
  --json           额外把结果以 JSON 输出到 stdout（报告文件仍会生成）
  --report <path>  指定报告路径（默认 ./claude-doctor-report.md）
  --project <dir>  指定项目根（默认 git 根目录，否则当前目录）
  -h, --help       显示本帮助

安全约定:
  - 只读扫描 ~/.claude*、~/.aiglobal、项目配置与规则文件
  - 疑似密钥只报文件与行号，绝不输出密钥值
  - --fix 备份到 ~/.claude-doctor-backup/<timestamp>/（目录 700、文件 600）
EOF
}

log() { printf '%s\n' "$*" >&2; }
have() { command -v "$1" >/dev/null 2>&1; }

sanitize() {
  printf '%s' "$1" | tr '\t\n' '  ' | tr -d '\r'
}

add_check() {
  printf '%s\t%s\t%s\n' "$(sanitize "$1")" "$(sanitize "$2")" "$(sanitize "$3")" >> "$CHECKS_TSV"
}

add_finding() {
  # 参数：severity code location evidence advice fixable(yes/no)
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' \
    "$(sanitize "$1")" "$(sanitize "$2")" "$(sanitize "$3")" \
    "$(sanitize "$4")" "$(sanitize "$5")" "$(sanitize "$6")" >> "$FINDINGS_TSV"
}

count_sev() { awk -F'\t' -v s="$1" '$1==s{c++} END{print c+0}' "$FINDINGS_TSV"; }
count_fixable() { awk -F'\t' '$6=="yes"{c++} END{print c+0}' "$FINDINGS_TSV"; }

cleanup() {
  if [ -n "$TMP_DIR" ] && [ -d "$TMP_DIR" ]; then
    rm -rf "$TMP_DIR"
  fi
}

# ---------- 参数解析 ----------
while [ $# -gt 0 ]; do
  case "$1" in
    --fix)     MODE="fix"; shift ;;
    --json)    OUTPUT_JSON=1; shift ;;
    --report)  REPORT_FILE="$2"; shift 2 ;;
    --project) PROJECT_ROOT="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) log "未知参数：$1"; usage; exit 2 ;;
  esac
done

# ---------- 初始化 ----------
if [ -z "$PROJECT_ROOT" ]; then
  if git -C "$PWD" rev-parse --show-toplevel >/dev/null 2>&1; then
    PROJECT_ROOT=$(git -C "$PWD" rev-parse --show-toplevel)
  else
    PROJECT_ROOT="$PWD"
  fi
fi
PROJECT_ROOT=$(cd "$PROJECT_ROOT" 2>/dev/null && pwd) || { log "项目根不存在：$PROJECT_ROOT"; exit 2; }

if [ -z "$REPORT_FILE" ]; then
  REPORT_FILE="$PWD/claude-doctor-report.md"
fi
mkdir -p "$(dirname "$REPORT_FILE")" 2>/dev/null

TMP_DIR=$(mktemp -d 2>/dev/null) || { log "无法创建临时目录"; exit 3; }
trap cleanup EXIT INT TERM
FINDINGS_TSV="$TMP_DIR/findings.tsv"
CHECKS_TSV="$TMP_DIR/checks.tsv"
FIX_LOG_TSV="$TMP_DIR/fixes.tsv"
SKILLS_TSV="$TMP_DIR/skills.tsv"
ALL_MCP_TSV="$TMP_DIR/all_mcp.tsv"
SECRET_LIST="$TMP_DIR/secret_files.txt"
: > "$FINDINGS_TSV"; : > "$CHECKS_TSV"; : > "$FIX_LOG_TSV"
: > "$SKILLS_TSV"; : > "$ALL_MCP_TSV"; : > "$SECRET_LIST"

NOW=$(date '+%Y-%m-%d %H:%M:%S %z' 2>/dev/null || date)

# ---------- JSON 工具 ----------
json_valid() {
  f="$1"
  [ -f "$f" ] || return 1
  if have jq; then
    jq empty "$f" >/dev/null 2>&1
    return $?
  fi
  if have python3; then
    python3 -c 'import json,sys; json.load(open(sys.argv[1], encoding="utf-8"))' "$f" >/dev/null 2>&1
    return $?
  fi
  # 无 jq/python3：退化为大括号/方括号配平粗检
  python_fallback=$(awk '{ for(i=1;i<=length($0);i++){c=substr($0,i,1); if(c=="{")o++; if(c=="}")o--; if(c=="[")a++; if(c=="]")a--}} END{print o"|"a}' "$f")
  case "$python_fallback" in
    "0|0") return 0 ;;
    *) return 1 ;;
  esac
}

mcp_entries() {
  # 输出 name<TAB>command-url
  f="$1"
  [ -f "$f" ] || return 0
  if have jq; then
    jq -r '.mcpServers // {} | to_entries[] | [.key, (((.value.command // "") + " " + (((.value.args // []) | map(tostring) | join(" "))) + " " + (.value.url // "")))] | @tsv' "$f" 2>/dev/null
    return 0
  fi
  if have python3; then
    python3 - "$f" <<'PY' 2>/dev/null
import json, sys
try:
    with open(sys.argv[1], encoding="utf-8") as fh:
        obj = json.load(fh)
except Exception:
    sys.exit(0)
servers = obj.get("mcpServers") or {}
if not isinstance(servers, dict):
    sys.exit(0)
for name, val in servers.items():
    cmd = ""
    if isinstance(val, dict):
        parts = [str(val.get("command", ""))]
        args = val.get("args") or []
        if isinstance(args, list):
            parts.append(" ".join(str(a) for a in args))
        parts.append(str(val.get("url", "")))
        cmd = " ".join(parts)
    print("%s\t%s" % (name, cmd))
PY
    return 0
  fi
  return 0
}

classify_mcp() {
  # 依据 name + command 归类：browser / github / db / other
  s=$(printf '%s %s' "$1" "$2" | tr 'ABCDEFGHIJKLMNOPQRSTUVWXYZ' 'abcdefghijklmnopqrstuvwxyz')
  case "$s" in
    *playwright*|*puppeteer*|*browser*|*chrome*|*chromium*|*selenium*|*devtools*) echo "browser" ;;
    *github*|*octokit*) echo "github" ;;
    *mysql*|*postgres*|*sqlite*|*mongo*|*database*|*prisma*|*jdbc*|*" pg "*) echo "db" ;;
    *) echo "other" ;;
  esac
}

skill_ok() {
  f="$1"
  first=$(head -n 1 "$f" 2>/dev/null | tr -d '\r' | tr -d '[:space:]')
  [ "$first" = "---" ] || return 1
  head -n 40 "$f" 2>/dev/null | grep -q '^name:' || return 1
  head -n 40 "$f" 2>/dev/null | grep -q '^description:' || return 1
  return 0
}

# ---------- 检查项：目标路径 ----------
add_path_check() {
  label="$1"; path="$2"
  if [ -e "$path" ]; then
    add_check "$label" "存在" "$path"
  else
    add_check "$label" "缺失" "$path"
  fi
}

add_path_check "全局配置 ~/.claude.json"                 "$HOME/.claude.json"
add_path_check "全局设置 ~/.claude/settings.json"        "$HOME/.claude/settings.json"
add_path_check "全局 skills ~/.claude/skills"            "$HOME/.claude/skills"
add_path_check "全局 plugins ~/.claude/plugins"          "$HOME/.claude/plugins"
add_path_check "项目 MCP 配置 .mcp.json"                 "$PROJECT_ROOT/.mcp.json"
add_path_check "项目 .claude/"                           "$PROJECT_ROOT/.claude"
add_path_check "项目 CLAUDE.md"                          "$PROJECT_ROOT/CLAUDE.md"
add_path_check "项目 AGENTS.md"                          "$PROJECT_ROOT/AGENTS.md"
add_path_check "Cursor 规则 .cursor/rules"               "$PROJECT_ROOT/.cursor/rules"
add_path_check "Copilot 指令 .github/copilot-instructions.md" "$PROJECT_ROOT/.github/copilot-instructions.md"
add_path_check "Trae 规则 .trae/rules"                   "$PROJECT_ROOT/.trae/rules"
add_path_check "Windsurf 规则 .windsurfrules"            "$PROJECT_ROOT/.windsurfrules"
add_path_check "Cline 规则 .clinerules"                  "$PROJECT_ROOT/.clinerules"
add_path_check "全局规则 ~/.aiglobal/.rulesync/rules/CLAUDE.md" "$HOME/.aiglobal/.rulesync/rules/CLAUDE.md"
add_path_check "全局工具链 ~/.aiglobal/ui-kit"           "$HOME/.aiglobal/ui-kit"

# ---------- JSON 合法性 ----------
for jf in \
  "$HOME/.claude.json" \
  "$HOME/.claude/settings.json" \
  "$PROJECT_ROOT/.mcp.json" \
  "$PROJECT_ROOT/.claude/settings.json" \
  "$PROJECT_ROOT/.claude/settings.local.json"; do
  [ -f "$jf" ] || continue
  if ! json_valid "$jf"; then
    add_finding "critical" "JSON_INVALID" "$jf" "JSON 解析失败（语法错误）" "修正 JSON 语法后重新运行" "no"
  else
    add_check "JSON 合法性：$jf" "通过" "可被 jq/python3 解析"
  fi
done

# ---------- MCP ----------
mcp_entries "$HOME/.claude.json"     > "$TMP_DIR/global_mcp.tsv"
mcp_entries "$PROJECT_ROOT/.mcp.json" > "$TMP_DIR/proj_mcp.tsv"

append_mcp_category() {
  src="$1"; file="$2"
  [ -s "$file" ] || return 0
  while IFS=$'\t' read -r name cmd; do
    [ -n "$name" ] || continue
    cat=$(classify_mcp "$name" "$cmd")
    printf '%s\t%s\t%s\n' "$src" "$name" "$cat" >> "$ALL_MCP_TSV"
  done < "$file"
}
append_mcp_category "global"  "$TMP_DIR/global_mcp.tsv"
append_mcp_category "project" "$TMP_DIR/proj_mcp.tsv"

# 全局与项目重名
if [ -s "$TMP_DIR/global_mcp.tsv" ] && [ -s "$TMP_DIR/proj_mcp.tsv" ]; then
  cut -f1 "$TMP_DIR/global_mcp.tsv" | sort -u > "$TMP_DIR/g_mcp.names"
  cut -f1 "$TMP_DIR/proj_mcp.tsv"   | sort -u > "$TMP_DIR/p_mcp.names"
  comm -12 "$TMP_DIR/g_mcp.names" "$TMP_DIR/p_mcp.names" 2>/dev/null | while IFS= read -r n; do
    [ -n "$n" ] || continue
    add_finding "warning" "MCP_DUPLICATE" "~/.claude.json + .mcp.json" \
      "同名 MCP：$n（全局与项目重复）" "只保留项目级定义，或改名区分" "no"
  done
fi

# 同类多个（browser / github / db）
for cat in browser github db; do
  cnt=$(awk -F'\t' -v c="$cat" '$3==c{n++} END{print n+0}' "$ALL_MCP_TSV")
  if [ "$cnt" -gt 1 ]; then
    names=$(awk -F'\t' -v c="$cat" '$3==c{printf "%s(%s) ", $2, $1}' "$ALL_MCP_TSV")
    upper=$(printf '%s' "$cat" | tr 'abcdefghijklmnopqrstuvwxyz' 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')
    add_finding "warning" "MCP_MULTI_$upper" "MCP 配置" \
      "检测到 $cnt 个 $cat 类 MCP：$names" "只保留一个，其余禁用（本脚本不自动删除）" "no"
  fi
done

# ---------- Skill ----------
scan_skills() {
  dir="$1"; src="$2"
  [ -d "$dir" ] || return 0
  find "$dir" -maxdepth 2 -type f -name 'SKILL.md' 2>/dev/null | sort | while IFS= read -r sk; do
    [ -n "$sk" ] || continue
    name=$(basename "$(dirname "$sk")")
    printf '%s\t%s\t%s\n' "$name" "$src" "$sk" >> "$SKILLS_TSV"
    if ! skill_ok "$sk"; then
      add_finding "warning" "SKILL_FRONTMATTER" "$sk" \
        "缺少或非法 YAML frontmatter（需以 --- 开头并含 name/description）" \
        "补齐 frontmatter" "no"
    fi
  done
}
scan_skills "$HOME/.claude/skills" "global"
scan_skills "$PROJECT_ROOT/.claude/skills" "project"

if [ -s "$SKILLS_TSV" ]; then
  cut -f1 "$SKILLS_TSV" | sort | uniq -d | while IFS= read -r n; do
    [ -n "$n" ] || continue
    locs=$(awk -F'\t' -v n="$n" '$1==n{printf "%s ", $3}' "$SKILLS_TSV")
    add_finding "warning" "SKILL_DUPLICATE" "~/.claude/skills + .claude/skills" \
      "skill 重名：$n（$locs）" "合并或重命名，避免上下文冲突" "no"
  done
fi

# ---------- 文档引用路径 ----------
md_ref_exists() {
  tok="$1"; basedir="$2"
  case "$tok" in
    */*)
      for p in "$PROJECT_ROOT/$tok" "$basedir/$tok" "$basedir/src/$tok" "$PROJECT_ROOT/src/$tok"; do
        [ -e "$p" ] && return 0
      done
      return 1
      ;;
    DESIGN.md|AGENTS.md|CLAUDE.md|README.md|README.en.md)
      [ -e "$PROJECT_ROOT/$tok" ] && return 0
      return 1
      ;;
    *) return 0 ;;  # 裸文件名（如 main.less）启发式跳过，避免误报
  esac
}

scan_md_refs() {
  file="$1"
  [ -f "$file" ] || return 0
  basedir=$(dirname "$file")
  grep -oE '`[^`]+`' "$file" 2>/dev/null | sed 's/^`//; s/`$//' | sort -u | while IFS= read -r tok; do
    [ -n "$tok" ] || continue
    case "$tok" in
      *://*) continue ;;
      *'$'*) continue ;;
      *'*'*) continue ;;
      *'{'*|*'}'*) continue ;;
      *'('*|*')'*) continue ;;
      *'<'*|*'>'*) continue ;;
      *' '*|*'"'*|*"'"*) continue ;;
      '~/'*) continue ;;   # 机器级路径单独按存在性报告
      *) ;;
    esac
    if ! md_ref_exists "$tok" "$basedir"; then
      add_finding "warning" "MD_REF_MISSING" "$file" \
        "引用路径不存在：$tok" "核对路径或更新文档" "no"
    fi
  done
}

find "$PROJECT_ROOT" -maxdepth 2 -type f \( -name 'CLAUDE.md' -o -name 'AGENTS.md' \) 2>/dev/null \
  | grep -v '/\.git/' | sort -u | while IFS= read -r md; do
      scan_md_refs "$md"
    done

# ---------- 疑似密钥（只报位置，绝不输出值） ----------
add_secret_file() { [ -f "$1" ] && printf '%s\n' "$1" >> "$SECRET_LIST"; }
add_secret_file "$PROJECT_ROOT/CLAUDE.md"
add_secret_file "$PROJECT_ROOT/AGENTS.md"
add_secret_file "$PROJECT_ROOT/.mcp.json"
add_secret_file "$PROJECT_ROOT/.claude/settings.json"
add_secret_file "$PROJECT_ROOT/.claude/settings.local.json"
add_secret_file "$PROJECT_ROOT/.github/copilot-instructions.md"
add_secret_file "$PROJECT_ROOT/.windsurfrules"
add_secret_file "$PROJECT_ROOT/.clinerules"
add_secret_file "$HOME/.claude.json"
add_secret_file "$HOME/.claude/settings.json"
add_secret_file "$HOME/.aiglobal/.rulesync/rules/CLAUDE.md"

find "$PROJECT_ROOT/.cursor/rules" "$PROJECT_ROOT/.trae/rules" -maxdepth 2 -type f 2>/dev/null \
  | while IFS= read -r f; do add_secret_file "$f"; done
# 模块级 AGENTS.md/CLAUDE.md 也纳入扫描
find "$PROJECT_ROOT" -maxdepth 2 -type f \( -name 'AGENTS.md' -o -name 'CLAUDE.md' \) 2>/dev/null \
  | grep -v '/\.git/' | while IFS= read -r f; do add_secret_file "$f"; done

scan_secret_pattern() {
  file="$1"; label="$2"; pat="$3"
  lines=$(grep -nE "$pat" "$file" 2>/dev/null | cut -d: -f1 | tr '\n' ' ' | sed 's/ *$//')
  if [ -n "$lines" ]; then
    add_finding "critical" "SECRET_SUSPECT" "$file" \
      "疑似 $label 出现在第 $lines 行（已脱敏，不展示内容）" \
      "移除并轮换该密钥，改用环境变量或密钥管理" "no"
  fi
}

if [ -s "$SECRET_LIST" ]; then
  sort -u "$SECRET_LIST" > "$TMP_DIR/secret_files.sorted"
  while IFS= read -r sf; do
    [ -f "$sf" ] || continue
    scan_secret_pattern "$sf" "OpenAI 风格 sk-" 'sk-[A-Za-z0-9_-]{8,}'
    scan_secret_pattern "$sf" "GitHub PAT ghp_" 'ghp_[A-Za-z0-9]{20,}'
    scan_secret_pattern "$sf" "AWS AKIA" 'AKIA[0-9A-Z]{16}'
    scan_secret_pattern "$sf" "Bearer token" 'Bearer [A-Za-z0-9._-]{8,}'
  done < "$TMP_DIR/secret_files.sorted"
fi

# ---------- .gitignore ----------
GI="$PROJECT_ROOT/.gitignore"
if [ -f "$GI" ]; then
  add_check ".gitignore 存在" "存在" "$GI"
  if grep -Eq '^/?\.cursor/?$' "$GI"; then
    add_check "忽略 .cursor/" "通过" "已包含 .cursor/"
  else
    add_finding "warning" "GITIGNORE_CURSOR" "$GI" ".gitignore 未忽略 .cursor/" \
      "追加 .cursor/（--fix 可自动补充）" "yes"
  fi
  if grep -Eq '^/?\.trae/?$' "$GI"; then
    add_check "忽略 .trae/" "通过" "已包含 .trae/"
  else
    add_finding "warning" "GITIGNORE_TRAE" "$GI" ".gitignore 未忽略 .trae/" \
      "追加 .trae/（--fix 可自动补充）" "yes"
  fi
  if grep -Eq '^/?docs/?($|\*)|^/docs/' "$GI"; then
    add_check "docs 忽略规则" "存在" "docs 有忽略规则"
    if grep -Eq '^/docs/\*\*/\*\.md' "$GI" && ! grep -Eq '^!/docs/约束' "$GI"; then
      add_finding "info" "GITIGNORE_DOCS_EXCEPTION" "$GI" \
        "docs/**/*.md 被忽略，且无 docs/约束 例外，审计文档不会入库" \
        "如需入库，追加 !/docs/约束/*.md（--fix 可自动补充）" "yes"
    fi
  else
    add_finding "warning" "GITIGNORE_DOCS" "$GI" ".gitignore 未忽略 docs/" \
      "确认是否需要忽略 docs/（--fix 不处理此项）" "no"
  fi
else
  add_check ".gitignore 存在" "缺失" "$GI"
  add_finding "warning" "GITIGNORE_MISSING" "$PROJECT_ROOT" "项目根无 .gitignore" \
    "如需忽略 .cursor/.trae/docs，请先建立 .gitignore" "no"
fi

# ---------- 安全修复（--fix） ----------
ensure_backup() {
  if [ -z "$BACKUP_DIR" ]; then
    BACKUP_DIR="$BACKUP_BASE/$(date '+%Y%m%d-%H%M%S' 2>/dev/null || echo manual)"
    mkdir -p "$BACKUP_DIR" 2>/dev/null || { log "无法创建备份目录：$BACKUP_DIR"; exit 3; }
    chmod 700 "$BACKUP_DIR" 2>/dev/null
  fi
}

backup_copy() {
  f="$1"
  [ -f "$f" ] || return 0
  ensure_backup
  dest="$BACKUP_DIR/$(printf '%s' "$f" | tr '/' '_')"
  if cp -p "$f" "$dest" 2>/dev/null; then
    chmod 600 "$dest" 2>/dev/null
    printf 'backup\t%s\t%s\n' "$f" "$dest" >> "$FIX_LOG_TSV"
  else
    printf 'backup-fail\t%s\t%s\n' "$f" "$dest" >> "$FIX_LOG_TSV"
  fi
}

fix_claude_pointer() {
  target="$PROJECT_ROOT/CLAUDE.md"
  agents="$PROJECT_ROOT/AGENTS.md"
  [ -f "$agents" ] || return 0
  if [ ! -f "$target" ]; then
    {
      printf '# CLAUDE.md\n\n'
      printf '> 由 claude-doctor 生成：项目规则真源见 AGENTS.md，本文件仅作指针。\n\n'
      printf '## 指针对齐\n\n'
      printf -- '- 项目规则：[AGENTS.md](AGENTS.md)\n'
      if [ -f "$PROJECT_ROOT/DESIGN.md" ]; then
        printf -- '- 设计令牌：[DESIGN.md](DESIGN.md)\n'
      fi
    } > "$target"
    printf 'create\t%s\t补 CLAUDE.md 指针文件\n' "$target" >> "$FIX_LOG_TSV"
  elif ! grep -q 'AGENTS\.md' "$target"; then
    backup_copy "$target"
    {
      printf '\n<!-- claude-doctor: pointer start -->\n'
      printf '## 指针对齐（claude-doctor 自动补充）\n\n'
      printf -- '- 项目规则：[AGENTS.md](AGENTS.md)\n'
      if [ -f "$PROJECT_ROOT/DESIGN.md" ]; then
        printf -- '- 设计令牌：[DESIGN.md](DESIGN.md)\n'
      fi
      printf '<!-- claude-doctor: pointer end -->\n'
    } >> "$target"
    printf 'append\t%s\t补 AGENTS.md 指针段\n' "$target" >> "$FIX_LOG_TSV"
  fi
}

fix_gitignore() {
  gi="$PROJECT_ROOT/.gitignore"
  [ -f "$gi" ] || return 0
  need_cursor=0; need_trae=0; need_exc=0
  grep -Eq '^/?\.cursor/?$' "$gi" || need_cursor=1
  grep -Eq '^/?\.trae/?$'   "$gi" || need_trae=1
  if grep -Eq '^/docs/\*\*/\*\.md' "$gi" && ! grep -Eq '^!/docs/约束' "$gi"; then
    need_exc=1
  fi
  if [ "$need_cursor" -eq 0 ] && [ "$need_trae" -eq 0 ] && [ "$need_exc" -eq 0 ]; then
    return 0
  fi
  backup_copy "$gi"
  {
    printf '\n# claude-doctor: AI 工具本地目录与文档例外（自动补充）\n'
    [ "$need_cursor" -eq 1 ] && printf '.cursor/\n'
    [ "$need_trae" -eq 1 ] && printf '.trae/\n'
    [ "$need_exc" -eq 1 ] && printf '!/docs/约束/*.md\n'
    printf '# claude-doctor: end\n'
  } >> "$gi"
  printf 'append\t%s\t补 AI 目录忽略/文档例外\n' "$gi" >> "$FIX_LOG_TSV"
}

if [ "$MODE" = "fix" ]; then
  fix_claude_pointer
  fix_gitignore
  if [ -s "$FIX_LOG_TSV" ]; then
    add_check "安全修复" "已执行" "备份目录：${BACKUP_DIR:-未产生备份}"
  else
    add_check "安全修复" "无改动" "没有需要自动修复的项"
  fi
  # 明确声明不做的事
  add_check "MCP/skill 自动删除" "未执行" "按安全约定，始终不自动删除 MCP/skill"
else
  add_check "安全修复" "未执行" "report 模式只读，未修改任何文件"
fi

# ---------- 渲染 Markdown 报告 ----------
md_esc() { printf '%s' "$1" | sed 's/|/\\|/g'; }

render_report() {
  crit=$(count_sev critical)
  warn=$(count_sev warning)
  info=$(count_sev info)
  fixable=$(count_fixable)

  printf '# Claude Code 体检报告\n\n'
  printf '| 项目 | 值 |\n|---|---|\n'
  printf '| 生成时间 | `%s` |\n' "$NOW"
  printf '| 项目根 | `%s` |\n' "$PROJECT_ROOT"
  printf '| 模式 | `%s` |\n' "$MODE"
  printf '| 脚本版本 | `%s` |\n\n' "$SCRIPT_VERSION"

  printf '## 摘要\n\n'
  printf '| 指标 | 数量 |\n|---|---|\n'
  printf '| 严重（critical） | %s |\n' "$crit"
  printf '| 警告（warning） | %s |\n' "$warn"
  printf '| 提示（info） | %s |\n' "$info"
  printf '| 可自动修复 | %s |\n' "$fixable"
  printf '| 检查项 | %s |\n\n' "$(wc -l < "$CHECKS_TSV" | tr -d ' ')"

  printf '## 检查项\n\n'
  printf '| # | 检查 | 状态 | 说明 |\n|---|---|---|---|\n'
  awk -F'\t' '{printf "| %d | %s | %s | %s |\n", NR, $1, $2, $3}' "$CHECKS_TSV"

  printf '\n## 问题明细\n\n'
  if [ -s "$FINDINGS_TSV" ]; then
    awk -F'\t' '{
      printf "### %d. [%s] %s\n\n", NR, $1, $2
      printf "- 位置：`%s`\n", $3
      printf "- 证据：%s\n", $4
      printf "- 建议：%s\n", $5
      printf "- 可自动修复：%s\n\n", ($6=="yes" ? "是" : "否")
    }' "$FINDINGS_TSV"
  else
    printf '未发现问题。\n\n'
  fi

  printf '## 已执行的修复\n\n'
  if [ -s "$FIX_LOG_TSV" ]; then
    awk -F'\t' '{printf "- [%s] `%s` — %s\n", $1, $2, $3}' "$FIX_LOG_TSV"
    printf '\n'
    if [ -n "$BACKUP_DIR" ]; then
      printf '备份目录：`%s`（权限 700；备份文件 600）\n\n' "$BACKUP_DIR"
    fi
  else
    printf '无（未执行 --fix，或没有可自动修复项）。\n\n'
  fi

  printf '## 未自动处理（需人工）\n\n'
  printf -- '- MCP 重名/同类重复：只告警，不删除、不改写配置。\n'
  printf -- '- skill 重名/缺 frontmatter：只告警，不删除、不改写 SKILL.md。\n'
  printf -- '- 疑似密钥：只报文件与行号并脱敏，需人工轮换。\n'
  printf -- '- 文档引用路径缺失：只告警，需人工判断是删引用还是补文件。\n\n'

  printf '## 说明\n\n'
  printf -- '- 疑似密钥仅输出文件与行号，任何密钥值都不会写入本报告或终端。\n'
  printf -- '- `~/.aiglobal` 属于机器级依赖，缺失只作提示，不代表项目配置错误。\n'
}

render_report > "$REPORT_FILE"

# ---------- JSON 输出 ----------
emit_json() {
  if ! have python3; then
    log "提示：--json 需要 python3，当前环境不可用，已跳过 JSON 输出"
    return 1
  fi
  python3 - "$FINDINGS_TSV" "$CHECKS_TSV" "$FIX_LOG_TSV" "$MODE" "$PROJECT_ROOT" "$SCRIPT_VERSION" <<'PY'
import json, sys, datetime

def rows(path, n):
    out = []
    try:
        with open(path, encoding="utf-8") as fh:
            for line in fh:
                line = line.rstrip("\n")
                if not line:
                    continue
                parts = line.split("\t")
                parts += [""] * (n - len(parts))
                out.append(parts[:n])
    except FileNotFoundError:
        pass
    return out

fpath, cpath, xpath, mode, root, ver = sys.argv[1:7]
findings = [dict(zip(["severity", "code", "location", "evidence", "advice", "fixable"], r)) for r in rows(fpath, 6)]
checks = [dict(zip(["name", "status", "detail"], r)) for r in rows(cpath, 3)]
fixes = [dict(zip(["action", "target", "detail"], r)) for r in rows(xpath, 3)]
summary = {k: sum(1 for x in findings if x["severity"] == k) for k in ("critical", "warning", "info")}
summary["checks"] = len(checks)
summary["fixable"] = sum(1 for x in findings if x.get("fixable") == "yes")
print(json.dumps({
    "script": "claude-doctor",
    "version": ver,
    "generatedAt": datetime.datetime.now().astimezone().isoformat(),
    "mode": mode,
    "projectRoot": root,
    "summary": summary,
    "checks": checks,
    "findings": findings,
    "fixes": fixes,
}, ensure_ascii=False, indent=2))
PY
}

if [ "$OUTPUT_JSON" -eq 1 ]; then
  emit_json || true
else
  printf '报告已生成：%s\n' "$REPORT_FILE"
  printf '严重 %s / 警告 %s / 提示 %s / 可自动修复 %s\n' \
    "$(count_sev critical)" "$(count_sev warning)" "$(count_sev info)" "$(count_fixable)"
  if [ "$MODE" = "fix" ] && [ -s "$FIX_LOG_TSV" ]; then
    printf '备份目录：%s\n' "$BACKUP_DIR"
  fi
fi

exit 0
