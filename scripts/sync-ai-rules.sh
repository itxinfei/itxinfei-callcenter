#!/usr/bin/env bash
# 从 canonical 规范生成各 AI 工具的薄适配文件。
# 源：docs/约束/05-全局AI开发规范.md 的 <!-- ADAPTER:START --> 区块（唯一真源）
# 用法：
#   bash scripts/sync-ai-rules.sh            # 生成/更新
#   bash scripts/sync-ai-rules.sh --check    # 只比对不写盘（0=一致 1=漂移 2=源缺失）
#   bash scripts/sync-ai-rules.sh --list     # 列出目标与状态
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC="$ROOT/docs/约束/05-全局AI开发规范.md"
MATRIX="docs/约束/06-AI工具适配矩阵.md"
MODE="${1:-write}"

if [[ ! -f "$SRC" ]]; then
  echo "ERROR: canonical 规范不存在: docs/约束/05-全局AI开发规范.md" >&2
  exit 2
fi

# 抽取摘要块
BLOCK="$(awk '/<!-- ADAPTER:START -->/{f=1;next} /<!-- ADAPTER:END -->/{f=0} f' "$SRC")"
if [[ -z "${BLOCK//[[:space:]]/}" ]]; then
  echo "ERROR: 未找到 ADAPTER 区块（<!-- ADAPTER:START --> ... <!-- ADAPTER:END -->）" >&2
  exit 2
fi

RULE_COUNT="$(printf '%s\n' "$BLOCK" | grep -cE '^- \[(MUST|MUST-NOT|ASK)\]' || true)"
if [[ "$RULE_COUNT" -lt 15 || "$RULE_COUNT" -gt 20 ]]; then
  echo "WARN: 摘要条数为 $RULE_COUNT，应保持 15~20 条（薄壳原则）" >&2
fi

# 目标清单（新增工具时同时更新 06 矩阵与本数组）
TARGETS=(
  "AGENTS.md"
  "CLAUDE.md"
  ".cursor/rules/00-global.mdc"
  ".github/copilot-instructions.md"
  ".windsurfrules"
  ".clinerules"
  ".trae/rules/project_rules.md"
)

emit() {
  local target="$1"
  case "$target" in
    ".cursor/rules/00-global.mdc")
      cat <<'EOF'
---
description: 全局 AI 开发规范（薄壳，权威源见 docs/约束/05）
globs:
alwaysApply: true
---
<!-- 本文件由 scripts/sync-ai-rules.sh 生成，请勿手改 -->

EOF
      ;;
    *)
      cat <<'EOF'
<!-- 本文件由 scripts/sync-ai-rules.sh 生成，请勿手改 -->
EOF
      ;;
  esac

  cat <<'EOF'

# 全局 AI 开发规范（薄壳）

> 权威源（必读，本文只是指针 + 摘要）：
> - `docs/约束/05-全局AI开发规范.md` —— 跨项目 canonical 规范（G-01 ~ G-56）
> - `docs/约束/00-AI开发约束.md` —— 本项目硬约束（96 条，最严）
> - `docs/约束/04-文档口径基线.md` —— 数字与端口唯一真源
> - `docs/需求/00-需求索引.md` —— 需求编号 / 状态 / TBD
>
> 冲突时优先级：`00` 项目约束 > `05` 全局规范 > 本文件 > 个人习惯。
> 本文件仅列最关键 20 条；完整规则与证据见上述文件，**不要在此扩写**。

## 关键约束（自动生成）

EOF
  printf '%s\n' "$BLOCK"
  cat <<'EOF'

## 生成与校验

```bash
bash scripts/sync-ai-rules.sh          # 重新生成
bash scripts/sync-ai-rules.sh --check  # 校验是否漂移（CI 可接）
```

- 本文件与 `05` §13 不一致 → 重跑脚本，不要手改。
- 需要新增规则 → 改 `05`，再重跑脚本。
EOF
}

list_targets() {
  local t
  for t in "${TARGETS[@]}"; do
    if [[ -f "$ROOT/$t" ]]; then
      printf '%-42s %s\n' "$t" "已生成"
    else
      printf '%-42s %s\n' "$t" "缺失"
    fi
  done
}

case "$MODE" in
  --list)
    echo "canonical: $MATRIX"
    echo "摘要条数: $RULE_COUNT"
    list_targets
    exit 0
    ;;
  --check)
    drift=0
    if [[ "$RULE_COUNT" -lt 15 || "$RULE_COUNT" -gt 20 ]]; then
      echo "DRIFT: 摘要条数 $RULE_COUNT 超出 15~20" >&2
      drift=1
    fi
    for t in "${TARGETS[@]}"; do
      tmp="$(mktemp)"
      emit "$t" >"$tmp"
      if [[ ! -f "$ROOT/$t" ]]; then
        echo "DRIFT: 缺失 $t" >&2
        drift=1
      elif ! diff -q "$tmp" "$ROOT/$t" >/dev/null 2>&1; then
        echo "DRIFT: 内容不一致 $t" >&2
        drift=1
      fi
      rm -f "$tmp"
    done
    if [[ "$drift" -eq 0 ]]; then
      echo "OK: ${#TARGETS[@]} 个适配文件与 canonical 一致（摘要 $RULE_COUNT 条）"
      exit 0
    fi
    exit 1
    ;;
  write|--write)
    for t in "${TARGETS[@]}"; do
      mkdir -p "$(dirname "$ROOT/$t")"
      emit "$t" >"$ROOT/$t"
      printf '生成 %-42s\n' "$t"
    done
    echo "完成：${#TARGETS[@]} 个文件，摘要 $RULE_COUNT 条"
    ;;
  *)
    echo "用法: bash scripts/sync-ai-rules.sh [--check|--list|--write]" >&2
    exit 64
    ;;
esac
