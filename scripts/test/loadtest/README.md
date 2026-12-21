# 呼叫中心模拟与压测工具包（itxinfei-callcenter）

这套脚本解决三个问题：**没有真话机怎么注册分机**、**没有真中继怎么造外线呼叫**、**几百路并发怎么压**。

当前部署位置：`192.168.20.88:/home/itxinfei/loadtest`（脚本本体同步在仓库 `scripts/test/loadtest/`，改完 scp 上去即可）。

## 工具分工

| 工具 | 版本 | 干什么 |
|---|---|---|
| sipsak | 0.9.8.1 | 单条 REGISTER/OPTIONS 探测，批量造"在线用户" |
| sipp | 3.7.3（源码编译） | 并发呼叫压测，几百路上千路都靠它 |
| sngrep | 1.8.0 | 终端里看 SIP 信令流水，排呼叫问题首选 |
| tcpdump | 4.99.4 | 抓 RTP/网络包，看丢包和抖动 |
| baresip | 1.0.0 | 命令行软电话，模拟一台真实话机长期在线 |
| media_stub.py | — | 假 AudioSocket 服务，不启动 Java 也能验证媒体通路 |

## 常用流程

### 1. 造分机号池

```bash
bash seed_endpoints.sh 200 9000 lt123456      # 造 200 个：9000-9199，密码 lt123456
bash seed_endpoints.sh 200 9000 lt123456 --clean   # 清理掉（按 tenantid=loadtest）
```

写的是 `ps_endpoints` / `ps_auths` / `ps_aors` 三张表，`business_type` 必须是 `attend`（枚举只有 `attend`、`line`），`tenantid` 用 `loadtest` 便于清理。

### 2. 批量注册，造在线用户

```bash
bash register_load.sh 9000 200 lt123456 192.168.20.88 3600
```

实测 200 个分机串行注册耗时 13 秒，全部成功。注册有效期给 3600 秒，够压测期间不掉线。

> sipsak 注册完进程就退出，Asterisk 里留下的是死 Contact。所以它只能证明"在线数"和压 REGISTER 处理能力，**不能用来接听电话**。

### 3. 单路呼叫验证

```bash
bash add_test_exten.sh     # 给 from-internal 加 4000 号：Answer + Echo（容器重启失效，要重跑）
bash test_call5.sh         # 单路打 4000，看 sipp 统计 + CDR
```

### 4. 并发压测

```bash
bash uac_load2.sh 192.168.20.88 4000 200 200 100
#                  目标host     被叫 总数 并发 起始速率cps
```

200 路并发实测：5 秒跑完，`core show channels count` 看到 199 通道同时在线，成功 200 / 失败 0。

### 5. 阶梯压测

```bash
bash ladder_test.sh 4000 "200 300 500 800"
```

瞬时发起（`-r` 等于档位数），每通保持 10 秒，压测期间每 0.4 秒采样一次通道数与 CPU 取峰值，结果写 `/tmp/ladder_result.csv`。实测 800 路 798 成功 / 2 失败（瞬时 UDP 丢包），Asterisk 只吃约 3 核。

## 两个必须知道的参数坑

1. **sipp 3.7 的并发参数是 `-l`，不是 `-c`**。写 `-c` 会直接报 `Invalid argument: '-c'` 然后退出。
2. **呼叫带 digest 认证**：`-au 9000 -ap lt123456`，并且场景 XML 里重发 INVITE 要带 `[authentication]` 关键字，否则 Asterisk 连回两次 401。

## 已知坑

- 官方 apt 源里没有 sipp，`apt-get install sipp` 必然失败；只能源码编译，见 `install_sipp.sh`。codeload 下载的 tarball 里 `include/version.h` 是带 `#error` 的 stub，必须覆写成正常版本号，否则编译到一半报错。
- Asterisk 写进 MySQL 的 `cdr.calldate` 是 **UTC**，本地是 +08，直接按 `now()` 过滤会少 8 小时数据。
- `4000` 回声号是运行时 `dialplan add` 加进去的，Asterisk 容器一重启就没了。

## 下一步（还没做）

- 用 `asterisk.realtime.mock=true` 跑 50/100/200 路智能体通话，测每路虚拟线程、堆占用与写入丢弃率
- 加 18091 防火墙规则后去掉启动参数里的 8091 覆盖
- 补 DashScope 实时适配器或配 vLLM 地址，替换 mock 做业务联调
- 真实 RTP 双向压测（当前 SIPp 只协商 SDP，不发包，CPU 数字偏乐观）
- 外呼任务压测（建 `ivr_out_task` 让调度器真发）

## 智能体直连测试号（已做成）

```bash
# 不需要 IVR 流程，直接给通道变量即可
docker exec asterisk asterisk -rx "dialplan remove extension 8888@inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension 8888,1,Set(AGENT_ID=123132) into inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension 8888,2,AGI(agi://192.168.20.1/call.agi?type=1) into inbound-dialer"
docker exec asterisk asterisk -rx "dialplan add extension 8888,3,Hangup() into inbound-dialer"
```

剧本见 `set8888.sh`。判定逻辑在 `AgiSupportImpl.isAgent()`：端点 `setVar` 含 `AGENT_ID` 且 channel 无 routeId，或通道变量 `AGENT_ID` 非空。

## 智能体直连 8000（压测用，已写进文件）

运行时 `dialplan add` 加的规则会被 `dialplan reload` 覆盖，压测号必须写进容器卷里的 `/etc/asterisk/extensions.conf`，脚本 `fix_dialplan_8000.sh` 做了两件事：

```bash
# 1. 清掉未渲染的占位符：entrypoint 用 mountpoint 判断会误跳过，卷里一直留着 {{AGI_HOST}}
perl -pi -e 's/\{\{AGI_HOST\}\}/192.168.20.1/g' /etc/asterisk/extensions.conf
# 2. 在 [inbound-dialer] 后插入 8000 智能体直连
sed -i '/^\[inbound-dialer\]/a exten = 8000,1,Set(AGENT_ID=123132)\nsame = n,AGI(agi://192.168.20.1/call.agi?type=1)\nsame = n,Hangup()' /etc/asterisk/extensions.conf
docker exec asterisk asterisk -rx "dialplan reload"
```

**这个坑必须记住**：`{{AGI_HOST}}` 没渲染时，Asterisk 报 `Unable to locate host`，AGI 直接失败，通道被 `603 Decline` 释放，看起来像"并发到顶"，实则配置没生效。排查时先 `dialplan show inbound-dialer` 看地址是不是真实 IP。

## 压测结果速记（mock 替身，16 vCPU 单机）

| 并发 | 速率 | 结果 |
| --- | --- | --- |
| 100 | 100cps 瞬时 | 26 路 AudioSocket 建连超时（5 秒窗口抢 autoservice） |
| 100 | 25cps | 0 失败；线程峰值 917、堆 826MB |
| 200 | 25cps | 首轮全 `603 Decline`，根因是 `{{AGI_HOST}}` 未渲染，非并发问题 |
| 200 | 20cps | **200/200 全绿，0 建连失败**；线程 1051、堆 853MB |
| 300 | 15cps | 255/300；8 路 autoservice 失败 + 37 路 BYE 时序，拐点确认 |

结论：SIP 层不是瓶颈，AudioSocket 建连速率才是，200 路是单机安全线。完整数据见 `docs/54-L6并发压测基线与88故障记录-2026-12-05.md`。

压测脚本用 `ai_load2.ps1`（等 SIPp 自然结束、按本轮时间戳切日志，统计不带旧会话）。
