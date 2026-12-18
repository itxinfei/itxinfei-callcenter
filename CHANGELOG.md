fc63e7d3|2026-12-12|fix(scripts): 测试脚本跟进新库名，修正 mysql 绝对路径与凭据缺省

1e34f946|2026-12-17|refactor(itxinfei-callcenter): System.out 与 printStackTrace 统一为 slf4j 日志
cd390773|2026-12-15|演示站补齐到 3 端并统一官网页脚，官网演示矩阵同步
adc81bf6|2026-12-15|docs: 补齐界面截图小节，README 自检达 100 分
446dfe49|2026-12-15|docs: 官网与演示链接统一为根路径写法
7d4c764e|2026-12-15|test(callcenter): 修复演示模式 e2e 登录验证码与权限桩口径
8d69629a|2026-12-15|style(callcenter): 登录页验证码区裸值改用设计 token
65eb59e3|2026-12-15|docs: 优化 README 提升自荐完善度
e2a3d7fc|2026-12-15|fix: tags 接口对未配置服务名返回明确 406 提示（D-T26-01）
cfd3e4c3|2026-12-15|fix: 请求类异常统一映射参数错误码并收口未知路径 404
7648e9f3|2026-12-15|fix: 系统异常统一文案与 traceId、修正 deepseek 网关地址
a39aa6c4|2026-12-15|fix: 参数错误码统一映射与 RequestSingleBody 缺省值回落
cb76418e|2026-12-15|feat: 补 whisper ASR 识别上限与电信会话空闲超时
8b8be708|2026-12-14|feat: 登录失败计数与图形验证码防刷（SEC-09）
a6790a63|2026-12-14|fix: 修复转写补偿 @Async 自调用失效致外呼调度停摆
399e03c8|2026-12-14|fix: 修复外呼 Originate ActionID 解析段数写死导致话单永卡拨打中
a188fabd|2026-12-14|fix: 监控挂断不存在通道改为返回 data=false
1215708c|2026-12-14|fix: IVR 流程保存增加环路检测（D-T14-01），同步修正 CDR 导出超限文案断言
d5467c63|2026-12-14|fix: 修复导出接口两处既有缺陷（commons-io 降版 + fat jar nested 路径解析）
3498f763|2026-12-14|docs(readme): 移除失效的 openCallHub 旧 Gitee 链接
e92b8421|2026-12-14|chore: 关闭 @Function 按钮级强校验默认开启，补充 dianxin region 配置
9252a0ac|2026-12-14|fix: 电信签名 region 可配置，去掉硬编码 NM
1623c2c9|2026-12-14|fix: 导出接口统一行数上限并防 CSV 公式注入
28b88260|2026-12-14|fix: 文件下载 Content-Length 少算 1 字节并抽公共下载重载
9373a91d|2026-12-14|chore: 同步 admin-web 规则章节，soak 采集器 boot 端口参数化为 9010
c6fd8e0c|2026-12-13|fix(docs): robots.txt 解除 gitignore 忽略并入库，修正旧代号图片放行规则
a2591cbd|2026-12-13|fix: 集中修复质检复核、IVR挂断、报表口径与租户后台缺陷
900b920c|2026-12-13|fix: 通知已读接口改路径变量绑定并校验弹屏坐席归属
80ec925b|2026-12-13|chore(docs): 删除 docs 残留旧代号图片资源
bffc2108|2026-12-13|fix(tts): 批量预生成显式写租户、自动名带序号（D-T5-01/D-T5-02）
cd772e7f|2026-12-13|fix: 补齐 aster 的 Nacos 配置名，收窄租户管理端点放行范围
a9bc8775|2026-12-13|chore(web): 联系邮箱统一 itxinfei@gmail.com；重建官网产物（OG/域名修正）
5fe03545|2026-12-13|chore: 演示模拟数据与配置统一 ITXINFEI 新名（XFHJ 残留收尾）
cdeb6de3|2026-12-13|fix: 端口口径回退到 9010/4573/18091，覆盖 8099 平移提交
5958d790|2026-12-13|docs(readme): A档品牌统一+smartaster命名中性化为callcenter_agent（README/swagger分组键/中间件文档/init脚本）
6edce996|2026-12-13|fix: 工单/客户/TTS 操作人改由登录态解析，去掉可伪造的 operator 入参
c02fbb3d|2026-12-13|fix(call-control): 盲转后新桥不回写状态，转接腿纳入挂断回收
3a6236fa|2026-12-13|chore: 端口口径统一为 HTTP 8099 / AGI 4574 / 媒体流 18092
9b823170|2026-12-13|fix(call-control): 监听腿 ChanSpy 通道随通话终态回收，避免源腿销毁后残留
c892e395|2026-12-13|fix: 统一 README/环境检查/前端代理的端口为 9010
32b16617|2026-12-13|ci(pages): 修正 Cloudflare Pages 项目名为实际项目名
e8921c8c|2026-12-13|test: 监听 listen/whisper/barge 三模式与 ChanSpy 选项校验并入 verify-monitor-sim，移除重复脚本
5da8851a|2026-12-13|test: spy-monitor-e2e 支持 listen/whisper/barge 三模式并校验 ChanSpy 选项