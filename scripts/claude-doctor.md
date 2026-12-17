# claude-doctor.sh · 使用说明

本地 Claude Code / AI 工具链体检脚本。用于在**你自己的机器**上盘点 `~/.claude*`、`~/.aiglobal` 与项目级规则/MCP/skill 配置，默认只读，`--fix` 只做安全修复。

- 脚本：`scripts/claude-doctor.sh`
- 兼容：macOS 自带 bash 3.2、常见 Linux bash
- 依赖：coreutils + grep/sed/awk；JSON 解析优先 `jq`，无则用 `python3`（`--json` 需要 `python3`）

## 1. 快速开始

```bash
# 只体检（默认），在当前目录生成 claude-doctor-report.md
bash scripts/claude-doctor.sh

# 安全修复（先备份），修复后同样出报告
bash scripts/claude-doctor.sh --fix

# 机器可读结果（stdout 输出 JSON，报告文件仍生成）
bash scripts/claude-doctor.sh --json

# 指定报告路径 / 项目根
bash scripts/claude-doctor.sh --report /tmp/doctor.md --project /path/to/repo
```

## 2. 检查范围

### 2.1 目标路径（15 项）

| 作用域 | 路径 |
|---|---|
| 全局 | `~/.claude.json`、`~/.claude/settings.json`、`~/.claude/skills`、`~/.claude/plugins` |
| 项目 | `.mcp.json`、`.claude/`、`CLAUDE.md`、`AGENTS.md` |
| 其他工具 | `.cursor/rules`、`.github/copilot-instructions.md`、`.trae/rules`、`.windsurfrules`、`.clinerules` |
| 机器级规则 | `~/.aiglobal/.rulesync/rules/CLAUDE.md`、`~/.aiglobal/ui-kit/` |

> `~/.aiglobal` 属机器级依赖，缺失只作提示，不代表项目配置错误。

### 2.2 检测规则

| 规则 | 说明 |
|---|---|
| JSON 合法性 | `~/.claude.json`、`~/.claude/settings.json`、`.mcp.json`、`.claude/settings*.json` |
| MCP 重名 | 全局 `~/.claude.json` 与项目 `.mcp.json` 同名 server |
| 同类多个 MCP | 按名称/命令归类 browser、github、db，超过 1 个即告警 |
| skill | 全局/项目 skill 重名；`SKILL.md` 缺 `---` frontmatter 或缺 `name`/`description` |
| 文档引用 | `CLAUDE.md`/`AGENTS.md` 反引号内的路径是否存在 |
| 疑似密钥 | `sk-`、`ghp_`、`AKIA`、`Bearer`：**只报文件与行号**，不输出内容 |
| .gitignore | 是否忽略 `.cursor/`、`.trae/`、`docs/`；`docs/**/*.md` 是否有例外 |

引用路径校验的启发式边界：
- 只校验含 `/` 的路径，以及根级 `DESIGN.md`/`AGENTS.md`/`CLAUDE.md`/`README*.md`；
- 裸文件名（如 `main.less`）跳过，避免误报；
- `~/...` 机器级路径跳过（另行按存在性提示）；
- 含 `*` `{}` `()` `$` `<>` 的模板/通配符跳过。

## 3. `--fix` 只做三件事

1. **备份**：修改任何文件前先复制到 `~/.claude-doctor-backup/<timestamp>/`（目录 `700`、文件 `600`）。
2. **补 `CLAUDE.md` 指针**：项目存在 `AGENTS.md` 时，若 `CLAUDE.md` 缺失或未指向 `AGENTS.md`，创建/追加指针段。
3. **补 `.gitignore` 例外**：缺失时追加 `.cursor/`、`.trae/`；`docs/**/*.md` 被忽略且无例外时，追加 `!/docs/约束/*.md`。

**绝不自动删除或改写** MCP server、skill、plugin；相关内容只告警，交人工处理。

## 4. 安全与脱敏

- 疑似密钥只输出「文件 + 行号 + 类型」，任何密钥值不会进入报告、stdout 或 JSON。
- 报告与备份都只写本地；未联网、未上传。
- 建议在临时 HOME 下先干跑一次：

```bash
TMPHOME=$(mktemp -d)
HOME="$TMPHOME" bash scripts/claude-doctor.sh --report /tmp/doctor.md
```

## 5. 输出

报告 `claude-doctor-report.md` 结构：

1. 摘要（critical / warning / info / 可自动修复 / 检查项数）
2. 检查项表（存在/缺失/通过）
3. 问题明细（位置、证据、建议、可自动修复）
4. 已执行的修复（含备份路径）
5. 未自动处理（需人工）
6. 说明

`--json` 输出同源结构：`{ summary, checks, findings, fixes }`。

## 6. 退出码

| 码 | 含义 |
|---|---|
| 0 | 正常完成（无论是否发现问题） |
| 2 | 参数错误或项目根不存在 |
| 3 | 临时目录/备份目录创建失败 |

## 7. 已知限制

- MCP/skill 只做静态扫描，不验证 server 是否可启动、凭据是否有效。
- 引用路径校验是启发式，可能漏报或对特殊写法误报，以人工复核为准。
- 不扫描源码树正文（只扫配置与规则文件），避免误读业务数据与放大耗时。
- `--json` 依赖 `python3`；无 `python3` 时自动跳过并提示。
