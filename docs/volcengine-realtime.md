# 火山引擎豆包实时语音接入（Seeduplex 全双工）

面向「心飞呼叫」后台运维：这篇只讲怎么把火山豆包接进来、每个配置项填什么、现在能跑到哪一步、哪里还不能保证。

## 一、当前状态

| 项 | 状态 |
| --- | --- |
| 协议适配器代码 | 已完成（`VolcRealtimeAdapter` + `VolcRealtimeSession`） |
| 协议报文自检 | 已通过（`VolcRealtimeProtocolTest`，3 项断言：session.create 结构、工具摊平、8k→16k 升采样） |
| 后台模型记录 | 已建：`豆包实时语音`（provider=volcengine，protocol=volc-realtime，model=1.2.6.1） |
| 后台音色记录 | 已建示例：`豆包女声示例`（音色ID `zh_female_vv_jupiter_bigtts`） |
| 真机联调 | **未做**，等 API Key |

没有 Key 时不要判断"功能坏了"：建连会直接抛出「火山实时语音缺少 X-Api-Key，请在后台模型配置里填写 API Key」。

## 二、后台配置（全程不改代码）

1. **拿 Key**：火山引擎控制台 → API Key 管理，取新版控制台的 API Key（单个字符串，走 `X-Api-Key` 头）。
2. **填模型**：IVR 编排 → 模型配置 → 编辑「豆包实时语音」。
   - 厂商：火山引擎
   - 接入协议：火山豆包实时语音
   - 模型标识：`1.2.6.1`（协议固定值，填错会自动回落到该值）
   - 模型地址：`wss://openspeech.bytedance.com/api/v3/duplex/realtime/dialogue`
   - 模型 Key：粘贴 API Key，保存后列表只显示脱敏结果
3. **配音色**：模型配置 → 音色页签 → 新建音色。
   - 所属模型：豆包实时语音
   - 创建类型：控制台预置音色选「模型内置」；`ICL_uranus_..._tob_v3` 这类音色设计产物选「音色设计」；自己复刻的 `S_xxx` 选「音色克隆」
   - 音色ID：从火山控制台的「音色库 / S2S-全双工音色列表」复制，**这一列才是真正传给模型的值**
   - 音色文件：选填（火山只认音色ID，可以不填；填了用于试听与克隆留档）
4. **绑智能体**：智能体管理 → 编辑 → 模型选「豆包实时语音」，音色选上一步新建的那条。
5. **拨测**：MicroSIP 用分机 2002 拨 8888，看后台日志里的 `[Volc-Realtime]` 行。

## 三、模型特异参数（智能体 modelParams）

| 键 | 含义 | 取值 |
| --- | --- | --- |
| `volcVoice` | 覆盖音色，优先级高于智能体上选的音色 | 火山音色ID |
| `speed` | 语速 | -50 ~ 100，默认 0 |
| `loudness` | 音量 | -50 ~ 100，默认 0 |
| `maxCallSeconds` | 单通电话时长上限（秒），到点礼貌挂机 | 默认 **300**，`0` 表示不限 |
| `maxDailySeconds` | 单日累计时长上限（秒，按智能体 + 自然日统计） | 默认 **1800**，`0` 表示不限 |
| `quotaHangupText` | 额度到点时播的结束语 | 默认"本次通话时长已达上限，我们先聊到这里，再见。" |

音色兜底规则：智能体上的 `voice` 若是百炼音色（`Cherry`、`longanqian` 这类），代码判断不是火山格式后会自动回落默认音色 `zh_female_vv_jupiter_bigtts`，并在日志里告警。所以换厂商后**必须**重新选音色，否则听到的是默认音色。

可识别的火山音色形态：`zh_female_xxx_bigtts`、`en_male_xxx_bigtts`（预置）、`xxx_streaming` / `BV700_streaming`（流式）、`ICL_uranus_..._tob_v3`（音色设计 / 复刻 2.0）。早期版本只认前两类，ICL 音色会被误判成百炼音色回落到默认 —— 已修复，`looksLikeVolcVoice` 现在包含 `icl_` 前缀与 `_tob_v` 后缀。

## 四、已知限制（如实说明）

- **没有"指令驱动生成"**：火山全双工只有「文本直接合成」和「音频驱动生成」，项目里的 `speakInstruction`（用指令让模型自己组织一段话）退化为原文朗读。静默引导这类调用要传能直接念出来的文案。
- **关麦要发 mute 事件**：协议要求停止送音频时主动发 `input_audio_mute.commit`，否则服务端等不到音频会超时、模型无响应。当前链路只要 Asterisk 持续送帧就没问题；如果上游真的断流（长时间 hold），这一段还没做。
- **上行分片长度**：协议建议 20ms / 640 字节一包。当前是每帧电话音频（8k、20ms、320 字节）升采样后整包发，约 40ms 一包，属于"建议值附近"，需真机确认服务端是否接受。
- **输出 24kHz**：与百炼 Omni 一致，落回电话 8k 由上层会话重采样，不需要在适配器里做。
- **限流**：官方给的是 QPM 60、TPM 10 万，高并发外呼要按这个算并发上限。
- **函数调用**：下行事件 `response.function_call_arguments.done` 的 `call_id/name/arguments` 在 `items[0]` 里，代码已兼容顶层与 items 两种形态；真机要确认字段名没有额外差异。

## 五、额度硬止损（免费额度不会被聊穿）

火山侧没有"总额度封顶"开关：100 万 token 免费额度用完会自动转后付费，账号余额 ¥0 也不拦。所以闸门放在代码里，上限在**模型配置页**填，改完保存即生效：

| 闸门 | 行为 | 落点 |
| --- | --- | --- |
| 单通时长上限（默认 300s） | 到点投递"顺延型"挂机：模型把结束语念完再挂，用户不会听到半句被掐断 | `RealtimeCallSession#checkCallBudget` |
| 单日累计上限（默认 1800s） | 新来电直接拒接（`support.hangup()`），**不建立模型连接，零计费** | `ProcessServiceImpl#realtime` |
| 80% 预警 | 日志打 `[Quota] 今日额度已用 xxx s / xxx s` | `RealtimeQuotaManager#isExhausted` |

**上限在哪配**（三级优先级，前一级为空才往下一级回落）：

1. 模型配置页「单通时长上限（秒）」「单日额度上限（秒）」两个数字框 —— 日常就用这里；
2. 智能体 `modelParams` 的 `maxCallSeconds` / `maxDailySeconds`；
3. 代码默认 300 / 1800。

填 `0` 表示真正不限（自建/内网模型才这么用）；填了非法值回落默认，绝不会因为一个字符串把闸门变成永久放行。

**计数怎么存（重启也能对账）**：

- 通话过程中的判定只读内存，零延迟，不碰数据库；
- 每个智能体每天第一次判定时，从 `realtime_usage_daily` 拉一次当日基线，**重启后接着上一轮的累计算**，不会把当天已经烧掉的额度忘掉；
- 挂机上报后异步累加写库（单线程守护线程），写失败只打 WARN，内存计数照旧生效，只影响跨重启对账；
- 对账 SQL：`SELECT agent_id, usage_date, seconds, call_count, update_time FROM realtime_usage_daily ORDER BY usage_date DESC, agent_id;`
- 建表脚本：`docs/sql/2026-11-26-realtime-usage.sql`（唯一键 `agent_id + usage_date`，一天一行）。

成本粗估：日志里的 `estimateTokens()` 按 25 token/秒估算，只适合看量级，不要拿去对账 —— 真实 token 以火山控制台账单为准。

## 六、联调清单（拿到 Key 后按顺序做）

1. 后台填 Key → 保存 → 刷新列表确认厂商/协议/地址三列正确。
2. 智能体绑定模型 + 选火山音色。
3. 拨 8888，检查日志顺序：`已连接 ... model=1.2.6.1` → `会话已建立 sessionId=...` → 开场白 `已推送文本合成` → 用户说完 `用户说: ...` → `模型说: ...`。
4. 听三件事：开场白是否念出、说完一句是否被识别、模型回复是否连续不打断。
5. 出错时看日志关键字：`握手失败（HTTP 401）` = Key 错/无权限；`服务端错误` 行会带原始 error 事件。

## 七、想自己再验一遍协议报文

```powershell
cd D:\MyCode\xfhj
& 'D:\devops\apache-maven-3.9.16\bin\mvn.cmd' -B -pl xfhj-aster -am test `
  '-Dtest=VolcRealtimeProtocolTest' '-Dsurefire.failIfNoSpecifiedTests=false'
```

测试断言的是真实取值：输入必须是 16k `pcm`、输出必须是 24k `pcm_s16le`、模型必须 `1.2.6.1`、工具必须摊平成 `{type,name,description,parameters}`、升采样必须是**小端** int16 且样本数翻倍。
