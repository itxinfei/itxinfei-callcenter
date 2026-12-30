/**
 * 作者：心飞为你飞
 * 主页：https://gitee.com/itxinfei
 * 仓库：https://gitee.com/itxinfei/callcenter
 * 描述：演示站假数据层——按 URL 匹配返回本地数据，写接口真改 store 再 commit
 */

import { bootstrap, commit, getState, type DemoState } from './store'
import type {
  DemoAgentRow,
  DemoAppeal,
  DemoCustomer,
  DemoDnc,
  DemoInspect,
  DemoLineNumber,
  DemoLiveCall,
  DemoModel,
  DemoNotify,
  DemoOutboundPhone,
  DemoQualitySetting,
  DemoSkillRow,
  DemoTicket,
  DemoTicketLog,
  DemoVoice,
  DemoWebhook,
  DemoWebhookLog,
  DemoSummary,
  DemoSample,
  InspectDraft,
  SeedCdr,
  SeedOutbound,
  SeedSeat,
} from './types'

/** 坐席种子：姓名一律用「演示/体验」标记，数据语义真实（真省市、真业务叫法） */
const SEED_Seats: SeedSeat[] = [
    { id: '1001', seatNo: '8001', name: '王演示', extension: '8001', seatType: 1, status: 1, registered: true, enabled: true, queues: ['售前咨询组'], todayCalls: 18, todayAnswered: 16, todayTalkSeconds: 3720 },
    { id: '1002', seatNo: '8002', name: '李体验', extension: '8002', seatType: 1, status: 2, registered: true, enabled: true, queues: ['售后支持组'], todayCalls: 12, todayAnswered: 11, todayTalkSeconds: 2450 },
    { id: '1003', seatNo: '8003', name: '张接听', extension: '8003', seatType: 1, status: 3, registered: true, enabled: true, queues: ['售前咨询组'], todayCalls: 9, todayAnswered: 8, todayTalkSeconds: 1980 },
    { id: '1004', seatNo: '8004', name: '刘回访', extension: '8004', seatType: 2, status: 0, registered: false, enabled: true, queues: ['回访组'], todayCalls: 0, todayAnswered: 0, todayTalkSeconds: 0 },
    { id: '1005', seatNo: '8005', name: '陈值班', extension: '8005', seatType: 3, status: 4, registered: true, enabled: true, queues: ['夜间值班组'], todayCalls: 5, todayAnswered: 5, todayTalkSeconds: 920 },
  ]

const SEED_Cdr: SeedCdr[] = [
    { id: '90001', phone: '022-58561234', type: 1, extension: '8001', channelLine: '移动CMCC-Trunk-01', state: 10, hangupState: 1000, amdStatus: 'HUMAN', hangupUser: '客户', callTime: '2026-12-02 09:12:03', answerTime: '2026-12-02 09:12:18', hangupTime: '2026-12-02 09:18:40', talkSeconds: 382, isAi: false, hasTransfer: false, repeatCount: 0 },
    { id: '90002', phone: '138-0000-1234', type: 2, outType: 21, extension: '8002', channelLine: '联通CUCC-Trunk-02', state: 10, hangupState: 1002, hangupUser: '客户', callTime: '2026-12-02 09:20:11', answerTime: '', hangupTime: '2026-12-02 09:20:41', talkSeconds: 0, isAi: true, hasTransfer: false, repeatCount: 1 },
    { id: '90003', phone: '022-58567890', type: 1, extension: '', channelLine: '移动CMCC-Trunk-01', state: 10, hangupState: 1018, hangupUser: '', callTime: '2026-12-02 09:25:44', answerTime: '', hangupTime: '2026-12-02 09:26:03', talkSeconds: 0, isAi: true, hasTransfer: false, repeatCount: 0 },
    { id: '90004', phone: '139-1111-2222', type: 1, extension: '8003', channelLine: '电信CTCC-Trunk-03', state: 10, hangupState: 1000, amdStatus: 'HUMAN', hangupUser: '客户', callTime: '2026-12-02 09:31:20', answerTime: '2026-12-02 09:31:35', hangupTime: '2026-12-02 09:34:02', talkSeconds: 147, isAi: false, hasTransfer: true, targetQueue: '售后支持组', repeatCount: 0 },
    { id: '90005', phone: '186-3333-4444', type: 3, extension: '8005', channelLine: '内线-WebRTC', state: 10, hangupState: 1000, hangupUser: '坐席', callTime: '2026-12-02 09:40:00', answerTime: '2026-12-02 09:40:05', hangupTime: '2026-12-02 09:41:12', talkSeconds: 67, isAi: false, hasTransfer: false, repeatCount: 0 },
    { id: '90006', phone: '022-58565566', type: 1, extension: '8001', channelLine: '移动CMCC-Trunk-01', state: 10, hangupState: 1003, amdStatus: 'MACHINE', hangupUser: '客户', callTime: '2026-12-02 09:45:31', answerTime: '2026-12-02 09:45:48', hangupTime: '2026-12-02 09:52:14', talkSeconds: 446, isAi: false, hasTransfer: false, repeatCount: 0 },
    { id: '90007', phone: '137-5555-6666', type: 2, outType: 22, extension: '8004', channelLine: '联通CUCC-Trunk-02', state: 10, hangupState: 1021, hangupUser: '客户', callTime: '2026-12-02 09:50:02', answerTime: '', hangupTime: '2026-12-02 09:50:15', talkSeconds: 0, isAi: false, hasTransfer: false, repeatCount: 0 },
    { id: '90008', phone: '159-7777-8888', type: 1, extension: '', channelLine: '移动CMCC-Trunk-01', state: 10, hangupState: 1003, amdStatus: 'FAX', hangupUser: '客户', callTime: '2026-12-02 10:05:12', answerTime: '2026-12-02 10:05:20', hangupTime: '2026-12-02 10:11:37', talkSeconds: 375, isAi: true, hasTransfer: false, repeatCount: 0 },
    { id: '90009', phone: '136-9999-0000', type: 1, extension: '', channelLine: '电信CTCC-Trunk-03', state: 10, hangupState: 1000, amdStatus: 'HUMAN', hangupUser: '客户', callTime: '2026-12-02 14:22:40', answerTime: '2026-12-02 14:22:49', hangupTime: '2026-12-02 14:27:15', talkSeconds: 275, isAi: true, hasTransfer: false, repeatCount: 0 },
  ]

const SEED_Outbound: SeedOutbound[] = [
    { id: '7001', name: '会员回访-十二月批次', status: 1, totalCallNum: 320, waitCallNum: 118, playedCallNum: 196, playingCallNum: 6, createTime: '2026-12-01 18:00:00' },
    { id: '7002', name: '续费提醒-双周批次', status: 0, totalCallNum: 150, waitCallNum: 150, playedCallNum: 0, playingCallNum: 0, createTime: '2026-12-01 16:30:00' },
        { id: '7003', name: '满意度调研-Q4批次', status: 2, totalCallNum: 88, waitCallNum: 0, playedCallNum: 88, playingCallNum: 0, createTime: '2026-11-28 10:00:00' },
  ]

/* ---------- 线路供应商 / 大模型 / 智能体技能：演示站补齐 ----------
   这三个域原先无 mock 实现，页面在演示环境呈空态甚至半崩（line-provider 缺 catalog/status
   曾导致渲染报错）。以下按各自接口契约补种子。自 v2 起所有演示域统一进 store，
   写操作改 state 后调 commitNow() 落盘，刷新不再复位。 */

/* ----- 线路供应商 ----- */

const LINE_PROVIDERS = [
  {
    code: 'cmcc',
    name: '中国移动（演示）',
    description: '移动固话接入：开通/回收、号码预留与释放、话单汇总',
    testMode: true,
    implemented: true,
    capabilities: { provision: true, deprovision: true, test: true, listNumbers: true, reserveNumber: true, releaseNumber: true, usage: true }
  },
  {
    code: 'cucc',
    name: '中国联通（演示）',
    description: '联通固话接入，能力与移动一致',
    testMode: true,
    implemented: true,
    capabilities: { provision: true, deprovision: true, test: true, listNumbers: true, reserveNumber: true, releaseNumber: true, usage: true }
  },
  {
    code: 'ctcc',
    name: '中国电信（预留）',
    description: '尚未装配适配器，仅占位展示，开通/测试按钮不可用',
    testMode: false,
    implemented: false,
    capabilities: {}
  }
]

const SEED_LineNumbers: DemoLineNumber[] = [
  { provider: 'cmcc', number: '022-58560001', providerRef: 'CMCC-REF-0001', status: 'assigned', numberType: '固话', region: '天津', monthlyFeeFen: 2600 },
  { provider: 'cmcc', number: '022-58560002', providerRef: 'CMCC-REF-0002', status: 'reserved', numberType: '固话', region: '天津', monthlyFeeFen: 2600 },
  { provider: 'cucc', number: '022-58560003', providerRef: 'CUCC-REF-0003', status: 'assigned', numberType: '固话', region: '天津', monthlyFeeFen: 2400 },
  { provider: 'cucc', number: '022-58560004', providerRef: 'CUCC-REF-0004', status: 'released', numberType: '固话', region: '天津', monthlyFeeFen: 2400 },
  { provider: 'ctcc', number: '022-58560005', providerRef: 'CTCC-REF-0005', status: 'assigned', numberType: '固话', region: '天津', monthlyFeeFen: 2200 },
  { provider: 'cmcc', number: '022-58560006', providerRef: 'CMCC-REF-0006', status: 'reserved', numberType: '固话', region: '天津', monthlyFeeFen: 2600 }
]

/* ----- 大模型与音色 ----- */

const SEED_Models: DemoModel[] = [
  {
    id: 'mm1',
    name: '通义千问 Qwen3.8-Flash（演示）',
    provider: 'dashscope',
    protocol: 'openai-realtime',
    type: 4,
    model: 'qwen3.8-flash-realtime',
    url: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    maxCallSeconds: 600,
    maxDailySeconds: 3600,
    promptPricePer1k: 0.3,
    completionPricePer1k: 0.6,
    createTime: '2026-11-20 10:12:00'
  },
  {
    id: 'mm2',
    name: 'DeepSeek-V3（演示）',
    provider: 'deepseek',
    protocol: 'openai-chat',
    type: 4,
    model: 'deepseek-flash',
    url: 'https://api.deepseek.com',
    maxCallSeconds: 900,
    maxDailySeconds: 1800,
    promptPricePer1k: 0.5,
    completionPricePer1k: 1.2,
    createTime: '2026-11-22 16:40:00'
  },
  {
    id: 'mm3',
    name: 'Kimi-K3.1-Pro（演示）',
    provider: 'moonshot',
    protocol: 'openai-realtime',
    type: 4,
    model: 'kimi-k3.1-pro',
    url: 'https://api.moonshot.cn/v1',
    maxCallSeconds: 600,
    maxDailySeconds: 7200,
    promptPricePer1k: 0.8,
    completionPricePer1k: 2.4,
    createTime: '2026-11-25 09:05:00'
  }
]


const SEED_Voices: DemoVoice[] = [
  { id: 'vv1', name: '云溪（女声）', description: '中文女声，适合客服开场与答疑', modelId: 'mm1', voiceFile: '/demo/voice/yunxi.mp3', voiceId: 'qwen-voice-yunxi', createType: 0, createTime: '2026-11-21 11:00:00' },
  { id: 'vv2', name: '云霆（男声）', description: '中文男声，语速偏慢，适合通知类播报', modelId: 'mm1', voiceFile: '/demo/voice/yunting.mp3', voiceId: 'qwen-voice-yunting', createType: 0, createTime: '2026-11-21 11:20:00' },
  { id: 'vv3', name: '克隆示例-店长声线', description: '音色克隆样例，演示上传与绑定流程', modelId: 'mm3', voiceFile: '/demo/voice/clone-demo.mp3', voiceId: 'kimi-voice-clone-demo', createType: 1, createTime: '2026-11-26 15:30:00' }
]

/** 新增行 id 生成：毫秒时间戳后四位，避免与种子冲突 */
function nextId(prefix: string): string {
  return `${prefix}${String(Date.now()).slice(-4)}`
}

/* ----- 智能体与智能体技能 ----- */

const DEMO_AGENTS: DemoAgentRow[] = [
  {
    id: 'ag1',
    name: '会员服务智能体（演示）',
    provider: 'dashscope',
    description: '会员咨询、活动通知与满意度回访',
    model: 'qwen3.8-flash-realtime',
    voice: 'qwen-voice-yunxi',
    status: true,
    createTime: '2026-11-18 09:00:00',
    createUserName: 'admin'
  },
  {
    id: 'ag2',
    name: '售后支持智能体（演示）',
    provider: 'moonshot',
    description: '售后报修、退换货与投诉预处理',
    model: 'kimi-k3.1-pro',
    voice: 'qwen-voice-yunting',
    status: true,
    createTime: '2026-11-19 10:30:00',
    createUserName: 'admin'
  }
]


const SEED_Skills: DemoSkillRow[] = [
  {
    id: 'sk1',
    agentId: 'ag1',
    skillName: '退款关键词拦截',
    skillCode: 'KW-REFUND',
    description: '用户提到退款/退货时转人工售后组',
    skillType: 'INTERCEPTOR',
    hookPoint: 'interceptUserText',
    actionType: 'TRANSFER',
    orderNo: 1,
    enabled: true,
    createTime: '2026-11-21 14:00:00',
    conditionJson: { logic: 'OR', rules: [{ type: 'KEYWORD', keyword: ['退款', '退货', '退钱'], matchType: 1 }] },
    actionJson: { type: 'TRANSFER', transfer: { seatName: '售后支持组', ringTime: 15 } }
  },
  {
    id: 'sk2',
    agentId: 'ag1',
    skillName: '结束前满意度播报',
    skillCode: 'SAY-CSAT',
    description: '电话结束前播报满意度评价引导',
    skillType: 'FUNCTION',
    hookPoint: 'afterTurn',
    actionType: 'SAY',
    orderNo: 2,
    enabled: true,
    createTime: '2026-11-21 15:10:00',
    conditionJson: { logic: 'AND', rules: [] },
    actionJson: { type: 'SAY', say: { content: '感谢您的来电，请稍后为本次服务评价，再见。' } }
  },
  {
    id: 'sk3',
    agentId: 'ag2',
    skillName: '骚扰来电挂断',
    skillCode: 'HANGUP-SPAM',
    description: '命中黑名单关键词直接挂断',
    skillType: 'INTERCEPTOR',
    hookPoint: 'onSessionStart',
    actionType: 'HANGUP',
    orderNo: 1,
    enabled: false,
    createTime: '2026-11-22 09:40:00',
    conditionJson: { logic: 'OR', rules: [{ type: 'KEYWORD', keyword: ['推销', '贷款'], matchType: 0, regex: '(推销|贷款)' }] },
    actionJson: { type: 'HANGUP', hangup: { message: '抱歉，这里不需要。' } }
  },
  {
    id: 'sk4',
    agentId: 'ag2',
    skillName: '写入会员等级变量',
    skillCode: 'VAR-LEVEL',
    description: '回复前把客户等级写入会话变量供话术引用',
    skillType: 'FUNCTION',
    hookPoint: 'beforeTurn',
    actionType: 'VARIABLE',
    orderNo: 2,
    enabled: true,
    createTime: '2026-11-23 10:00:00',
    conditionJson: { logic: 'AND', rules: [] },
    actionJson: { type: 'VARIABLE', variable: { variables: [{ name: 'memberLevel', value: 'gold' }] } }
  }
]

const S = () => getState()

/* ---------- 在途通话：演示编排，由「拨号」动作驱动 ----------
   演示站没有真实 Asterisk 通道：点「拨号」= 坐席进入通话中并产生一通在途通话；
   「挂断」= 通话结束、坐席回空闲。字段口径与 apis/callControl 的 CallControlCall 对齐
  （status/held/linkedId），否则页面按 status 判状态会取不到值。 */
let liveSeq = 0

/* ---------- 客户档案 / 工单 / 站内通知 ----------
   后端三件（通知、SLA 催办、客户ID）已落地，演示站补齐消费链；数据统一走 store 持久化 */

/** 演示登录态只写 loginId（见 login 页 setUser），缺省操作人/通知对象统一归到 admin（2001） */
const DEMO_OPERATOR_ID = 2001
function operatorOf(query: Record<string, unknown>): number {
  return Number(query.operator) || DEMO_OPERATOR_ID
}
function notifyUidOf(query: Record<string, unknown>): string {
  const raw = query.userId
  return raw === undefined || raw === '' ? String(DEMO_OPERATOR_ID) : String(raw)
}

const SEED_Customers: DemoCustomer[] = [
  { id: 'C1001', phone: '13911112222', maskedPhone: '139****2222', name: '陈先生', company: '演示商贸', tags: '套餐咨询,回头客', level: 3, remark: '关注资费与发票', totalCalls: 5, connectedCalls: 3, lastCallTime: '2026-12-02 09:31:20', source: 2 },
  { id: 'C1002', phone: '02258561234', maskedPhone: '022-58****34', name: '前台总机', company: '心飞呼叫科技有限公司', tags: '内部测试', level: 1, remark: '', totalCalls: 3, connectedCalls: 2, lastCallTime: '2026-12-02 09:12:03', source: 1 },
  { id: 'C1003', phone: '18633334444', maskedPhone: '186****4444', name: '李体验', company: '', tags: '投诉倾向', level: 2, remark: '对等待时长敏感', totalCalls: 2, connectedCalls: 1, lastCallTime: '2026-12-02 09:40:00', source: 2 }
]




const SEED_Tickets: DemoTicket[] = [
  { id: 1001, ticketNo: 'TK-20261202-001', title: '客户反映套餐扣费疑问', content: '客户称 11 月套餐多扣一笔，要求核对账单并回复。', phone: '13911112222', callId: '90004', category: '账单', priority: 3, status: 2, assignee: 2001, creator: 2001, customerId: 'C1001', deadline: '2026-12-02 12:31:00', createTime: '2026-12-02 10:31:00' },
  { id: 1002, ticketNo: 'TK-20261202-002', title: '外呼回访未接通，预约回拨', content: '客户方便的回电时间：次日上午。', phone: '02258561234', category: '回访', priority: 2, status: 1, assigneeGroup: 2001, creator: 2001, customerId: 'C1002', deadline: '2026-12-04 22:00:00', createTime: '2026-12-02 14:10:00' },
  { id: 1003, ticketNo: 'TK-20261202-003', title: 'IVR 流程建议增加人工入口', content: '客户按 2 后听不到转人工提示，建议优化语音。', phone: '', callId: '90006', category: '产品建议', priority: 1, status: 1, creator: 2001, deadline: '2026-12-03 10:45:00', createTime: '2026-12-02 09:45:00' },
  { id: 1004, ticketNo: 'TK-20261202-004', title: '内线通话态度投诉', content: '客户反映接听生硬，要求复盘录音。', phone: '18633334444', callId: '90005', category: '服务投诉', priority: 2, status: 3, assignee: 2002, creator: 2001, customerId: 'C1003', deadline: '2026-12-03 10:40:00', closeTime: '2026-12-02 17:00:00', closeRemark: '已辅导并复训', createTime: '2026-12-02 09:40:00' },
  { id: 1005, ticketNo: 'TK-20261202-005', title: '新员工工牌申领', content: '本周五前需发到工位。', phone: '', category: '行政', priority: 1, status: 2, assignee: 2002, creator: 2001, deadline: '2026-12-05 18:00:00', createTime: '2026-12-02 16:20:00' }
]

const SEED_TicketLogs: DemoTicketLog[] = [
  { id: 'L1', ticketId: 1001, action: 'create', fromStatus: undefined, toStatus: 1, operator: 2001, createTime: '2026-12-02 10:31:00' },
  { id: 'L2', ticketId: 1001, action: 'assign', fromStatus: 1, toStatus: 2, operator: 2001, remark: '派单', createTime: '2026-12-02 10:35:00' },
  { id: 'L3', ticketId: 1002, action: 'create', fromStatus: undefined, toStatus: 1, operator: 2001, createTime: '2026-12-02 14:10:00' },
  { id: 'L4', ticketId: 1003, action: 'create', fromStatus: undefined, toStatus: 1, operator: 2001, createTime: '2026-12-02 09:45:00' },
  { id: 'L5', ticketId: 1004, action: 'create', fromStatus: undefined, toStatus: 1, operator: 2001, createTime: '2026-12-02 09:40:00' },
  { id: 'L6', ticketId: 1004, action: 'handle', fromStatus: 1, toStatus: 2, operator: 2002, remark: '先听录音再回复', createTime: '2026-12-02 15:10:00' },
  { id: 'L7', ticketId: 1004, action: 'close', fromStatus: 2, toStatus: 3, operator: 2002, remark: '已辅导并复训', createTime: '2026-12-02 17:00:00' },
  { id: 'L8', ticketId: 1005, action: 'create', fromStatus: undefined, toStatus: 1, operator: 2001, createTime: '2026-12-02 16:20:00' },
  { id: 'L9', ticketId: 1005, action: 'handle', fromStatus: 1, toStatus: 2, operator: 2002, remark: '认领', createTime: '2026-12-02 16:30:00' }
]

const SEED_Notifies: DemoNotify[] = [
  { id: 'N1', userId: 2001, type: 1, title: '工单 TK-20261202-001 派给你处理', content: '客户反映套餐扣费疑问', bizType: 'ticket', bizId: 1001, readStatus: 0, createTime: '2026-12-02 10:35:00' },
  { id: 'N2', userId: 2001, type: 5, title: '工单 TK-20261202-003 SLA 即将超时', content: '低优先级工单 24 小时内需闭环', bizType: 'ticket', bizId: 1003, readStatus: 0, createTime: '2026-12-03 09:00:00' },
  { id: 'N3', userId: 2001, type: 3, title: '工单 TK-20261202-005 已被认领', content: '坐席8001 已认领处理', bizType: 'ticket', bizId: 1005, readStatus: 1, readTime: '2026-12-02 16:35:00', createTime: '2026-12-02 16:31:00' },
  { id: 'N4', userId: 2001, type: 4, title: '工单 TK-20261202-004 已关闭', content: '处理结果：已辅导并复训', bizType: 'ticket', bizId: 1004, readStatus: 1, readTime: '2026-12-02 17:05:00', createTime: '2026-12-02 17:01:00' }
]

function futureTime(hours: number): string {
  const d = new Date(Date.now() + hours * 3600_000)
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:00`
}

/** SLA 口径与后端一致：高 2h / 中 8h / 低 24h */
function slaDeadline(priority: number): string {
  return futureTime(priority >= 3 ? 2 : priority === 2 ? 8 : 24)
}

function customerByPhone(phone: string) {
  const target = normalizePhone(phone)
  return S().customers.find((c) => normalizePhone(String(c.phone)) === target) ?? null
}

function pushTicketLog(ticketId: number, action: string, fromStatus: number | undefined, toStatus: number | undefined, operator: number | undefined, remark?: string) {
  S().ticketLogs.push({
    id: 'L' + Date.now() + Math.random().toString(36).slice(2, 5),
    ticketId,
    action,
    fromStatus,
    toStatus,
    operator,
    remark,
    createTime: now()
  })
  commitNow()
}

/** 幂等：同一工单同一类事件对同一人只留一条，和后端 uk_itxinfei-callcenter_notify_biz 同口径 */
function pushNotify(userId: number | string, type: number, title: string, content: string, bizId: string | number) {
  const exists = S().notifies.some(
    (n) => String(n.userId) === String(userId) && Number(n.type) === type && String(n.bizId) === bizId
  )
  if (exists) return
  S().notifies.unshift({
    id: 'N' + Date.now() + Math.random().toString(36).slice(2, 5),
    userId: Number(userId),
    type,
    title,
    content,
    bizType: 'ticket',
    bizId,
    readStatus: 0,
    createTime: now()
  })
  commitNow()
}

function saveDemoTicket(row: DemoTicket) {
  S().tickets.unshift(row)
  pushTicketLog(row.id, 'create', undefined, 1, row.creator)
  return row
}

/* ---------- 录音质检：模块内存态，刷新即复位（演示轻量流程，不进 store） ----------
   与后端同口径：一通电话一条有效记录；总分 = 五维之和，等级按百分制判（≥90 优秀、≥70 合格） */

const INSPECT_DIM_KEYS = ['scoreService', 'scoreBusiness', 'scoreStandard', 'scoreEmotion', 'scoreRecord'] as const

/** 补总分与等级；等级复用抽检段的 levelOfScore（函数声明提升） */
function withInspectTotal<T extends Record<(typeof INSPECT_DIM_KEYS)[number], number>>(
  draft: T
): T & Pick<DemoInspect, 'totalScore' | 'level'> {
  const totalScore = INSPECT_DIM_KEYS.reduce((sum, key) => sum + draft[key], 0)
  return { ...draft, totalScore, level: levelOfScore(totalScore) }
}

/** 内置评分规则 JSON：与前端 DEFAULT_QUALITY_RULES 同构，设置页读它回显 */
const DEFAULT_RULES_JSON = JSON.stringify({
  dimensions: [
    { key: 'service', name: '服务态度', hint: '语气礼貌、耐心、不敷衍', max: 20 },
    { key: 'business', name: '业务准确', hint: '答案正确、流程完整、无错漏', max: 20 },
    { key: 'standard', name: '沟通规范', hint: '开场收尾语规范、无禁语', max: 20 },
    { key: 'emotion', name: '情绪控制', hint: '不急不躁、能化解冲突', max: 20 },
    { key: 'record', name: '信息记录', hint: '关键信息完整、可追溯', max: 20 }
  ],
  excellent: 90,
  pass: 70
})

const SEED_INSPECTS: InspectDraft[] = [
  { id: 'q1001', callId: '90001', phone: '022-58561234', extension: '8001', callTime: '2026-12-02 09:12:03', fileId: 'rec-90001', scoreService: 18, scoreBusiness: 18, scoreStandard: 17, scoreEmotion: 18, scoreRecord: 17, source: 1, inspector: '王演示', comment: '开场语完整，套餐解释清楚', createTime: '2026-12-02 10:20:00' },
  { id: 'q1002', callId: '90004', phone: '139-1111-2222', extension: '8003', callTime: '2026-12-02 09:31:20', fileId: 'rec-90004', scoreService: 19, scoreBusiness: 18, scoreStandard: 18, scoreEmotion: 17, scoreRecord: 16, source: 1, inspector: '李体验', comment: '转接前未向客户说明，扣规范分', createTime: '2026-12-02 11:05:00' },
  { id: 'q1003', callId: '90006', phone: '022-58565566', extension: '8001', callTime: '2026-12-02 09:45:31', fileId: 'rec-90006', scoreService: 19, scoreBusiness: 19, scoreStandard: 18, scoreEmotion: 18, scoreRecord: 17, source: 1, inspector: '王演示', comment: '机器号识别后的补救话术到位', createTime: '2026-12-02 14:10:00' },
  { id: 'q1004', callId: '90005', phone: '186-3333-4444', extension: '8005', callTime: '2026-12-02 09:40:00', fileId: 'rec-90005', scoreService: 14, scoreBusiness: 13, scoreStandard: 15, scoreEmotion: 12, scoreRecord: 13, source: 1, inspector: '张接听', comment: '内线通话态度生硬，需辅导', createTime: '2026-12-02 16:40:00' },
  { id: 'q1005', callId: '90008', phone: '159-7777-8888', extension: '', callTime: '2026-12-02 10:05:12', scoreService: 18, scoreBusiness: 17, scoreStandard: 16, scoreEmotion: 18, scoreRecord: 17, source: 2, inspector: 'AI质检', comment: 'AI 自动打分：FAQ 命中准确，结束语略仓促', createTime: '2026-12-02 10:12:00' },
  { id: 'q1006', callId: '90009', phone: '136-9999-0000', extension: '', callTime: '2026-12-02 14:22:40', scoreService: 19, scoreBusiness: 18, scoreStandard: 17, scoreEmotion: 18, scoreRecord: 18, source: 2, inspector: 'AI质检', comment: 'AI 自动打分：诉求记录完整', createTime: '2026-12-02 14:30:00' }
]

const SEED_Inspects: DemoInspect[] = SEED_INSPECTS.map(withInspectTotal)


const SEED_QualitySetting: DemoQualitySetting = {
  enabled: 0,
  modelId: null,
  source: 'TEXT',
  inspector: 'AI质检',
  prompt: '',
  rules: DEFAULT_RULES_JSON,
  minSeconds: 10,
  autoSampleEnabled: 0,
  autoSampleRatio: 10
}

/* ---------- 质检申诉：坐席对评分不认可发起，质检主管复核；通过可改判总分 ---------- */

const SEED_APPEALS: DemoAppeal[] = [
  { id: '1001', inspectId: 'q1004', phone: '186-3333-4444', extension: '8005', originalScore: 67, status: 1, reason: '客户情绪激动是催缴场景导致的，不能算坐席情绪控制扣分，第 4 项 12 分给低了', reply: null, revisedScore: null, reviewer: '', createTime: '2026-12-02 17:10:00' },
  { id: '1002', inspectId: 'q1002', phone: '139-1111-2222', extension: '8003', originalScore: 88, status: 2, reason: '转接前已向客户说明「我帮您转接专席」，规范分不该扣', reply: '复核录音确认有说明，规范分修正为 19，总分改判 89', revisedScore: 89, reviewTime: '2026-12-02 18:20:00', reviewer: '王演示', createTime: '2026-12-02 17:40:00' },
  { id: '1003', inspectId: 'q1005', phone: '159-7777-8888', extension: '', originalScore: 86, status: 3, reason: '结束语只是语速快，不算仓促', reply: '录音里结束语未等客户回应即挂断，维持原判', revisedScore: null, reviewTime: '2026-12-02 19:05:00', reviewer: '李体验', createTime: '2026-12-02 18:50:00' }
]

const SEED_Appeals: DemoAppeal[] = SEED_APPEALS.map((row) => ({ ...row }))

/* ---------- AI 通话摘要：挂机后生成，列表/详情/重新生成三个演示接口 ---------- */

const SEED_SUMMARIES: DemoSummary[] = [
  { id: '2001', callId: '90001', intentLevel: 'A', intentLabel: '续费意向强', summary: '客户咨询套餐续费，对比年付优惠后表示要考虑，约定三天内回复。', reason: '明确询问续费价格与优惠，态度积极', modelName: 'QWEN_MAX', createTime: '2026-12-02 09:25:00' },
  { id: '2002', callId: '90002', intentLevel: 'B', intentLabel: '套餐比价中', summary: '外呼未接通，AI 留言告知回拨方式，客户此前咨询过流量包。', reason: '有兴趣但未确认办理', modelName: 'QWEN_MAX', createTime: '2026-12-02 09:30:00' },
  { id: '2003', callId: '90004', intentLevel: 'C', intentLabel: '明确拒绝营销', summary: '客户表示不需要任何推荐，要求不要再拨打。', reason: '无兴趣并明确拒绝', modelName: 'QWEN_MAX', createTime: '2026-12-02 09:45:00' },
  { id: '2004', callId: '90005', intentLevel: 'N', intentLabel: '内部协调电话', summary: '内线通话，内容是排班交接，与业务推广无关。', reason: '无法判断业务意向', modelName: 'DEEPSEEK_V3', createTime: '2026-12-02 09:55:00' },
  { id: '2005', callId: '90008', intentLevel: 'B', intentLabel: '故障申报已记录', summary: '客户反馈宽带频繁掉线，坐席已建单并预约检修时间。', reason: '有服务诉求但未涉及购买', modelName: 'QWEN_MAX', createTime: '2026-12-02 10:20:00' },
  { id: '2006', callId: '90009', intentLevel: 'A', intentLabel: '预约上门办理', summary: '客户确认新装宽带，约定周六上午上门，需携带身份证。', reason: '明确购买行为且时间确定', modelName: 'QWEN_MAX', createTime: '2026-12-02 14:35:00' }
]

const SEED_Summaries: DemoSummary[] = SEED_SUMMARIES.map((row) => ({ ...row }))

/** 摘要行补号码与拨打时间（从话单取，不重复维护一份） */
function withCall(row: DemoSummary) {
  const c = S().cdr.find((x) => x.id === row.callId)
  return { ...row, phone: c?.phone ?? '', callTime: c?.callTime ?? '' }
}


/** 由提交载荷造一条质检记录；号码/分机/录音地址从话单带出，缺项留空不挡演示 */
function inspectFromPayload(payload: Record<string, unknown>, source: number, id?: string): DemoInspect {
  const callId = String(payload.callId ?? '')
  const cdr = S().cdr.find((c) => c.id === callId)
  return withInspectTotal({
    id: id ?? 'Q' + Date.now(),
    callId,
    phone: cdr?.phone ?? '',
    extension: cdr?.extension ?? '',
    callTime: cdr?.callTime ?? '',
    fileId: cdr?.isAi ? undefined : `rec-${cdr?.id ?? callId}`,
    scoreService: Number(payload.scoreService ?? 0),
    scoreBusiness: Number(payload.scoreBusiness ?? 0),
    scoreStandard: Number(payload.scoreStandard ?? 0),
    scoreEmotion: Number(payload.scoreEmotion ?? 0),
    scoreRecord: Number(payload.scoreRecord ?? 0),
    source,
    inspector: String(payload.inspector ?? 'AI质检'),
    comment: String(payload.comment ?? ''),
    createTime: now()
  })
}

/** 汇总口径与前端 QualitySummary 对齐：均分保留两位，质检人按人聚合 */
function qualitySummary(): Record<string, unknown> {
  const list = S().inspects
  const total = list.length
  if (total === 0) {
    return { total: 0, excellent: 0, qualified: 0, improve: 0, avgScore: 0, avgService: 0, avgBusiness: 0, avgStandard: 0, avgEmotion: 0, avgRecord: 0, inspectors: [] }
  }
  const avg = (pick: (row: DemoInspect) => number) => Math.round((list.reduce((sum, row) => sum + pick(row), 0) / total) * 100) / 100
  const byInspector = new Map<string, { inspector: string; total: number; scoreSum: number; excellent: number }>()
  for (const row of list) {
    const entry = byInspector.get(row.inspector) ?? { inspector: row.inspector, total: 0, scoreSum: 0, excellent: 0 }
    entry.total += 1
    entry.scoreSum += Number(row.totalScore)
    if (Number(row.level) === 1) entry.excellent += 1
    byInspector.set(row.inspector, entry)
  }
  return {
    total,
    excellent: list.filter((row) => Number(row.level) === 1).length,
    qualified: list.filter((row) => Number(row.level) === 2).length,
    improve: list.filter((row) => Number(row.level) === 3).length,
    avgScore: avg((row) => Number(row.totalScore)),
    avgService: avg((row) => Number(row.scoreService)),
    avgBusiness: avg((row) => Number(row.scoreBusiness)),
    avgStandard: avg((row) => Number(row.scoreStandard)),
    avgEmotion: avg((row) => Number(row.scoreEmotion)),
    avgRecord: avg((row) => Number(row.scoreRecord)),
    inspectors: [...byInspector.values()].map((entry) => ({
      inspector: entry.inspector,
      total: entry.total,
      avgScore: Math.round((entry.scoreSum / entry.total) * 100) / 100,
      excellent: entry.excellent
    }))
  }
}

/* ---------- 质检抽检：演示轻量流程（数据统一走 store） ---------- */

const SEED_Samples: DemoSample[] = [
  // 总数 / 成功数与 sampleItems() 的实际明细条数对齐（话单池里 5 条呼入接通，含 2 条智能体通话——抽检口径按“呼入接通”计、不限人工），避免卡片与明细互相矛盾
  { id: '30001', name: '本周呼入通话抽检', ratio: 20, beginTime: '2026-12-01 00:00:00', endTime: '2026-12-03 23:59:59', status: 1, totalCount: 5, successCount: 4, remark: '重点听开场语与禁语' },
  { id: '30002', name: '夜间值班人工通话抽检', ratio: 50, beginTime: '2026-12-02 00:00:00', endTime: '2026-12-02 23:59:59', status: 0, totalCount: 0, successCount: 0, remark: '待执行' }
]

/** 抽中的分数梯度：8 组五维分，每组合计依次 92/88/79/85/95/72/81/90，覆盖优秀/合格/待改进三档 */
const SAMPLE_DIM_SCORES = [
  [19, 19, 18, 18, 18],
  [18, 18, 17, 18, 17],
  [16, 16, 16, 16, 15],
  [17, 17, 17, 17, 17],
  [19, 19, 19, 19, 19],
  [15, 15, 14, 14, 14],
  [17, 16, 16, 16, 16],
  [18, 18, 18, 18, 18]
]
/** 明细默认复核记录：前三条已复核，其余待复核 */
const SAMPLE_REVIEWERS = ['王演示', '李体验', '张接听']
const SAMPLE_COMMENTS = ['维持原判', '开场语缺失，已扣服务分', '业务准确无误']

function levelOfScore(score: number): number {
  return score >= 90 ? 1 : score >= 70 ? 2 : 3
}

/** 抽检明细：从话单里取已接通的人工资质通话，逐条映射成分数行；任务未执行时为空 */
function sampleItems(sampleId: string): Record<string, unknown>[] {
  const task = S().samples.find((s) => s.id === String(sampleId))
  if (!task || Number(task.status) !== 1) return []
  return S()
    .cdr.filter((c) => c.type === 1 && c.talkSeconds > 0)
    .slice(0, SAMPLE_DIM_SCORES.length)
    .map((c, index) => {
      const key = `${sampleId}-${c.id}`
      const review = S().sampleReviews.find((r) => r.key === key)
      const done = Boolean(review) || index < SAMPLE_REVIEWERS.length
      const dims = review?.scores ?? SAMPLE_DIM_SCORES[index % SAMPLE_DIM_SCORES.length]
      const score = dims.reduce((sum, value) => sum + value, 0)
      return {
        id: key,
        sampleId,
        callId: c.id,
        inspectId: `ins-${key}`,
        status: done ? 1 : 0,
        reviewer: review?.reviewer ?? (index < SAMPLE_REVIEWERS.length ? SAMPLE_REVIEWERS[index] : undefined),
        reviewTime: review?.reviewTime ?? (index < SAMPLE_REVIEWERS.length ? '2026-12-03 09:05:00' : undefined),
        reviewComment: review?.reviewComment ?? (index < SAMPLE_COMMENTS.length ? SAMPLE_COMMENTS[index] : undefined),
        phone: c.phone,
        callTime: c.callTime,
        scoreService: dims[0],
        scoreBusiness: dims[1],
        scoreStandard: dims[2],
        scoreEmotion: dims[3],
        scoreRecord: dims[4],
        totalScore: score,
        level: levelOfScore(score)
      }
    })
}

/* ---------- 禁呼名单（DNC）：数据统一走 store ---------- */
const SEED_Dncs: DemoDnc[] = [
  { id: '5001', phone: '13800001234', source: 1, remark: '客户明确要求不再致电', enabled: true, createTime: '2026-11-28 10:12:00' },
  { id: '5002', phone: '02258561234', source: 3, remark: '线路商提供的投诉高危号段样本', enabled: true, createTime: '2026-11-30 15:40:00' },
  { id: '5003', phone: '13755556666', source: 2, remark: '外呼时客户口头要求拉黑，待复核后再启用', enabled: false, createTime: '2026-12-02 11:05:00' }
]

/** 号码规范化：只留数字，13 位且 86 开头剥前缀——与后端 CallDncServiceImpl#normalize 同口径 */
function normalizePhone(phone: unknown): string {
  const digits = String(phone ?? '').replace(/\D/g, '')
  return digits.length === 13 && digits.startsWith('86') ? digits.slice(2) : digits
}

/* ---------- Webhook 事件订阅：数据统一走 store ---------- */
const SEED_Webhooks: DemoWebhook[] = [
  { id: '8001', name: 'CRM 通话同步', url: 'https://crm.example.com/itxinfei-callcenter/callback', secret: '', events: 'call.begin,call.hangup', enabled: 1, remark: '客户系统对接人：张工' },
  { id: '8002', name: '数据中台队列事件', url: 'https://dw.example.com/api/webhook/queue', secret: 'demo-secret-key', events: '', enabled: 1, remark: '全部事件' },
  { id: '8003', name: '旧版 BI 接收端', url: 'https://bi.example.com/hook', secret: '', events: 'queue.abandon', enabled: 0, remark: 'BI 已迁移，待下线' }
]

const SEED_WebhookLogs: DemoWebhookLog[] = [
  { id: 'l1', webhookId: '8001', eventType: 'call.hangup', deliveryId: 'd-20261202-0001', payload: '{"event":"call.hangup","callId":"90006","duration":446,"hangupBy":"customer"}', statusCode: 200, success: true, responseText: '{"code":0}', costMs: 87 },
  { id: 'l2', webhookId: '8001', eventType: 'call.begin', deliveryId: 'd-20261202-0002', payload: '{"event":"call.begin","callId":"90008","phone":"15977778888"}', statusCode: 200, success: true, responseText: '{"code":0}', costMs: 64 },
  { id: 'l3', webhookId: '8002', eventType: 'queue.join', deliveryId: 'd-20261202-0003', payload: '{"event":"queue.join","queue":"售前咨询组","callId":"90009"}', statusCode: 502, success: false, responseText: 'connect timeout', costMs: 3001 },
  { id: 'l4', webhookId: '8002', eventType: 'queue.leave', deliveryId: 'd-20261202-0004', payload: '{"event":"queue.leave","queue":"售前咨询组","callId":"90009","reason":"answered"}', statusCode: 200, success: true, responseText: 'ok', costMs: 120 },
  { id: 'l5', webhookId: '8003', eventType: 'queue.abandon', deliveryId: 'd-20261203-0001', payload: '{"event":"queue.abandon","queue":"售后支持组","callId":"90003","waitSeconds":26}', statusCode: 404, success: false, responseText: 'not found', costMs: 45 }
]

/* ---------- 外呼任务号码（数据统一走 store） ---------- */
const SEED_OutboundPhones: DemoOutboundPhone[] = [
  { id: 'p1', taskId: '7001', phone: '138-0000-1234', status: 1, callResult: 1000, callTime: '2026-12-02 09:20:00', count: 1 },
  { id: 'p2', taskId: '7001', phone: '139-1111-2222', status: 1, callResult: 1000, callTime: '2026-12-02 09:24:00', count: 1 },
  { id: 'p3', taskId: '7001', phone: '137-5555-6666', status: 2, callResult: 1000, callTime: '2026-12-02 09:28:00', count: 1 },
  // 两条未拨打：用于演示「删除」与「预约回拨」
  { id: 'p4', taskId: '7001', phone: '186-3333-4444', status: 0, callResult: null, callTime: '', count: 0 },
  { id: 'p5', taskId: '7001', phone: '135-2222-3333', status: 0, callResult: null, callTime: '', count: 0 }
]

function now(): string {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

/** 按过滤条件切片分页：pageNum/pageSize 缺省给第一页 10 条 */
function pageOf<T>(list: T[], params: Record<string, unknown>): { total: number; list: T[] } {
  const pageNum = Number(params.pageNum ?? 1)
  const pageSize = Number(params.pageSize ?? 10)
  const start = (pageNum - 1) * pageSize
  return { total: list.length, list: list.slice(start, start + pageSize) }
}

function toSeat(s: SeedSeat) {
  return {
    id: s.id,
    seatNo: s.seatNo,
    name: s.name,
    extension: s.extension,
    seatType: s.seatType,
    status: s.status,
    registered: s.registered,
    enabled: s.enabled,
    queues: s.queues,
    todayCalls: s.todayCalls,
    todayAnswered: s.todayAnswered,
    todayTalkSeconds: s.todayTalkSeconds,
    todayAnswerRate: s.todayCalls === 0 ? 0 : Math.round((s.todayAnswered / s.todayCalls) * 100),
    statusName: ['离线', '空闲', '通话中', '小休', '话后处理'][s.status] ?? '离线',
  }
}

function toCdr(c: SeedCdr) {
  return {
    id: c.id,
    phone: c.phone,
    type: c.type,
    outType: c.outType,
    extension: c.extension,
    linkedId: c.id,
    channelLine: c.channelLine,
    state: c.state,
    hangupState: c.hangupState,
    amdStatus: c.amdStatus || null,
    hangupUser: c.hangupUser,
    callTime: c.callTime,
    answerTime: c.answerTime || undefined,
    hangupTime: c.hangupTime,
    talkSeconds: c.talkSeconds,
    isAi: c.isAi,
    hasTransfer: c.hasTransfer,
    repeatCount: c.repeatCount,
    fileId: c.isAi ? undefined : `rec-${c.id}`,
  }
}

function ok(data: unknown) {
  return { data, persisted: true }
}

function miss() {
  return null
}

/**
 * 演示字典数据（按 dictTypeCode 分组）。
 * <br/>
 * 系统字典管理页走 `/core/dict/listByType`，模型表单的下拉走 `/core/dict/getDictListByType`
 * （`apis/model.ts` 的 dictRequest 未导出、模块级创建，靠 demoBoot 覆盖 axios.create 接管），
 * 两者共用这一份，避免同一字典两处口径。
 * <br/>
 * MODEL_PROVIDER / MODEL_PROTOCOL 与 `apis/model.ts` 的前端兜底常量对齐（文案一致）——演示站命中字典后
 * 页面优先用字典，取不到仍回落常量，两条路径不能显示出不同文案。
 * MODEL_PROVIDER 额外多一项演示专属「本地演示网关（demo-gateway）」，仅用于让 e2e 能分辨下拉数据来自
 * demo/mock 还是常量兜底。
 */
const DICT_ITEMS: Record<string, Array<Record<string, unknown>>> = {
  YYZL: [
    { id: 'yi1', dictTypeCode: 'YYZL', code: 'zh-CN', name: '中文', locale: 'zh-CN', sortNum: 1 },
    { id: 'yi2', dictTypeCode: 'YYZL', code: 'en-US', name: '英文', locale: 'en-US', sortNum: 2 },
  ],
  dnc_source: [
    { id: 'di1', dictTypeCode: 'dnc_source', code: 'manual', name: '人工录入', sortNum: 1 },
    { id: 'di2', dictTypeCode: 'dnc_source', code: 'import', name: '批量导入', sortNum: 2 },
    { id: 'di3', dictTypeCode: 'dnc_source', code: 'api', name: '接口同步', sortNum: 3 },
  ],
  hangup_reason: [
    { id: 'hi1', dictTypeCode: 'hangup_reason', code: 'customer', name: '客户挂断', sortNum: 1 },
    { id: 'hi2', dictTypeCode: 'hangup_reason', code: 'agent', name: '坐席挂断', sortNum: 2 },
    { id: 'hi3', dictTypeCode: 'hangup_reason', code: 'system', name: '系统挂断', sortNum: 3 },
  ],
  MODEL_PROVIDER: [
    { id: 'mp1', dictTypeCode: 'MODEL_PROVIDER', code: 'dashscope', name: '阿里云百炼（dashscope）', sortNum: 1 },
    { id: 'mp2', dictTypeCode: 'MODEL_PROVIDER', code: 'volcengine', name: '火山引擎（volcengine）', sortNum: 2 },
    { id: 'mp3', dictTypeCode: 'MODEL_PROVIDER', code: 'deepseek', name: '深度求索 DeepSeek', sortNum: 3 },
    { id: 'mp4', dictTypeCode: 'MODEL_PROVIDER', code: 'zhipu', name: '智谱 GLM（zhipu）', sortNum: 4 },
    { id: 'mp5', dictTypeCode: 'MODEL_PROVIDER', code: 'moonshot', name: '月之暗面 Kimi（moonshot）', sortNum: 5 },
    { id: 'mp6', dictTypeCode: 'MODEL_PROVIDER', code: 'minimax', name: 'MiniMax', sortNum: 6 },
    { id: 'mp7', dictTypeCode: 'MODEL_PROVIDER', code: 'iflytek', name: '科大讯飞（iflytek）', sortNum: 7 },
    { id: 'mp8', dictTypeCode: 'MODEL_PROVIDER', code: 'qianfan', name: '百度千帆（qianfan）', sortNum: 8 },
    { id: 'mp9', dictTypeCode: 'MODEL_PROVIDER', code: 'hunyuan', name: '腾讯混元（hunyuan）', sortNum: 9 },
    { id: 'mp10', dictTypeCode: 'MODEL_PROVIDER', code: 'baichuan', name: '百川智能（baichuan）', sortNum: 10 },
    { id: 'mp11', dictTypeCode: 'MODEL_PROVIDER', code: 'stepfun', name: '阶跃星辰（stepfun）', sortNum: 11 },
    { id: 'mp12', dictTypeCode: 'MODEL_PROVIDER', code: 'lingyiwanwu', name: '零一万物（lingyiwanwu）', sortNum: 12 },
    { id: 'mp13', dictTypeCode: 'MODEL_PROVIDER', code: 'openai', name: 'OpenAI', sortNum: 13 },
    // 演示专属：只存在于演示字典，用来证明下拉真的走了 demo/mock 而不是前端常量兜底
    { id: 'mp14', dictTypeCode: 'MODEL_PROVIDER', code: 'demo-gateway', name: '本地演示网关（demo-gateway）', sortNum: 14 },
  ],
  MODEL_PROTOCOL: [
    { id: 'mt1', dictTypeCode: 'MODEL_PROTOCOL', code: 'openai-realtime', name: 'OpenAI Realtime', sortNum: 1 },
    { id: 'mt2', dictTypeCode: 'MODEL_PROTOCOL', code: 'openai-chat', name: 'OpenAI Chat 兼容', sortNum: 2 },
    { id: 'mt3', dictTypeCode: 'MODEL_PROTOCOL', code: 'volc-realtime', name: '豆包实时语音', sortNum: 3 },
    { id: 'mt4', dictTypeCode: 'MODEL_PROTOCOL', code: 'iflytek-ws', name: '讯飞星火 WebSocket', sortNum: 4 },
    { id: 'mt5', dictTypeCode: 'MODEL_PROTOCOL', code: 'cascaded', name: '级联（ASR+LLM+TTS）', sortNum: 5 },
  ]
}

/**
 * 按 URL + 方法匹配演示数据；返回 null 表示未命中，由调用方兜底。
 * params 来自 axios config.params（自定义 adapter 不自动拼 query），与 url 上已有的 query 合并；
 * body 放最后，维持写接口「body 覆盖同名 query」的既有口径。
 */
export function resolveDemo(
  url: string,
  method: string,
  body: unknown,
  params: Record<string, unknown> = {}
): { data: unknown; persisted?: boolean } | null {
  const path = url.split('?')[0]
  const queryFromUrl = Object.fromEntries(new URLSearchParams(url.split('?')[1] ?? ''))
  // axios 的 transformRequest 会先把对象 body 序列化成 JSON 字符串才进 adapter，
  // 不还原成对象的话所有写接口的 mock 分支都收不到参数（历史遗留坑）
  let parsedBody: unknown = body
  if (typeof body === 'string' && body.trim()) {
    try {
      parsedBody = JSON.parse(body)
    } catch {
      parsedBody = undefined
    }
  }
  const query = {
    ...queryFromUrl,
    ...params,
    ...(parsedBody && typeof parsedBody === 'object' ? (parsedBody as Record<string, unknown>) : {})
  }
  const m = method.toLowerCase()

  // ---------- 认证 ----------
  if (path === '/auth/login' && m === 'post') {
    return ok({ accessToken: 'demo-access-token', tokenType: 'itxinfei-callcenter', refreshToken: 'demo-refresh-token', expiresIn: 7200 })
  }
  if (path === '/auth/logout' && m === 'get') return ok(true)
  if (path === '/auth/captcha' && m === 'get') {
    return ok({ key: 'demo-captcha-key', image: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="120" height="40"><rect width="120" height="40" fill="%23f4f7fb"/><text x="30" y="27" font-size="20" fill="%23333">8462</text></svg>' })
  }

  // ---------- 录音质检 ----------
  if (path === '/quality/page' && m === 'get') {
    let list = S().inspects.slice()
    const callId = String(query.callId ?? '').trim()
    if (callId) list = list.filter((row) => String(row.callId) === callId)
    const extension = String(query.extension ?? '').trim()
    if (extension) list = list.filter((row) => String(row.extension) === extension)
    if (query.level !== undefined) list = list.filter((row) => Number(row.level) === Number(query.level))
    const inspector = String(query.inspector ?? '').trim()
    if (inspector) list = list.filter((row) => String(row.inspector).includes(inspector))
    return ok(pageOf(list, query))
  }
  if (path === '/quality/summary' && m === 'get') return ok(qualitySummary())
  if (path === '/quality/setting' && m === 'get') return ok(S().qualitySetting)
  if (path === '/quality/setting' && m === 'put') {
    S().qualitySetting = {
      ...S().qualitySetting,
      enabled: Number(query.enabled ?? S().qualitySetting.enabled),
      modelId: query.modelId ? String(query.modelId) : null,
      source: String(query.source ?? S().qualitySetting.source),
      inspector: String(query.inspector ?? S().qualitySetting.inspector),
      prompt: String(query.prompt ?? ''),
      rules: String(query.rules ?? S().qualitySetting.rules),
      minSeconds: Number(query.minSeconds ?? S().qualitySetting.minSeconds),
      autoSampleEnabled: Number(query.autoSampleEnabled ?? S().qualitySetting.autoSampleEnabled),
      autoSampleRatio: Number(query.autoSampleRatio ?? S().qualitySetting.autoSampleRatio)
    }
    commitNow()
    return ok(true)
  }
  // AI 手动质检：按通话号生成确定性五维（演示口径），找不到话单也照打，避免演示卡在异常分支
  const autoInspectMatch = /^\/quality\/auto\/([^/]+)$/.exec(path)
  if (autoInspectMatch && m === 'post') {
    const callId = decodeURIComponent(autoInspectMatch[1])
    const seedNum = [...callId].reduce((acc, ch) => acc + ch.charCodeAt(0), 0)
    const [scoreService, scoreBusiness, scoreStandard, scoreEmotion, scoreRecord] = [18, 17, 16, 17, 16].map(
      (base, index) => Math.min(20, base + ((seedNum + index) % 4))
    )
    const row = inspectFromPayload(
      { callId, scoreService, scoreBusiness, scoreStandard, scoreEmotion, scoreRecord, inspector: 'AI质检', comment: 'AI 自动打分（演示按通话号生成固定梯度）' },
      2
    )
    S().inspects.unshift(row)
    commitNow()
    return ok(row)
  }
  // /quality/{id}：与 /quality/sample/{id} 靠段数区分（这里正好 3 段）
  if (path.startsWith('/quality/') && m === 'get' && path.split('/').length === 3) {
    const row = S().inspects.find((item) => item.id === path.split('/')[2])
    return row ? ok(row) : miss()
  }
  if (path === '/quality' && m === 'post') {
    S().inspects.unshift(inspectFromPayload(query as Record<string, unknown>, 1))
    commitNow()
    return ok(true)
  }
  if (path === '/quality' && m === 'put') {
    const id = String(query.id ?? '')
    const row = S().inspects.find((item) => item.id === id)
    if (row) {
      Object.assign(row, {
        scoreService: Number(query.scoreService ?? row.scoreService),
        scoreBusiness: Number(query.scoreBusiness ?? row.scoreBusiness),
        scoreStandard: Number(query.scoreStandard ?? row.scoreStandard),
        scoreEmotion: Number(query.scoreEmotion ?? row.scoreEmotion),
        scoreRecord: Number(query.scoreRecord ?? row.scoreRecord),
        inspector: String(query.inspector ?? row.inspector),
        comment: String(query.comment ?? row.comment)
      })
      const totalScore = INSPECT_DIM_KEYS.reduce((sum, key) => sum + row[key], 0)
      row.totalScore = totalScore
      row.level = levelOfScore(totalScore)
    }
    commitNow()
    return ok(Boolean(row))
  }
  const inspectDeleteMatch = /^\/quality\/([^/]+)$/.exec(path)
  if (inspectDeleteMatch && m === 'delete') {
    S().inspects = S().inspects.filter((row) => row.id !== inspectDeleteMatch[1])
    commitNow()
    return ok(true)
  }
  if (path === '/model/dropdown' && m === 'get') {
    return ok(S().models.map((row) => ({ id: row.id, name: row.name, code: row.model })))
  }

  // ---------- 质检申诉 ----------
  if (path === '/quality/appeal/page' && m === 'get') {
    let list = S().appeals.slice()
    if (query.status !== undefined) list = list.filter((row) => Number(row.status) === Number(query.status))
    list.sort((a, b) => String(b.createTime ?? '').localeCompare(String(a.createTime ?? '')))
    return ok(pageOf(list, query))
  }
  if (path === '/quality/appeal' && m === 'post') {
    const inspectId = String(query.inspectId ?? '')
    const inspect = S().inspects.find((item) => item.id === inspectId)
    if (!inspect) return miss()
    const reason = String(query.reason ?? '').trim()
    if (!reason) return miss()
    // 演示口径：同一质检已有任意未删除申诉时只更新理由，不新增第二条（与后端"拒绝重复申诉"的语义保持一致）
    const existing = S().appeals.find((row) => row.inspectId === inspectId)
    if (existing) {
      existing.reason = reason
      existing.createTime = now()
      commitNow()
      return ok(true)
    }
    S().appeals.unshift({
      id: String(1000 + S().appeals.length + 1),
      inspectId,
      phone: inspect.phone,
      extension: inspect.extension,
      originalScore: inspect.totalScore,
      status: 1,
      reason,
      reply: null,
      revisedScore: null,
      reviewer: '',
      createTime: now()
    })
    commitNow()
    return ok(true)
  }
  const appealReviewMatch = /^\/quality\/appeal\/review\/([^/]+)$/.exec(path)
  if (appealReviewMatch && m === 'post') {
    const row = S().appeals.find((item) => item.id === appealReviewMatch[1])
    if (!row || Number(row.status) !== 1) return miss()
    const pass = query.pass === true || String(query.pass) === 'true'
    row.status = pass ? 2 : 3
    row.reply = String(query.reply ?? '') || (pass ? '' : '维持原判')
    row.reviewer = String(query.reviewer ?? '') || '演示主管'
    row.reviewTime = now()
    row.revisedScore = null
    if (pass) {
      const raw = query.revisedScore
      const revised = raw === undefined || raw === null || raw === '' ? null : Number(raw)
      row.revisedScore = revised
      if (revised != null) {
        const inspect = S().inspects.find((item) => item.id === row.inspectId)
        if (inspect) {
          inspect.totalScore = revised
          inspect.level = levelOfScore(revised)
        }
      }
    }
    commitNow()
    return ok(true)
  }

  // ---------- AI 通话摘要 ----------
  if (path === '/summary/page' && m === 'get') {
    let list = S().summaries.map((row) => withCall(row))
    if (query.phone) list = list.filter((row) => String(row.phone ?? '').includes(String(query.phone)))
    if (query.intentLevel !== undefined) {
      list = list.filter((row) => String(row.intentLevel) === String(query.intentLevel))
    }
    list.sort((a, b) => String(b.createTime ?? '').localeCompare(String(a.createTime ?? '')))
    return ok(pageOf(list, query))
  }
  const summaryDetailMatch = /^\/summary\/([^/]+)$/.exec(path)
  if (summaryDetailMatch && m === 'get') {
    const row = S().summaries.find((item) => String(item.callId) === String(summaryDetailMatch[1]))
    if (!row) return miss()
    return ok(withCall(row))
  }
  const summaryRegenMatch = /^\/summary\/regenerate\/([^/]+)$/.exec(path)
  if (summaryRegenMatch && m === 'post') {
    const row = S().summaries.find((item) => String(item.callId) === String(summaryRegenMatch[1]))
    if (!row) return miss()
    // 演示口径：重新生成只刷新文案与时间，不真调大模型
    row.summary = `${row.summary ?? ''}（已按最新轮次重新生成）`
    row.createTime = now()
    commitNow()
    return ok(true)
  }

  // ---------- 质检抽检 ----------
  if (path === '/quality/sample/page' && m === 'get') {
    let list = S().samples.slice()
    if (query.name !== undefined) list = list.filter((s) => String(s.name).includes(String(query.name)))
    if (query.status !== undefined) list = list.filter((s) => Number(s.status) === Number(query.status))
    return ok(pageOf(list, query))
  }
  if (path === '/quality/sample' && m === 'post') {
    const id = 'S' + Date.now()
    S().samples.unshift({
      id,
      name: String(query.name ?? ''),
      ratio: Number(query.ratio ?? 10),
      beginTime: String(query.beginTime ?? ''),
      endTime: String(query.endTime ?? ''),
      status: 0,
      totalCount: 0,
      successCount: 0,
      remark: String(query.remark ?? '')
    })
    commitNow()
    return ok(true)
  }
  const sampleRunMatch = /^\/quality\/sample\/([^/]+)\/run$/.exec(path)
  if (sampleRunMatch && m === 'post') {
    const task = S().samples.find((s) => s.id === sampleRunMatch[1])
    if (task) {
      task.status = 1
      const count = sampleItems(task.id).length
      task.totalCount = count
      task.successCount = Math.max(0, count - 1)
    }
    commitNow()
    return ok(null)
  }
  const sampleItemsMatch = /^\/quality\/sample\/([^/]+)\/items$/.exec(path)
  if (sampleItemsMatch && m === 'get') {
    return ok(pageOf(sampleItems(sampleItemsMatch[1]), query))
  }
  const sampleReviewMatch = /^\/quality\/sample\/item\/([^/]+)\/review$/.exec(path)
  if (sampleReviewMatch && m === 'post') {
    const scores = ['scoreService', 'scoreBusiness', 'scoreStandard', 'scoreEmotion', 'scoreRecord'].map((key) => Number(query[key]))
    const key = sampleReviewMatch[1]
    const exist = S().sampleReviews.findIndex((r) => r.key === key)
    const row = {
      key,
      reviewer: String(query.reviewer ?? ''),
      reviewTime: now(),
      reviewComment: String(query.comment ?? ''),
      scores: scores.every((value) => Number.isFinite(value)) ? scores : undefined
    }
    if (exist >= 0) S().sampleReviews.splice(exist, 1, row)
    else S().sampleReviews.push(row)
    commitNow()
    return ok(null)
  }
  const sampleDeleteMatch = /^\/quality\/sample\/([^/]+)$/.exec(path)
  if (sampleDeleteMatch && m === 'delete') {
    S().samples = S().samples.filter((s) => s.id !== sampleDeleteMatch[1])
    commitNow()
    return ok(true)
  }

  // ---------- Webhook 事件订阅 ----------
  if (path === '/webhook/page' && m === 'get') {
    let list = S().webhooks.slice()
    if (query.name !== undefined) {
      const keyword = String(query.name).trim().toLowerCase()
      if (keyword) list = list.filter((w) => w.name.toLowerCase().includes(keyword))
    }
    if (query.url !== undefined) {
      const keyword = String(query.url).trim().toLowerCase()
      if (keyword) list = list.filter((w) => w.url.toLowerCase().includes(keyword))
    }
    if (query.enabled !== undefined) list = list.filter((w) => Number(w.enabled) === Number(query.enabled))
    return ok(pageOf(list, query))
  }
  if (path === '/webhook/save' && m === 'post') {
    S().webhooks.unshift({
      id: 'W' + Date.now(),
      name: String(query.name ?? ''),
      url: String(query.url ?? ''),
      secret: String(query.secret ?? ''),
      // 后端存的是逗号分隔串，数组转回来即可
      events: Array.isArray(query.events) ? query.events.join(',') : String(query.events ?? ''),
      enabled: Number(query.enabled ?? 1),
      remark: String(query.remark ?? '')
    })
    commitNow()
    return ok(true)
  }
  if (path === '/webhook/update' && m === 'put') {
    const item = S().webhooks.find((w) => w.id === String(query.id))
    if (item) {
      item.name = String(query.name ?? item.name)
      item.url = String(query.url ?? item.url)
      item.events = Array.isArray(query.events) ? query.events.join(',') : String(query.events ?? '')
      item.enabled = Number(query.enabled ?? item.enabled)
      item.remark = String(query.remark ?? '')
      // 密钥留空表示不改
      const secret = String(query.secret ?? '').trim()
      if (secret) item.secret = secret
    }
    commitNow()
    return ok(true)
  }
  const webhookDelete = /^\/webhook\/([^/]+)$/.exec(path)
  if (webhookDelete && m === 'delete') {
    S().webhooks = S().webhooks.filter((w) => w.id !== webhookDelete[1])
    commitNow()
    return ok(true)
  }
  if (path === '/webhook/test' && m === 'post') {
    const url = String(query.url ?? '')
    const bad = /fail|bad|timeout/i.test(url)
    return ok(
      bad
        ? { success: false, statusCode: 502, message: 'connect timeout（演示环境固定对含 fail/bad/timeout 的地址返回失败）', costMs: 3001 }
        : { success: true, statusCode: 200, message: 'ok', costMs: 40 + Math.floor(Math.random() * 120) }
    )
  }
  const retryMatch = /^\/webhook\/retry\/([^/]+)$/.exec(path)
  if (retryMatch && m === 'post') {
    const original = S().webhookLogs.find((log) => log.id === retryMatch[1])
    if (original) {
      original.success = true
      original.statusCode = 200
      original.responseText = 'ok'
      original.costMs = 60 + Math.floor(Math.random() * 80)
    }
    commitNow()
    return ok(Boolean(original))
  }
  if (path === '/webhook/log/page' && m === 'get') {
    let list = S().webhookLogs.slice()
    if (query.webhookId !== undefined) list = list.filter((log) => log.webhookId === String(query.webhookId))
    if (query.eventType !== undefined && String(query.eventType)) {
      list = list.filter((log) => log.eventType === String(query.eventType))
    }
    if (query.success !== undefined) {
      list = list.filter((log) => log.success === (String(query.success) === 'true'))
    }
    return ok(pageOf(list, query))
  }

  // ---------- 禁呼名单（DNC）----------
  if (path === '/dnc/page' && m === 'get') {
    let list = S().dncs.slice()
    if (query.phone !== undefined) {
      const keyword = normalizePhone(query.phone)
      if (keyword) list = list.filter((d) => d.phone.includes(keyword))
    }
    if (query.source !== undefined) list = list.filter((d) => Number(d.source) === Number(query.source))
    if (query.enabled !== undefined) list = list.filter((d) => d.enabled === (String(query.enabled) === 'true'))
    return ok(pageOf(list, query))
  }
  if (path === '/dnc' && m === 'post') {
    S().dncs.unshift({
      id: 'D' + Date.now(),
      phone: normalizePhone(query.phone),
      source: Number(query.source ?? 1),
      remark: String(query.remark ?? ''),
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false',
      createTime: now()
    })
    commitNow()
    return ok(true)
  }
  if (path === '/dnc' && m === 'put') {
    const item = S().dncs.find((d) => d.id === String(query.id))
    if (item) {
      item.phone = normalizePhone(query.phone || item.phone)
      item.source = Number(query.source ?? item.source)
      item.remark = String(query.remark ?? '')
      item.enabled = query.enabled === undefined ? item.enabled : String(query.enabled) !== 'false'
    }
    commitNow()
    return ok(true)
  }
  const dncEnabledMatch = /^\/dnc\/([^/]+)\/enabled$/.exec(path)
  if (dncEnabledMatch && m === 'post') {
    const item = S().dncs.find((d) => d.id === dncEnabledMatch[1])
    if (item) item.enabled = String(query.enabled) === 'true'
    commitNow()
    return ok(true)
  }
  const dncDeleteMatch = /^\/dnc\/([^/]+)$/.exec(path)
  if (dncDeleteMatch && m === 'delete') {
    S().dncs = S().dncs.filter((d) => d.id !== dncDeleteMatch[1])
    commitNow()
    return ok(true)
  }
  if (path === '/dnc/check' && m === 'get') {
    const phone = normalizePhone(query.phone)
    // 与后端一致：只看启用中的名单，停用的号码不拦截
    return ok(Boolean(phone) && S().dncs.some((d) => d.enabled && d.phone === phone))
  }

  // ---------- 工作台聚合 ----------
  if (path === '/seat/page' && m === 'get') {
    let list = S().seats.map(toSeat)
    if (query.status !== undefined) list = list.filter((s) => s.status === Number(query.status))
    if (query.onlineOnly) list = list.filter((s) => s.status !== 0)
    return ok(pageOf(list, query))
  }
  if (path === '/cdr/page' && m === 'get') {
    let list = S().cdr.map(toCdr)
    if (query.type !== undefined) list = list.filter((c) => c.type === Number(query.type))
    if (query.state !== undefined) list = list.filter((c) => c.state === Number(query.state))
    if (query.hangupState !== undefined) list = list.filter((c) => c.hangupState === Number(query.hangupState))
    if (query.phone) list = list.filter((c) => c.phone.includes(String(query.phone)))
    return ok(pageOf(list, query))
  }
  if (path === '/cdr/stats' && m === 'get') {
    const total = S().cdr.length
    const answered = S().cdr.filter((c) => c.talkSeconds > 0).length
    const hourly = Array.from({ length: 24 }, (_, h) => {
      const inHour = S().cdr.filter((c) => Number(c.callTime.slice(11, 13)) === h)
      return { hour: h, total: inHour.length, answered: inHour.filter((c) => c.talkSeconds > 0).length, missed: inHour.filter((c) => c.talkSeconds === 0).length }
    })
    return ok({
      date: '2026-12-02',
      totalCalls: total,
      answeredCalls: answered,
      inboundCalls: S().cdr.filter((c) => c.type === 1).length,
      outboundCalls: S().cdr.filter((c) => c.type === 2).length,
      innerCalls: S().cdr.filter((c) => c.type === 3).length,
      aiCalls: S().cdr.filter((c) => c.isAi).length,
      transferCalls: S().cdr.filter((c) => c.hasTransfer).length,
      answerRate: total === 0 ? 0 : Math.round((answered / total) * 100),
      aiRate: total === 0 ? 0 : Math.round((S().cdr.filter((c) => c.isAi).length / total) * 100),
      avgDurationSeconds: answered === 0 ? 0 : Math.round(S().cdr.reduce((a, c) => a + c.talkSeconds, 0) / answered),
      hourly,
    })
  }
  if (path === '/cdr/report' && m === 'get') {
    // 三档口径与后端 CdrStatsMapper.selectSeatReport/selectLineReport/selectQueueReport 对齐：
    //   seat  按最后处理分机，空分机单列「(未分配)」
    //   line  按中继线路，空线路单列「(未走中继)」
    //   queue 只统计转接腿（一次转接算一条，等价 call_transfer_info join call_info），
    //         空队列单列「(未指定队列)」；未转人工的通话不计入
    // 缺省/未知维度与后端一致走 seat。
    const dim = String(query.dimension ?? '').trim().toLowerCase()
    let pool = S().cdr
    let keyOf: (c: SeedCdr) => string
    if (dim === 'line') {
      keyOf = (c) => c.channelLine || '(未走中继)'
    } else if (dim === 'queue') {
      pool = S().cdr.filter((c) => c.hasTransfer)
      keyOf = (c) => c.targetQueue || '(未指定队列)'
    } else {
      keyOf = (c) => c.extension || '(未分配)'
    }
    type Bucket = { total: number; answered: number; missed: number; inbound: number; outbound: number; transferred: number; talkSeconds: number }
    const buckets = new Map<string, Bucket>()
    for (const c of pool) {
      const row = buckets.get(keyOf(c)) ?? { total: 0, answered: 0, missed: 0, inbound: 0, outbound: 0, transferred: 0, talkSeconds: 0 }
      row.total++
      if (c.answerTime) row.answered++
      else row.missed++
      if (c.type === 1) row.inbound++
      if (c.type === 2) row.outbound++
      if (c.hasTransfer) row.transferred++
      row.talkSeconds += c.talkSeconds
      buckets.set(keyOf(c), row)
    }
    return ok(
      [...buckets.entries()]
        .map(([key, row]) => ({
          key,
          ...row,
          answerRate: row.total === 0 ? 0 : Math.round((row.answered / row.total) * 100),
          avgSeconds: row.answered === 0 ? 0 : Math.round(row.talkSeconds / row.answered),
        }))
        .sort((a, b) => b.total - a.total)
    )
  }
  if (path === '/cdr/ai-share' && m === 'get') {
    const total = S().cdr.length
    const answered = S().cdr.filter((c) => c.talkSeconds > 0).length
    const ai = S().cdr.filter((c) => c.isAi && !c.hasTransfer && c.talkSeconds > 0).length
    const transfer = S().cdr.filter((c) => c.hasTransfer).length
    const other = Math.max(0, answered - ai - transfer)
    const pct = (n: number) => (answered === 0 ? 0 : Math.round((n / answered) * 10000) / 100)
    return ok({
      begin: '2026-12-02',
      end: '2026-12-02',
      totalCalls: total,
      answeredCalls: answered,
      aiCalls: ai,
      transferCalls: transfer,
      otherCalls: other,
      aiRate: pct(ai),
      transferRate: pct(transfer),
      otherRate: pct(other)
    })
  }
  if (path === '/cdr/seat-worktime' && m === 'get') {
    // 演示按注册坐席推算：在线 8 小时基准逐人递减，示忙按话务量浮动；占用率=(通话+示忙)/在线
    const rows = S().seats
      .filter((s) => s.registered && s.status !== 0)
      .map((s, index) => {
        const online = 28800 - index * 600
        const talk = s.todayTalkSeconds || 0
        const busy = Math.round(online * (index === 3 ? 0.18 : 0.1))
        const idle = Math.max(0, online - talk - busy)
        return {
          seatId: Number(s.id),
          seatNo: s.seatNo,
          name: s.name,
          extension: s.extension,
          onlineSeconds: online,
          talkSeconds: talk,
          busySeconds: busy,
          idleSeconds: idle,
          occupancyRate: Math.round(((talk + busy) / online) * 10000) / 100
        }
      })
    return ok(rows)
  }
  if (path === '/cdr/export' && m === 'get') return ok(new Blob(['心飞呼叫演示导出样例'], { type: 'application/octet-stream' }))
  // ---------- SLA 报表：服务水平/放弃率/48 个半小时槽趋势/队列维度 ----------
  if (path === '/sla/report' && m === 'get') {
    const queues = [
      { queueName: '售前咨询组', total: 26, answered: 24, abandoned: 2, answerRate: 92.31, abandonRate: 7.69, avgWaitSeconds: 9, serviceLevel: 88.46 },
      { queueName: '售后支持组', total: 15, answered: 11, abandoned: 4, answerRate: 73.33, abandonRate: 26.67, avgWaitSeconds: 21, serviceLevel: 60.00 },
      { queueName: '会员专线', total: 7, answered: 6, abandoned: 1, answerRate: 85.71, abandonRate: 14.29, avgWaitSeconds: 14, serviceLevel: 71.43 }
    ]
    // 16 个繁忙半小时槽（slot = 小时 × 2 + 半点）分配进队/接通/放弃/20s 内接通，合计 48/41/7/39；其余槽为 0
    const busy: Record<number, [number, number, number, number]> = {
      16: [4, 4, 0, 4],
      17: [2, 2, 0, 2],
      18: [5, 5, 0, 5],
      19: [4, 3, 1, 2],
      20: [5, 5, 0, 5],
      21: [3, 2, 1, 2],
      22: [3, 3, 0, 3],
      23: [2, 1, 1, 1],
      28: [4, 4, 0, 4],
      29: [3, 2, 1, 2],
      30: [4, 4, 0, 4],
      31: [2, 1, 1, 1],
      32: [3, 3, 0, 3],
      33: [1, 0, 1, 0],
      34: [2, 2, 0, 1],
      35: [1, 0, 1, 0]
    }
    const slots = Array.from({ length: 48 }, (_, s) => {
      const [total, answered, abandoned, slaAnswered] = busy[s] ?? [0, 0, 0, 0]
      return { slot: s, total, answered, abandoned, slaAnswered }
    })
    return ok({
      begin: '2026-12-02',
      end: '2026-12-02',
      total: 48,
      answered: 41,
      abandoned: 7,
      answerRate: 85.42,
      abandonRate: 14.58,
      avgWaitSeconds: 12,
      avgAbandonSeconds: 25,
      serviceLevel: 81.25,
      slots,
      queues
    })
  }
  // 实时轮次留档：仅 AI 通话有数据，演示固定三条（含一次被打断），让详情页能直接看到效果
  if (path.startsWith('/cdr/') && path.endsWith('/turns') && m === 'get') {
    const callId = path.split('/')[2]
    const detail = S().cdr.find((c) => c.id === callId)
    if (!detail?.isAi) return ok([])
    return ok([
      { id: `${callId}-1`, seq: 1, userText: '你好，我想咨询一下会员套餐', botText: '您好，本月会员套餐包含每月 8 折优惠，需要我为您详细介绍吗？', interrupted: false, createTime: detail.callTime },
      { id: `${callId}-2`, seq: 2, userText: '好的，先说说是怎么扣费的', botText: '扣费规则是……', interrupted: true, createTime: detail.callTime },
      { id: `${callId}-3`, seq: 3, userText: '那帮我开通吧', botText: '已为您登记开通，稍后会有短信确认，感谢来电。', interrupted: false, createTime: detail.answerTime || detail.callTime },
    ])
  }
  if (path.startsWith('/cdr/') && path.endsWith('/recording') && m === 'get') {
    return ok({ url: `demo-recording-${path.split('/')[2]}.wav` })
  }
  // /cdr/{id}：split 后 ['','cdr','{id}'] 长度 3；原来写 !path.includes('/') 与 startsWith('/cdr/') 自相矛盾，永远不命中
  if (path.startsWith('/cdr/') && m === 'get' && path.split('/').length === 3) {
    const detail = S().cdr.find((c) => c.id === path.split('/')[2])
    if (!detail) return miss()
    const base = toCdr(detail)
    return ok({
      ...base,
      messages: detail.isAi
        ? [
            { id: '1', callId: detail.id, type: 0, message: '你好，我想咨询一下会员套餐', createTime: detail.callTime },
            { id: '2', callId: detail.id, type: 1, message: '好的，为您介绍本月会员套餐，包含每月 8 折优惠', createTime: detail.callTime },
          ]
        : [],
      transfers: detail.hasTransfer
        ? [{ id: 't1', callInfoId: detail.id, extension: '8003', queue: '售前咨询组', state: 10, hangupState: 1000, readyTime: detail.callTime, answerTime: detail.answerTime, hangupTime: detail.hangupTime }]
        : [],
      agentName: detail.isAi ? '演示接待智能体' : undefined,
      modelName: detail.isAi ? 'itxinfei-callcenter-model-demo' : undefined,
    })
  }

  if (path === '/model/ai-status' && m === 'get') return ok({ configured: true, loaded: true, models: [{ name: 'itxinfei-callcenter-model-demo', status: 'ready' }] })
  const buildRealtime = () => {
    const summary = {
      total: S().seats.length,
      online: S().seats.filter((s) => s.status !== 0).length,
      devicesOnline: S().seats.filter((s) => s.registered).length,
      idle: S().seats.filter((s) => s.status === 1).length,
      busy: S().seats.filter((s) => s.status === 2).length,
      rest: S().seats.filter((s) => s.status === 3).length,
      afterCall: S().seats.filter((s) => s.status === 4).length,
    }
    const sessions = S().cdr.filter((c) => c.isAi && c.talkSeconds > 0).slice(0, 3).map((c) => ({
      channel: `PJSIP/${c.extension || 'ai'}-${c.id}`,
      agentId: c.extension ? Number(c.extension) : undefined,
      model: 'itxinfei-callcenter-model-demo',
      phase: 'CONVERSING',
      startedAt: c.callTime,
      durationSeconds: c.talkSeconds,
      lastUserText: '好的，我明白了',
    }))
    return {
      generatedAt: now(),
      summary,
      seats: S().seats.filter((s) => s.status !== 0).map(toSeat),
      queues: [
        { skillId: '2001', queueName: '售前咨询组', showName: '售前咨询组', members: 2, paused: 0, available: 1 },
        { skillId: '2002', queueName: '售后支持组', showName: '售后支持组', members: 1, paused: 0, available: 0 },
      ],
      sessions,
      sessionCount: sessions.length,
    }
  }
  if (path === '/monitor/realtime' && m === 'get') return ok(buildRealtime())
  // 大屏复用实时监控快照，再拼一份今日话务聚合（demo 由通话记录推算）
  if (path === '/monitor/wallboard' && m === 'get') {
    const calls = S().cdr.filter((c) => !c.isAi && c.callTime)
    const joins = calls.length
    const answered = calls.filter((c) => c.talkSeconds > 0).length
    const abandoned = Math.max(0, joins - answered)
    const rate = (n: number) => (joins ? Math.round((n / joins) * 1000) / 10 : 0)
    const waits = calls.map((c) => {
      if (!c.answerTime || !c.callTime) return 0
      const diff = (new Date(c.answerTime.replace(/-/g, '/')).getTime() - new Date(c.callTime.replace(/-/g, '/')).getTime()) / 1000
      return Math.max(0, Math.round(diff))
    })
    const avgWait = waits.length ? Math.round(waits.reduce((a, b) => a + b, 0) / waits.length) : 0
    return ok({
      ...buildRealtime(),
      today: {
        queueJoins: joins,
        answered,
        abandoned,
        answerRate: rate(answered),
        abandonRate: rate(abandoned),
        avgWaitSeconds: avgWait,
        avgAbandonSeconds: abandoned ? 6 : 0,
        serviceLevel: 85,
        totalWaiting: 3,
        longestWaitSeconds: 42,
        collected: true,
      },
    })
  }
  if (path === '/tenant/current' && m === 'get') {
    return ok({ id: '1', tenantCode: 'DEMO', tenantName: '心飞呼叫 · 演示租户', enabled: 1, seatCount: 5, skillCount: 4, trunkCount: 3, didCount: 12, platform: false, expireTime: 4102444800000 })
  }
  if (path === '/platform/tenant/page' && m === 'get') {
    return ok(pageOf([{ id: '1', tenantCode: 'DEMO', tenantName: '心飞呼叫 · 演示租户', enabled: 1, createTime: '2026-11-01 10:00:00' }], query))
  }

  // ---------- 菜单与权限（system 服务） ----------
  if (path === '/core/function/but/code' && m === 'get') {
    // 必须与页面 v-permission 编码一致（口径=tb_core_function.function_type IN (0,2) 的真实 code，不带 ITXINFEI_CALLCENTER_ 前缀）。
    // 缺码会让 v-permission 在 ready 后判定为无权限并隐藏按钮，演示站出现「按钮集体消失」（O-T29-01）。
    return ok([
      'SYSTEM_USER_ADD', 'SYSTEM_USER_UPDATE', 'SYSTEM_USER_DELETE', 'SYSTEM_USER_ENABLE', 'SYSTEM_USER_RESETPASSWORD',
      'SYSTEM_ROLE_ADD', 'SYSTEM_ROLE_UPDATE', 'SYSTEM_ROLE_DELETE', 'SYSTEM_ROLE_USER', 'SYSTEM_ROLE_ADDUSER',
      'SYSTEM_ROLE_DELUSER', 'SYSTEM_ROLE_SELECT_URL', 'SYSTEM_ROLE_UPDATEFUNCTION',
      'SYSTEM_ORG_ADD', 'SYSTEM_ORG_UPDATE', 'SYSTEM_ORG_DELETE',
      'SYSTEM_FUNCTION_ADD', 'SYSTEM_FUNCTION_UPDATE', 'SYSTEM_FUNCTION_DELETE', 'SYSTEM_FUNCTION_HIDE', 'SYSTEM_FUNCTION_GENERATE',
      'SYSTEM_DICT_TYPE_ADD', 'SYSTEM_DICT_TYPE_UPDATE', 'SYSTEM_DICT_TYPE_DELETE',
      'SYSTEM_DICT_SAVE', 'SYSTEM_DICT_STOP', 'SYSTEM_DICT_DELETE',
      'CALL_ROUTER_CREATE', 'CALL_ROUTER_DELETE', 'CALL_ROUTER_SWITCH', 'CALL_ROUTER_CONFIG',
      // 旧演示遗留码，页面已无引用，保留避免未知引用失效
      'ITXINFEI_CALLCENTER_CALL_SEAT_OPS', 'ITXINFEI_CALLCENTER_CALL_CDR_EXPORT', 'ITXINFEI_CALLCENTER_CALL_OUTBOUND_TASK',
      'ITXINFEI_CALLCENTER_IVR_FLOW_EDIT', 'ITXINFEI_CALLCENTER_SYSTEM_USER_ADD',
    ])
  }
  if (path === '/core/function/listMenuTree' && m === 'get') {
    // code 必须与前端静态菜单的 perm 编码一致，否则菜单被收敛逻辑过滤掉。
    // 页面叶子 ITXINFEI_CALLCENTER_PAGE_* / SYSTEM_* 与 sql/itxinfei-callcenter-db-menu-pages-20261207.sql 一一对应。
    const leaf = (id: string, parentId: string, functionName: string, code: string) => ({
      id,
      parentId,
      functionName,
      code,
      functionType: 1,
    })
    return ok([
      leaf('g0', '0', '工作台', 'ITXINFEI_CALLCENTER_PAGE_DASHBOARD'),
      { id: 'g1', parentId: 0, functionName: '坐席与技能', code: 'ITXINFEI_CALLCENTER_CALL_SEAT_OPS', functionType: 1, children: [
        leaf('11', 'g1', '坐席管理', 'ITXINFEI_CALLCENTER_PAGE_SEAT'),
        leaf('12', 'g1', '坐席工作台', 'ITXINFEI_CALLCENTER_PAGE_WORKBENCH'),
        leaf('13', 'g1', '技能组', 'ITXINFEI_CALLCENTER_PAGE_SKILL'),
        leaf('14', 'g1', '实时监控', 'ITXINFEI_CALLCENTER_PAGE_MONITOR'),
        leaf('15', 'g1', '实时大屏', 'ITXINFEI_CALLCENTER_PAGE_WALLBOARD'),
      ]},
      { id: 'g2', parentId: 0, functionName: '线路与号码', code: 'ITXINFEI_CALLCENTER_CALL_RESOURCE', functionType: 1, children: [
        leaf('21', 'g2', '线路管理', 'ITXINFEI_CALLCENTER_PAGE_TRUNK'),
        leaf('22', 'g2', '线路供应商', 'ITXINFEI_CALLCENTER_PAGE_LINE_PROVIDER'),
        leaf('23', 'g2', '号码管理', 'ITXINFEI_CALLCENTER_PAGE_NUMBER'),
        leaf('24', 'g2', 'DID 归属', 'ITXINFEI_CALLCENTER_PAGE_DID'),
        leaf('25', 'g2', '语音文件', 'ITXINFEI_CALLCENTER_PAGE_VOICE'),
        leaf('26', 'g2', '路由管理', 'ITXINFEI_CALLCENTER_PAGE_ROUTE'),
      ]},
      { id: 'g3', parentId: 0, functionName: '外呼与触达', code: 'ITXINFEI_CALLCENTER_CALL_OUTBOUND', functionType: 1, children: [
        leaf('31', 'g3', '外呼任务', 'ITXINFEI_CALLCENTER_PAGE_OUTBOUND'),
        leaf('32', 'g3', '禁呼名单', 'ITXINFEI_CALLCENTER_PAGE_DNC'),
        leaf('33', 'g3', '日程管理', 'ITXINFEI_CALLCENTER_PAGE_SCHEDULE'),
        leaf('34', 'g3', '站内通知', 'ITXINFEI_CALLCENTER_PAGE_NOTIFY'),
        leaf('35', 'g3', '工单', 'ITXINFEI_CALLCENTER_PAGE_TICKET'),
      ]},
      { id: 'g4', parentId: 0, functionName: '记录与报表', code: 'ITXINFEI_CALLCENTER_CALL_RECORD', functionType: 1, children: [
        leaf('41', 'g4', '通话记录', 'ITXINFEI_CALLCENTER_PAGE_CDR'),
        leaf('42', 'g4', '通话报表', 'ITXINFEI_CALLCENTER_PAGE_CDR_REPORT'),
        leaf('43', 'g4', '服务水平报表', 'ITXINFEI_CALLCENTER_PAGE_SLA'),
        leaf('44', 'g4', '坐席工时', 'ITXINFEI_CALLCENTER_PAGE_WORKTIME'),
        leaf('45', 'g4', '通话摘要', 'ITXINFEI_CALLCENTER_PAGE_SUMMARY'),
        leaf('46', 'g4', '费率配置', 'ITXINFEI_CALLCENTER_PAGE_BILLING_RATE'),
        leaf('47', 'g4', '月度预算', 'ITXINFEI_CALLCENTER_PAGE_BILLING_BUDGET'),
      ]},
      { id: 'g5', parentId: 0, functionName: '质量与服务', code: 'ITXINFEI_CALLCENTER_CALL_QUALITY', functionType: 1, children: [
        leaf('51', 'g5', '录音质检', 'ITXINFEI_CALLCENTER_PAGE_QUALITY'),
        leaf('52', 'g5', '质检抽检', 'ITXINFEI_CALLCENTER_PAGE_QUALITY_SAMPLE'),
        leaf('53', 'g5', '服务评价', 'ITXINFEI_CALLCENTER_PAGE_EVAL'),
        leaf('54', 'g5', '客户档案', 'ITXINFEI_CALLCENTER_PAGE_CUSTOMER'),
      ]},
      { id: 'g6', parentId: 0, functionName: 'IVR 编排', code: 'ITXINFEI_CALLCENTER_CALL_IVR', functionType: 1, children: [
        leaf('61', 'g6', '流程管理', 'ITXINFEI_CALLCENTER_PAGE_IVR_FLOW'),
        leaf('62', 'g6', '智能体技能', 'ITXINFEI_CALLCENTER_PAGE_AGENT_SKILL'),
        leaf('63', 'g6', '智能体变量', 'ITXINFEI_CALLCENTER_PAGE_AGENT_VARIABLE'),
        leaf('64', 'g6', '用户画像', 'ITXINFEI_CALLCENTER_PAGE_AGENT_PROFILE'),
      ]},
      { id: 'g7', parentId: 0, functionName: '智能体与 AI', code: 'ITXINFEI_CALLCENTER_CALL_AGENT_AI', functionType: 1, children: [
        leaf('71', 'g7', '智能体管理', 'ITXINFEI_CALLCENTER_PAGE_AGENT'),
        leaf('72', 'g7', '模型配置', 'ITXINFEI_CALLCENTER_PAGE_MODEL'),
        leaf('73', 'g7', '知识库', 'ITXINFEI_CALLCENTER_PAGE_KNOWLEDGE'),
        leaf('74', 'g7', 'AI 提示词', 'ITXINFEI_CALLCENTER_PAGE_PROMPT'),
      ]},
      { id: 'g8', parentId: 0, functionName: '组织与账号', code: 'SYSTEM_USER', functionType: 1, children: [
        leaf('81', 'g8', '用户管理', 'SYSTEM_USER'),
        leaf('82', 'g8', '角色管理', 'SYSTEM_ROLE'),
        leaf('83', 'g8', '组织机构', 'SYSTEM_ORG'),
        leaf('84', 'g8', '菜单权限', 'SYSTEM_FUNCTION'),
      ]},
      { id: 'g9', parentId: 0, functionName: '系统配置', code: 'SYSTEM_DICT', functionType: 1, children: [
        leaf('91', 'g9', '字典管理', 'SYSTEM_DICT'),
        leaf('92', 'g9', '系统参数', 'SYSTEM_PARAMS'),
        leaf('93', 'g9', '监控设置', 'SYSTEM_MONITOR_CONFIG'),
        leaf('94', 'g9', '操作日志', 'OPERATE_LOG'),
        leaf('95', 'g9', '事件订阅', 'SYSTEM_EVENT_SUBSCRIBE'),
      ]},
    ])
  }
  // ---------- 系统管理：菜单权限 / 组织角色 / 字典（原先缺失，未命中会被兜底成空对象触发页面红错） ----------
  if (path === '/core/menu/listName' && m === 'get') {
    return ok([
      { id: 'c1', name: '心飞呼叫后台', hasChildren: true, children: [
        { id: 'm0', clientId: 'c1', name: '工作台', sort: 0 },
        { id: 'm1', clientId: 'c1', name: '坐席与技能', sort: 1 },
        { id: 'm2', clientId: 'c1', name: '线路与号码', sort: 2 },
        { id: 'm3', clientId: 'c1', name: '外呼与触达', sort: 3 },
        { id: 'm4', clientId: 'c1', name: '记录与报表', sort: 4 },
        { id: 'm5', clientId: 'c1', name: '质量与服务', sort: 5 },
        { id: 'm6', clientId: 'c1', name: 'IVR 编排', sort: 6 },
        { id: 'm7', clientId: 'c1', name: '智能体与 AI', sort: 7 },
        { id: 'm8', clientId: 'c1', name: '组织与账号', sort: 8 },
        { id: 'm9', clientId: 'c1', name: '系统配置', sort: 9 },
      ]},
    ])
  }
  if (path.startsWith('/core/function/listByParent/') && m === 'get') {
    const roots = [
      { id: 'f0', clientId: 'c1', functionName: '工作台', code: 'ITXINFEI_CALLCENTER_PAGE_DASHBOARD', parentId: 0, functionType: 1, sort: 0, isHide: false, hasChildren: false },
      { id: 'f1', clientId: 'c1', functionName: '坐席与技能', code: 'ITXINFEI_CALLCENTER_CALL_SEAT_OPS', parentId: 0, functionType: 1, sort: 1, isHide: false, hasChildren: true },
      { id: 'f2', clientId: 'c1', functionName: '线路与号码', code: 'ITXINFEI_CALLCENTER_CALL_RESOURCE', parentId: 0, functionType: 1, sort: 2, isHide: false, hasChildren: true },
      { id: 'f3', clientId: 'c1', functionName: '外呼与触达', code: 'ITXINFEI_CALLCENTER_CALL_OUTBOUND', parentId: 0, functionType: 1, sort: 3, isHide: false, hasChildren: true },
      { id: 'f4', clientId: 'c1', functionName: '记录与报表', code: 'ITXINFEI_CALLCENTER_CALL_RECORD', parentId: 0, functionType: 1, sort: 4, isHide: false, hasChildren: true },
      { id: 'f5', clientId: 'c1', functionName: '质量与服务', code: 'ITXINFEI_CALLCENTER_CALL_QUALITY', parentId: 0, functionType: 1, sort: 5, isHide: false, hasChildren: true },
      { id: 'f6', clientId: 'c1', functionName: 'IVR 编排', code: 'ITXINFEI_CALLCENTER_CALL_IVR', parentId: 0, functionType: 1, sort: 6, isHide: false, hasChildren: true },
      { id: 'f7', clientId: 'c1', functionName: '智能体与 AI', code: 'ITXINFEI_CALLCENTER_CALL_AGENT_AI', parentId: 0, functionType: 1, sort: 7, isHide: false, hasChildren: true },
      { id: 'f8', clientId: 'c1', functionName: '组织与账号', code: 'SYSTEM_USER', parentId: 0, functionType: 1, sort: 8, isHide: false, hasChildren: true },
      { id: 'f9', clientId: 'c1', functionName: '系统配置', code: 'SYSTEM_DICT', parentId: 0, functionType: 1, sort: 9, isHide: false, hasChildren: true },
    ]
    const fn = (id: string, parentId: string, functionName: string, code: string, sort: number) => ({
      id,
      clientId: 'c1',
      parentId,
      functionName,
      code,
      functionType: 1,
      sort,
    })
    const children: Record<string, Array<Record<string, unknown>>> = {
      f1: [
        fn('f11', 'f1', '坐席管理', 'ITXINFEI_CALLCENTER_PAGE_SEAT', 1),
        fn('f12', 'f1', '坐席工作台', 'ITXINFEI_CALLCENTER_PAGE_WORKBENCH', 2),
        fn('f13', 'f1', '技能组', 'ITXINFEI_CALLCENTER_PAGE_SKILL', 3),
        fn('f14', 'f1', '实时监控', 'ITXINFEI_CALLCENTER_PAGE_MONITOR', 4),
        fn('f15', 'f1', '实时大屏', 'ITXINFEI_CALLCENTER_PAGE_WALLBOARD', 5),
      ],
      f2: [
        fn('f21', 'f2', '线路管理', 'ITXINFEI_CALLCENTER_PAGE_TRUNK', 1),
        fn('f22', 'f2', '线路供应商', 'ITXINFEI_CALLCENTER_PAGE_LINE_PROVIDER', 2),
        fn('f23', 'f2', '号码管理', 'ITXINFEI_CALLCENTER_PAGE_NUMBER', 3),
        fn('f24', 'f2', 'DID 归属', 'ITXINFEI_CALLCENTER_PAGE_DID', 4),
        fn('f25', 'f2', '语音文件', 'ITXINFEI_CALLCENTER_PAGE_VOICE', 5),
        fn('f26', 'f2', '路由管理', 'ITXINFEI_CALLCENTER_PAGE_ROUTE', 6),
      ],
      f3: [
        fn('f31', 'f3', '外呼任务', 'ITXINFEI_CALLCENTER_PAGE_OUTBOUND', 1),
        fn('f32', 'f3', '禁呼名单', 'ITXINFEI_CALLCENTER_PAGE_DNC', 2),
        fn('f33', 'f3', '日程管理', 'ITXINFEI_CALLCENTER_PAGE_SCHEDULE', 3),
        fn('f34', 'f3', '站内通知', 'ITXINFEI_CALLCENTER_PAGE_NOTIFY', 4),
        fn('f35', 'f3', '工单', 'ITXINFEI_CALLCENTER_PAGE_TICKET', 5),
      ],
      f4: [
        fn('f41', 'f4', '通话记录', 'ITXINFEI_CALLCENTER_PAGE_CDR', 1),
        fn('f42', 'f4', '通话报表', 'ITXINFEI_CALLCENTER_PAGE_CDR_REPORT', 2),
        fn('f43', 'f4', '服务水平报表', 'ITXINFEI_CALLCENTER_PAGE_SLA', 3),
        fn('f44', 'f4', '坐席工时', 'ITXINFEI_CALLCENTER_PAGE_WORKTIME', 4),
        fn('f45', 'f4', '通话摘要', 'ITXINFEI_CALLCENTER_PAGE_SUMMARY', 5),
      ],
      f5: [
        fn('f51', 'f5', '录音质检', 'ITXINFEI_CALLCENTER_PAGE_QUALITY', 1),
        fn('f52', 'f5', '质检抽检', 'ITXINFEI_CALLCENTER_PAGE_QUALITY_SAMPLE', 2),
        fn('f53', 'f5', '服务评价', 'ITXINFEI_CALLCENTER_PAGE_EVAL', 3),
        fn('f54', 'f5', '客户档案', 'ITXINFEI_CALLCENTER_PAGE_CUSTOMER', 4),
      ],
      f6: [
        fn('f61', 'f6', '流程管理', 'ITXINFEI_CALLCENTER_PAGE_IVR_FLOW', 1),
        fn('f62', 'f6', '智能体技能', 'ITXINFEI_CALLCENTER_PAGE_AGENT_SKILL', 2),
        fn('f63', 'f6', '智能体变量', 'ITXINFEI_CALLCENTER_PAGE_AGENT_VARIABLE', 3),
        fn('f64', 'f6', '用户画像', 'ITXINFEI_CALLCENTER_PAGE_AGENT_PROFILE', 4),
      ],
      f7: [
        fn('f71', 'f7', '智能体管理', 'ITXINFEI_CALLCENTER_PAGE_AGENT', 1),
        fn('f72', 'f7', '模型配置', 'ITXINFEI_CALLCENTER_PAGE_MODEL', 2),
        fn('f73', 'f7', '知识库', 'ITXINFEI_CALLCENTER_PAGE_KNOWLEDGE', 3),
        fn('f74', 'f7', 'AI 提示词', 'ITXINFEI_CALLCENTER_PAGE_PROMPT', 4),
      ],
      f8: [
        fn('f81', 'f8', '用户管理', 'SYSTEM_USER', 1),
        fn('f82', 'f8', '角色管理', 'SYSTEM_ROLE', 2),
        fn('f83', 'f8', '组织机构', 'SYSTEM_ORG', 3),
        fn('f84', 'f8', '菜单权限', 'SYSTEM_FUNCTION', 4),
      ],
      f9: [
        fn('f91', 'f9', '字典管理', 'SYSTEM_DICT', 1),
        fn('f92', 'f9', '系统参数', 'SYSTEM_PARAMS', 2),
        fn('f93', 'f9', '监控设置', 'SYSTEM_MONITOR_CONFIG', 3),
        fn('f94', 'f9', '操作日志', 'OPERATE_LOG', 4),
        fn('f95', 'f9', '事件订阅', 'SYSTEM_EVENT_SUBSCRIBE', 5),
      ],
    }
    const parentId = String(query.parentId_eq ?? '')
    return ok(parentId ? children[parentId] ?? [] : roots)
  }
  if (path === '/core/function/queryUrlIdByRole' && m === 'get') {
    return ok(['f0', 'f1', 'f2', 'f3', 'f4', 'f5', 'f6', 'f7', 'f8', 'f9'])
  }
  if (path.startsWith('/core/role/topMenuId/') && m === 'get') {
    return ok(['m0', 'm1', 'm2', 'm3', 'm4', 'm5', 'm6', 'm7', 'm8', 'm9'])
  }
  if (path === '/core/role/listTree' && m === 'get') {
    return ok([
      { id: 'r1', name: '超级管理员', alias: 'admin', isSysRole: 1, sort: 0, remark: '内置角色，不可删改', hasChildren: false },
      { id: 'r2', name: '坐席主管', alias: 'seat-leader', sort: 1, remark: '带班组与质检管理', hasChildren: true, children: [
        { id: 'r21', parentId: 'r2', name: '班组长', sort: 1, hasChildren: false },
        { id: 'r22', parentId: 'r2', name: '质检员', sort: 2, hasChildren: false },
      ]},
      { id: 'r3', name: '坐席', alias: 'seat', sort: 2, remark: '一线接听与外呼', hasChildren: false },
    ])
  }
  if (path === '/core/role/tree' && m === 'get') {
    return ok([
      { id: 'r1', name: '超级管理员' },
      { id: 'r2', name: '坐席主管', children: [
        { id: 'r21', parentId: 'r2', name: '班组长' },
        { id: 'r22', parentId: 'r2', name: '质检员' },
      ]},
      { id: 'r3', name: '坐席' },
    ])
  }
  if (path === '/core/org/tree' && m === 'get') {
    return ok([
      { id: 'o1', name: '心飞呼叫科技有限公司', children: [
        { id: 'o11', parentId: 'o1', name: '坐席中心' },
        { id: 'o12', parentId: 'o1', name: '质检组' },
      ]},
    ])
  }
  if (path === '/core/org/listLazy' && m === 'get') {
    return ok([
      { id: 'o1', parentId: 0, code: 'ITXINFEI', name: '心飞呼叫科技有限公司', ancestorId: '0', type: 1, sort: 1, headName: '王演示', hasChildren: true },
    ])
  }
  if (path === '/core/org/listLazyByParent' && m === 'get') {
    const all = [
      { id: 'o11', parentId: 'o1', code: 'ITXINFEI-SEAT', name: '坐席中心', ancestorId: '0,o1', type: 2, sort: 1, headName: '李体验' },
      { id: 'o12', parentId: 'o1', code: 'ITXINFEI-QA', name: '质检组', ancestorId: '0,o1', type: 2, sort: 2, headName: '张接听' },
    ]
    return ok(all.filter((row) => row.parentId === String(query.parentId_eq ?? '')))
  }
  if (path === '/core/dict/dictTypeTree' && m === 'get') {
    return ok([
      { id: 'dt1', dictTypeName: '禁呼来源', dictTypeCode: 'dnc_source', note: '黑名单号码的来源口径', delEnabled: true, isTree: false, sortNum: 1, hasChildren: true, children: [
        { id: 'di1', parentId: 'dt1', dictTypeName: '人工录入', dictTypeCode: 'dnc_manual', delEnabled: true, isTree: false, sortNum: 1 },
      ]},
      { id: 'dt2', dictTypeName: '挂断原因', dictTypeCode: 'hangup_reason', note: '通话结束原因的归类', delEnabled: true, isTree: false, sortNum: 2, hasChildren: true, children: [
        { id: 'di2', parentId: 'dt2', dictTypeName: '客户挂断', dictTypeCode: 'hangup_customer', delEnabled: true, isTree: false, sortNum: 1 },
      ]},
      { id: 'dt3', dictTypeName: '语言种类', dictTypeCode: 'YYZL', note: '后端 @Dict 回填用的语言字典', delEnabled: true, isTree: false, sortNum: 3, hasChildren: false },
    ])
  }
  if (path === '/core/dict/listByType' && m === 'get') {
    return ok(pageOf(DICT_ITEMS[String(query.dictTypeCode_eq ?? '')] ?? [], query))
  }
  // 模型表单下拉专用接口（dictRequest 未导出，靠 demoBoot 覆盖 axios.create 才走到这里）；
  // 命中后页面优先用字典、取不到回落 apis/model.ts 的前端常量
  if (path === '/core/dict/getDictListByType' && m === 'get') {
    return ok(DICT_ITEMS[String(query.dictTypeCode_eq ?? '')] ?? [])
  }
  if (path.startsWith('/core/dict/getDictType/') && m === 'get') {
    const id = path.split('/').pop() ?? ''
    const known: Record<string, Record<string, unknown>> = {
      dt1: { id, dictTypeName: '禁呼来源', dictTypeCode: 'dnc_source', note: '黑名单号码的来源口径', delEnabled: true, isTree: false, sortNum: 1 },
      dt2: { id, dictTypeName: '挂断原因', dictTypeCode: 'hangup_reason', note: '通话结束原因的归类', delEnabled: true, isTree: false, sortNum: 2 },
      dt3: { id, dictTypeName: '语言种类', dictTypeCode: 'YYZL', note: '后端 @Dict 回填用的语言字典', delEnabled: true, isTree: false, sortNum: 3 },
    }
    return ok(known[id] ?? { id, dictTypeName: '未命名字典', dictTypeCode: 'demo_dict', delEnabled: true, isTree: false, sortNum: 9 })
  }
  if (path.startsWith('/core/dict/getDict/') && m === 'get') {
    const id = path.split('/').pop() ?? ''
    return ok({ id, dictTypeCode: 'dnc_source', code: 'manual', name: '人工录入', locale: 'zh-CN', sortNum: 1 })
  }
  if (path === '/trunk/list' && m === 'get') {
    return ok([
      { id: 't301', name: '移动CMCC-Trunk-01', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560001', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 30, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 移动中继' },
      { id: 't302', name: '联通CUCC-Trunk-02', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560002', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 20, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 联通中继' },
      { id: 't303', name: '电信CTCC-Trunk-03', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560003', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 20, waitAnswerSeconds: 30, enabled: false, description: '演示线路 · 已停用' },
    ])
  }
  if ((path === '/core/user/list' || path === '/core/user/listByRole') && m === 'get') {
    return ok(pageOf(
      [
        { id: '2001', loginId: 'admin', nickName: '王演示', userName: '管理员', orgName: '心飞呼叫科技有限公司' },
        { id: '2002', loginId: 'seat8001', nickName: '王演示', userName: '坐席8001', orgName: '心飞呼叫科技有限公司' },
      ],
      query
    ))
  }

  // ---------- 坐席管理 ----------
  if (path === '/seat' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = String(Date.now())
    S().seats.push({ id, seatNo: String(b.seatNo ?? ''), name: String(b.name ?? ''), extension: String(b.extension ?? ''), seatType: Number(b.seatType ?? 1), status: 0, registered: false, enabled: true, queues: [], todayCalls: 0, todayAnswered: 0, todayTalkSeconds: 0 })
    commitNow()
    return ok(true)
  }
  if (path === '/seat' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const seat = S().seats.find((s) => s.id === String(b.id))
    if (seat) Object.assign(seat, { seatNo: String(b.seatNo ?? seat.seatNo), name: String(b.name ?? seat.name), seatType: Number(b.seatType ?? seat.seatType), enabled: b.enabled !== false })
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/seat/') && m === 'delete') {
    S().seats = S().seats.filter((s) => s.id !== path.split('/')[2])
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/seat/') && path.endsWith('/status')) {
    const seat = S().seats.find((s) => s.id === path.split('/')[2])
    if (seat) seat.status = Number(query.status ?? seat.status)
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/seat/') && (path.endsWith('/extension') || path.endsWith('/bind-extension') || path.endsWith('/reset-password'))) {
    return ok({ extension: '8009', username: '8009', password: 'demo123456', transport: 'UDP' })
  }
  if (path.startsWith('/seat/') && path.endsWith('/unbind-user')) return ok(true)

  // ---------- 坐席工作台 ----------
  if (path === '/seat/workbench/board' && m === 'get') {
    const summary = {
      total: S().seats.length,
      online: S().seats.filter((s) => s.status !== 0).length,
      devicesOnline: S().seats.filter((s) => s.registered).length,
      idle: S().seats.filter((s) => s.status === 1).length,
      busy: S().seats.filter((s) => s.status === 2).length,
      rest: S().seats.filter((s) => s.status === 3).length,
      afterCall: S().seats.filter((s) => s.status === 4).length,
    }
    return ok({ summary, seats: S().seats.map(toSeat), queues: [
      { skillId: '2001', queueName: '售前咨询组', showName: '售前咨询组', members: 2, paused: 0, available: 1 },
      { skillId: '2002', queueName: '售后支持组', showName: '售后支持组', members: 1, paused: 0, available: 0 },
    ] })
  }
  if (path.startsWith('/seat/workbench/') && m === 'post') {
    const seat = S().seats.find((s) => s.id === path.split('/')[3])
    if (seat) {
      if (path.endsWith('/check-in')) seat.status = 1
      if (path.endsWith('/check-out')) seat.status = 0
      if (path.endsWith('/resume')) seat.status = 1
    }
    commitNow()
    return ok(true)
  }
  if (path === '/call-control/live' && m === 'get') {
    const seatId = query.seatId === undefined || query.seatId === '' ? '' : String(query.seatId)
    return ok(S().liveCalls.filter((c) => !seatId || String(c.seatId) === seatId))
  }
  // 点击外呼：坐席终端振铃接听后接通被叫，这里直接落到「通话中」并生成在途通话
  if (path === '/call-control/originate' && m === 'post') {
    const seat = S().seats.find((s) => s.id === String(query.seatId))
    if (!seat) return ok(null)
    liveSeq += 1
    const call: DemoLiveCall = {
      callId: `demo-live-${liveSeq}`,
      seatId: seat.id,
      seatNo: seat.seatNo,
      seatName: seat.name,
      extension: seat.extension,
      agentEndpoint: `PJSIP/${seat.extension}`,
      device: 'udp',
      agentChannel: `PJSIP/${seat.extension}-${liveSeq}`,
      target: String(query.target ?? ''),
      status: 'ANSWERED',
      linkedId: `demo-linked-${liveSeq}`,
      held: false,
      createdAt: new Date().toISOString(),
      answeredAt: new Date().toISOString(),
    }
    S().liveCalls.push(call)
    seat.status = 2
    commitNow()
    return ok(call)
  }
  // 挂断：通话出列、坐席回空闲，页面刷新后卡片不再有挂断按钮
  if (path.startsWith('/call-control/') && path.endsWith('/hangup') && m === 'post') {
    const idx = S().liveCalls.findIndex((c) => c.callId === path.split('/')[2])
    const [call] = idx >= 0 ? S().liveCalls.splice(idx, 1) : []
    const seat = call ? S().seats.find((s) => s.id === String(call.seatId)) : undefined
    if (seat) seat.status = 1
    commitNow()
    return ok(call ?? null)
  }
  // call-control 其余写操作（保持/恢复/转接/咨询/会议）：演示环境统一回成功，不改在途状态
  if (path.startsWith('/call-control/') && m === 'post') return ok(true)
  if (path === '/screen-pop/call' && m === 'get') {
    return ok({ phone: '139-1111-2222', maskedPhone: '139****2222', customer: { name: '演示客户', level: 'VIP', history: '3 次来电，2026-11 有一次咨询套餐' }, lastCalls: S().cdr.filter((c) => c.phone.startsWith('139')).slice(0, 3).map(toCdr) })
  }
  if (path === '/customer/save-from-seat' && m === 'post') return ok(true)
  // ---------- 客户档案 / 工单 / 站内通知 ----------
  if (path === '/customer/page' && m === 'get') {
    const keyword = normalizePhone(query.keyword ?? '')
    let list = S().customers.slice()
    if (keyword) {
      list = list.filter((c) => normalizePhone(String(c.phone)).includes(keyword) || String(c.name ?? '').includes(String(query.keyword ?? '')))
    }
    return ok(pageOf(list, query))
  }
  if (path === '/ticket/page' && m === 'get') {
    let list = S().tickets.slice().sort((a, b) => String(b.createTime).localeCompare(String(a.createTime)))
    const keyword = String(query.keyword ?? '').trim()
    if (keyword) {
      list = list.filter((t) => String(t.title).includes(keyword) || String(t.ticketNo).includes(keyword) || String(t.phone ?? '').includes(keyword))
    }
    if (query.status !== undefined) list = list.filter((t) => Number(t.status) === Number(query.status))
    if (query.overdue === 'true' || query.overdue === true) {
      list = list.filter((t) => Number(t.status) !== 3 && Boolean(t.deadline) && String(t.deadline) < now())
    }
    const scope = String(query.scope ?? 'all')
    const operatorId = query.operatorId === undefined ? undefined : String(query.operatorId)
    if (scope === 'mine' && operatorId) {
      list = list.filter((t) => String(t.assignee) === operatorId || String(t.creator) === operatorId)
    }
    if (scope === 'group' && operatorId) {
      list = list.filter((t) => Number(t.status) === 1 && !t.assignee && (String(t.assigneeGroup) === operatorId || !t.assigneeGroup))
    }
    return ok(pageOf(list, query))
  }
  if (path === '/ticket/create' && m === 'post') {
    const phone = normalizePhone(query.phone)
    const operator = operatorOf(query)
    const id = Date.now()
    const day = now().slice(0, 10).replace(/-/g, '')
    const row: DemoTicket = {
      id,
      ticketNo: `TK-${day}-${String(S().tickets.length + 1).padStart(3, '0')}`,
      title: String(query.title ?? '未命名工单'),
      content: String(query.content ?? ''),
      phone,
      callId: query.callId ? String(query.callId) : undefined,
      category: query.category ? String(query.category) : undefined,
      priority: Number(query.priority ?? 2),
      status: 1,
      creator: operator,
      customerId: customerByPhone(phone)?.id,
      deadline: slaDeadline(Number(query.priority ?? 2)),
      createTime: now()
    }
    return ok(saveDemoTicket(row))
  }
  if (path === '/ticket/assign' && m === 'post') {
    const t = S().tickets.find((x) => x.id === Number(query.id))
    const operator = operatorOf(query)
    if (t) {
      t.assignee = Number(query.assignee)
      t.assigneeGroup = undefined
      t.status = 2
      pushTicketLog(t.id, 'assign', 1, 2, operator, '派单')
      pushNotify(String(query.assignee), 1, `工单 ${t.ticketNo} 派给你处理`, t.title, t.id)
    }
    return ok(Boolean(t))
  }
  if (path === '/ticket/assign-group' && m === 'post') {
    const t = S().tickets.find((x) => x.id === Number(query.id))
    const operator = operatorOf(query)
    if (t) {
      t.assigneeGroup = Number(query.groupId)
      t.assignee = undefined
      pushTicketLog(t.id, 'assign', t.status, t.status, operator, '派给处理组')
      pushNotify(operator, 2, `工单 ${t.ticketNo} 挂在组里待认领`, t.title, t.id)
    }
    return ok(Boolean(t))
  }
  if (path === '/ticket/handle' && m === 'post') {
    const t = S().tickets.find((x) => x.id === Number(query.id))
    const operator = operatorOf(query)
    if (t) {
      const from = Number(t.status)
      t.status = 2
      if (!t.assignee) t.assignee = operator
      pushTicketLog(t.id, 'handle', from, 2, operator, String(query.remark ?? ''))
      if (t.creator && String(t.creator) !== String(operator)) {
        pushNotify(t.creator, 3, `工单 ${t.ticketNo} 已被认领`, t.title, t.id)
      }
    }
    return ok(Boolean(t))
  }
  if (path === '/ticket/close' && m === 'post') {
    const t = S().tickets.find((x) => x.id === Number(query.id))
    const operator = operatorOf(query)
    if (t) {
      const from = Number(t.status)
      t.status = 3
      t.closeTime = now()
      t.closeRemark = String(query.remark ?? '')
      pushTicketLog(t.id, 'close', from, 3, operator, String(query.remark ?? ''))
      if (t.creator && String(t.creator) !== String(operator)) {
        pushNotify(t.creator, 4, `工单 ${t.ticketNo} 已关闭`, t.title, t.id)
      }
    }
    return ok(Boolean(t))
  }
  if (path === '/ticket/detail' && m === 'get') {
    const t = S().tickets.find((x) => x.id === Number(query.id))
    if (!t) return miss()
    return ok({
      ticket: t,
      logs: S().ticketLogs.filter((l) => l.ticketId === t.id),
      customer: t.customerId ? S().customers.find((c) => c.id === t.customerId) ?? null : null
    })
  }
  if (path === '/ticket/create-from-seat' && m === 'post') {
    const operator = operatorOf(query)
    const seat = S().seats.find((s) => s.id === String(query.seatId))
    const call = S().cdr.find((c) => c.talkSeconds > 0)
    const id = Date.now()
    const day = now().slice(0, 10).replace(/-/g, '')
    const row: DemoTicket = {
      id,
      ticketNo: `TK-${day}-${String(S().tickets.length + 1).padStart(3, '0')}`,
      title: String(query.title ?? '未命名工单'),
      phone: call ? String(call.phone) : '',
      callId: call ? String(call.id) : undefined,
      source: 2,
      priority: 2,
      status: 1,
      creator: operator,
      customerId: call ? customerByPhone(call.phone)?.id : undefined,
      deadline: slaDeadline(2),
      createTime: now()
    }
    void seat
    return ok(saveDemoTicket(row))
  }
  if (path === '/notify/unread-count' && m === 'get') {
    const uid = notifyUidOf(query)
    return ok(S().notifies.filter((n) => String(n.userId) === uid && Number(n.readStatus) === 0).length)
  }
  if (path === '/notify/page' && m === 'get') {
    const uid = notifyUidOf(query)
    let list = S().notifies.filter((n) => String(n.userId) === uid)
    if (query.readStatus !== undefined) list = list.filter((n) => Number(n.readStatus) === Number(query.readStatus))
    return ok(pageOf(list, query))
  }
  const notifyReadMatch = /^\/notify\/read\/([^/]+)$/.exec(path)
  if (notifyReadMatch && m === 'post') {
    const uid = notifyUidOf(query)
    const row = S().notifies.find((n) => n.id === decodeURIComponent(notifyReadMatch[1]) && String(n.userId) === uid)
    if (row) {
      row.readStatus = 1
      row.readTime = now()
    }
    commitNow()
    return ok(Boolean(row))
  }
  if (path === '/notify/read-all' && m === 'post') {
    const uid = notifyUidOf(query)
    let affected = 0
    for (const n of S().notifies) {
      if (String(n.userId) === uid && Number(n.readStatus) === 0) {
        n.readStatus = 1
        n.readTime = now()
        affected += 1
      }
    }
    commitNow()
    return ok(affected)
  }

  // ---------- 外呼任务 ----------
  if (path === '/outbound/page' && m === 'get') {
    let list = S().outbound
    if (query.status !== undefined) list = list.filter((t) => t.status === Number(query.status))
    return ok(pageOf(list, query))
  }
  if (path.startsWith('/outbound/') && m === 'get' && path.endsWith('/stats')) {
    const t = S().outbound.find((x) => x.id === path.split('/')[2])
    if (!t) return miss()
    // 预测字段为演示口径：与调度器 PacingPlanner 同公式的样例值（target=30/路·时、均长 95s、间隔 5s、接通率 0.68 → 约 2 路）
    return ok({
      taskId: t.id,
      total: t.totalCallNum,
      wait: t.waitCallNum,
      played: t.playedCallNum,
      playing: t.playingCallNum,
      pacingEnabled: true,
      sampleSize: 12,
      answerRate: 0.68,
      avgTalkSeconds: 95,
      plannedConcurrency: 2,
      robotNum: 6
    })
  }
  if (path.startsWith('/outbound/') && m === 'get' && path.split('/').length === 3) {
    const t = S().outbound.find((x) => x.id === path.split('/')[2])
    return ok(t ?? miss())
  }
  if (path === '/outbound' && m === 'post') {
    S().outbound.unshift({ id: String(Date.now()), name: String((body as Record<string, unknown>)?.name ?? '新任务'), status: 0, totalCallNum: 0, waitCallNum: 0, playedCallNum: 0, playingCallNum: 0, createTime: now() })
    commitNow()
    return ok(true)
  }
  if (path === '/outbound' && m === 'put') {
    const b = body as Record<string, unknown>
    const t = S().outbound.find((x) => x.id === String(b.id))
    if (t) t.name = String(b.name ?? t.name)
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/outbound/') && m === 'delete') {
    S().outbound = S().outbound.filter((t) => t.id !== path.split('/')[2])
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/outbound/') && m === 'post' && path.endsWith('/start')) {
    const t = S().outbound.find((x) => x.id === path.split('/')[2])
    if (t) { t.status = 1; t.waitCallNum = 10; t.playingCallNum = 2 }
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/outbound/') && m === 'post' && path.endsWith('/pause')) {
    const t = S().outbound.find((x) => x.id === path.split('/')[2])
    if (t) { t.status = 0; t.playingCallNum = 0 }
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/outbound/') && m === 'post' && path.endsWith('/finish')) {
    const t = S().outbound.find((x) => x.id === path.split('/')[2])
    if (t) t.status = 2
    commitNow()
    return ok(true)
  }
  if (path === '/outbound/route/list' && m === 'get') {
    return ok([{ id: 'r1', routeCode: 'RT-001', routeName: '默认路由-先技能组后人工' }, { id: 'r2', routeCode: 'RT-002', routeName: '夜间路由-值班组' }])
  }
  if (path === '/outbound/trunk/list' && m === 'get') {
    return ok([{ id: 't301', name: '移动CMCC-Trunk-01', lineNumber: '022-58560001', trunkType: 1, enabled: true }, { id: 't302', name: '联通CUCC-Trunk-02', lineNumber: '022-58560002', trunkType: 1, enabled: true }])
  }
  // 预约回拨：同任务同号码已有未拨打记录时只改约时间，否则新增一条待拨打（与后端 addCallbackPhone 同口径）
  const callbackMatch = /^\/outbound\/([^/]+)\/phones\/callback$/.exec(path)
  if (callbackMatch && m === 'post') {
    const taskId = callbackMatch[1]
    const phone = normalizePhone(query.phone)
    const when = String(query.nextCallTime ?? '')
    if (!phone || !when) return ok(false)
    const exist = S().outboundPhones.find((p) => p.taskId === taskId && normalizePhone(p.phone) === phone && p.status === 0)
    if (exist) exist.nextCallTime = when
    else S().outboundPhones.push({ id: 'P' + Date.now(), taskId, phone, status: 0, callResult: null, callTime: '', count: 0, nextCallTime: when })
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/outbound/') && path.includes('/phones') && m === 'get') {
    const taskId = path.split('/')[2]
    let list = S().outboundPhones.filter((p) => p.taskId === taskId)
    if (query.phone !== undefined) {
      const keyword = normalizePhone(query.phone)
      if (keyword) list = list.filter((p) => normalizePhone(p.phone).includes(keyword))
    }
    if (query.status !== undefined) list = list.filter((p) => p.status === Number(query.status))
    if (query.callResult !== undefined) list = list.filter((p) => p.callResult === Number(query.callResult))
    return ok(pageOf(list, query))
  }
  // 号码导入：按后端同口径解析（空白/逗号/分号切分 + 剥 86 + 5-11 位数字），
  // 命中启用禁呼名单的剔除；演示固定按「任务开启去重」处理，新号码真实入池可见。
  if (path.startsWith('/outbound/') && path.includes('/phones') && m === 'post') {
    const taskId = path.split('/')[2]
    const raw = String(query.phones ?? '')
    const parsed = [...new Set(raw.split(/[\s,;]+/).map(normalizePhone).filter((p) => /^\d{5,11}$/.test(p)))]
    const exists = new Set(S().outboundPhones.filter((p) => p.taskId === taskId).map((p) => normalizePhone(p.phone)))
    const duplicateSkipped = parsed.filter((p) => exists.has(p)).length
    let kept = parsed.filter((p) => !exists.has(p))
    const blocked = S().dncs.filter((d) => d.enabled).map((d) => d.phone)
    const dncBlocked = kept.filter((p) => blocked.includes(p)).length
    kept = kept.filter((p) => !blocked.includes(p))
    for (const phone of kept) {
      S().outboundPhones.push({ id: 'P' + Date.now() + Math.random().toString(36).slice(2, 6), taskId, phone, status: 0, callResult: null, callTime: '', count: 0 })
    }
    commitNow()
    return ok({ imported: kept.length, dncBlocked, duplicateSkipped })
  }
  const phoneDelete = /^\/outbound\/([^/]+)\/phones\/([^/]+)$/.exec(path)
  if (phoneDelete && m === 'delete') {
    S().outboundPhones = S().outboundPhones.filter((p) => !(p.taskId === phoneDelete[1] && p.id === phoneDelete[2]))
    return ok(true)
  }
  if (path.startsWith('/outbound/') && path.split('/').pop() !== 'phones' && m === 'delete') return ok(true)

  // ---------- 语音文件（技能组的排队提示音/转坐席提示音、IVR 放音都从这里选） ----------
  const DEMO_VOICE_FILES = [
    { id: '3001', name: '排队提示-欢迎来电', fileId: 'v3001', duration: 3200, format: 'wav', purpose: 1, enabled: true },
    { id: '3002', name: '排队提示-请稍候', fileId: 'v3002', duration: 2100, format: 'wav', purpose: 1, enabled: true },
    { id: '3003', name: '转坐席-正在为您转接', fileId: 'v3003', duration: 1800, format: 'wav', purpose: 2, enabled: true },
    { id: '3004', name: 'IVR-欢迎词', fileId: 'v3004', duration: 5200, format: 'wav', purpose: 3, enabled: true },
    { id: '3005', name: '停用示例-不再参与选择', fileId: 'v3005', duration: 900, format: 'mp3', purpose: 1, enabled: false }
  ]
  if (path === '/voice/list' && m === 'get') {
    const purpose = Number(query.purpose)
    return ok(Number.isNaN(purpose)
      ? DEMO_VOICE_FILES.filter((v) => v.enabled)
      : DEMO_VOICE_FILES.filter((v) => v.enabled && v.purpose === purpose))
  }
  if (path === '/voice/page' && m === 'get') {
    const purpose = Number(query.purpose)
    return ok(pageOf(
      Number.isNaN(purpose)
        ? DEMO_VOICE_FILES.filter((v) => v.enabled)
        : DEMO_VOICE_FILES.filter((v) => v.enabled && v.purpose === purpose),
      query
    ))
  }

  // ---------- 技能组 / 线路 / 号码 / DID / 路由 / IVR（只读统计） ----------
  if (path === '/skill/page' && m === 'get') {
    return ok(pageOf([
      { id: '2001', name: '售前咨询组', members: 2, maxWait: 3, strategy: ' longest-wait' },
      { id: '2002', name: '售后支持组', members: 1, maxWait: 5, strategy: 'round-robin' },
    ], query))
  }
  if (path === '/skill/list' && m === 'get') {
    return ok([{ id: '2001', name: '售前咨询组' }, { id: '2002', name: '售后支持组' }, { id: '2003', name: '回访组' }])
  }
  if (path === '/skill/2001/seats' && m === 'get') {
    return ok(S().seats.filter((s) => s.queues.includes('售前咨询组')).map((s) => ({ id: s.id, name: s.name })))
  }
  if (path.startsWith('/skill/') && m === 'post' && path.endsWith('/seats')) return ok(true)
  if (path.startsWith('/skill/') && m === 'delete') return ok(true)
  if (path === '/trunk/page' && m === 'get') {
    return ok(pageOf([
      { id: 't301', name: '移动CMCC-Trunk-01', lineNumber: '022-58560001', trunkType: 1, enabled: true, status: 1, maxChannels: 30, currentChannels: 18 },
      { id: 't302', name: '联通CUCC-Trunk-02', lineNumber: '022-58560002', trunkType: 1, enabled: true, status: 1, maxChannels: 20, currentChannels: 7 },
      { id: 't303', name: '电信CTCC-Trunk-03', lineNumber: '022-58560003', trunkType: 1, enabled: false, status: 0, maxChannels: 20, currentChannels: 0 },
    ], query))
  }
  if (path === '/number/page' && m === 'get') {
    return ok(pageOf([
      { id: 'n001', number: '022-58561234', displayNumber: '58561234', type: 1, trunkId: 't301', enabled: true },
      { id: 'n002', number: '022-58567890', displayNumber: '58567890', type: 1, trunkId: 't302', enabled: true },
    ], query))
  }
  if (path === '/did/page' && m === 'get') {
    return ok(pageOf([
      { id: 'd001', did: '02258561234', area: '天津', carrier: '移动', direction: 'inbound', enabled: true },
      { id: 'd002', did: '02258567890', area: '天津', carrier: '联通', direction: 'outbound', enabled: true },
    ], query))
  }
  if (path === '/route/page' && m === 'get') {
    return ok(pageOf([
      { id: 'r1', name: '默认路由-先技能组后人工', code: 'RT-001', priority: 1, enabled: true },
      { id: 'r2', name: '夜间路由-值班组', code: 'RT-002', priority: 2, enabled: true },
    ], query))
  }
  if (path === '/ivr-flow/page' && m === 'get') {
    return ok(pageOf([
      { id: 'f1', name: '会员咨询流程', version: 3, status: 1, updatedAt: '2026-11-28 14:20:00' },
      { id: 'f2', name: '售后报修流程', version: 2, status: 1, updatedAt: '2026-11-25 09:10:00' },
    ], query))
  }

  // ---------- 线路供应商 ----------
  if (path === '/line-provider/catalog' && m === 'get') {
    return ok({ activeProvider: 'cmcc', testMode: true, providers: LINE_PROVIDERS })
  }
  if (path === '/line-provider/status' && m === 'get') {
    const provider = String(query.provider ?? 'cmcc')
    const found = LINE_PROVIDERS.find((item) => item.code === provider)
    return ok({
      provider,
      providerName: found?.name ?? provider,
      configured: found?.implemented === true,
      healthy: found?.implemented !== false,
      message: found?.implemented === false ? '该供应商尚未装配适配器' : '连接正常（演示）',
      checkedAt: now(),
      latencyMs: 38,
      details: { testMode: found?.testMode ?? true }
    })
  }
  if (path === '/line-provider/test' && m === 'post') {
    const provider = String(query.provider ?? 'cmcc')
    const mode = String(query.mode ?? 'connectivity')
    return ok({
      provider,
      mode,
      success: true,
      simulated: true,
      latencyMs: 42,
      message: `${mode} 测试通过（模拟）`,
      details: {}
    })
  }
  if ((path === '/line-provider/provision' || path === '/line-provider/deprovision') && m === 'post') {
    const isCreate = path === '/line-provider/provision'
    return ok({
      provider: String(query.provider ?? 'cmcc'),
      success: true,
      simulated: true,
      providerRef: `DEMO-REF-${String(Date.now()).slice(-6)}`,
      endpoint: 'sip://demo.invalid:5060',
      dids: ['022-58560001'],
      message: isCreate ? '开通请求已提交（干跑，无真实副作用）' : '回收请求已提交（干跑，无真实副作用）',
      details: {}
    })
  }
  if (path === '/line-provider/numbers' && m === 'get') {
    const provider = String(query.provider ?? '').trim()
    let list = S().lineNumbers.slice()
    if (provider) list = list.filter((row) => row.provider === provider)
    return ok(list.map((row) => ({ ...row, simulated: true })))
  }
  if (path === '/line-provider/numbers/reserve' && m === 'post') {
    const number = String(query.number ?? '')
    const row = S().lineNumbers.find((item) => item.number === number)
    if (row) row.status = 'reserved'
    commitNow()
    return ok({
      provider: String(query.provider ?? ''),
      number,
      success: true,
      simulated: true,
      message: '预留成功（干跑，无真实费用）',
      details: {}
    })
  }
  if (path === '/line-provider/numbers/release' && m === 'post') {
    const number = String(query.number ?? '')
    const row = S().lineNumbers.find((item) => item.number === number)
    if (row) row.status = 'released'
    commitNow()
    return ok({
      provider: String(query.provider ?? ''),
      number,
      success: true,
      simulated: true,
      message: '释放成功（干跑）',
      details: {}
    })
  }
  if (path === '/line-provider/usage' && m === 'post') {
    return ok({
      provider: String(query.provider ?? 'cmcc'),
      success: true,
      simulated: true,
      totalCalls: 128,
      connectedCalls: 96,
      totalDurationSeconds: 7540,
      totalFeeFen: 9230,
      currency: 'CNY',
      message: '按近 7 天汇总（模拟）',
      details: {}
    })
  }

  // ---------- 大模型与音色 ----------
  if (path === '/model/page' && m === 'get') {
    let list = S().models.slice()
    const name = String(query.name ?? '').trim()
    if (name) list = list.filter((row) => row.name.includes(name))
    const provider = String(query.provider ?? '').trim()
    if (provider) list = list.filter((row) => row.provider === provider)
    const protocol = String(query.protocol ?? '').trim()
    if (protocol) list = list.filter((row) => row.protocol === protocol)
    list.sort((a, b) => String(b.createTime).localeCompare(String(a.createTime)))
    return ok(pageOf(
      list.map((row) => ({ ...row, createUserName: 'admin' })),
      query
    ))
  }
  if (path === '/model' && m === 'post') {
    const numOrNull = (value: unknown) => (value === undefined || value === null || value === '' ? null : Number(value))
    S().models.push({
      id: nextId('mm'),
      name: String(query.name ?? ''),
      provider: String(query.provider ?? ''),
      protocol: String(query.protocol ?? 'openai-realtime'),
      type: Number(query.type ?? 4),
      model: String(query.model ?? ''),
      url: String(query.url ?? ''),
      maxCallSeconds: numOrNull(query.maxCallSeconds),
      maxDailySeconds: numOrNull(query.maxDailySeconds),
      promptPricePer1k: numOrNull(query.promptPricePer1k),
      completionPricePer1k: numOrNull(query.completionPricePer1k),
      createTime: now()
    })
    commitNow()
    return ok(true)
  }
  if (path === '/model' && m === 'put') {
    const id = String(query.id ?? '')
    const row = S().models.find((item) => item.id === id)
    if (!row) return miss()
    const numOrNull = (value: unknown) => (value === undefined || value === null || value === '' ? null : Number(value))
    Object.assign(row, {
      name: String(query.name ?? row.name),
      provider: String(query.provider ?? row.provider),
      protocol: String(query.protocol ?? row.protocol),
      type: query.type === undefined ? row.type : Number(query.type),
      model: String(query.model ?? row.model),
      url: String(query.url ?? row.url),
      maxCallSeconds: numOrNull(query.maxCallSeconds ?? row.maxCallSeconds),
      maxDailySeconds: numOrNull(query.maxDailySeconds ?? row.maxDailySeconds),
      promptPricePer1k: numOrNull(query.promptPricePer1k ?? row.promptPricePer1k),
      completionPricePer1k: numOrNull(query.completionPricePer1k ?? row.completionPricePer1k)
    })
    commitNow()
    return ok(true)
  }
  if (path.startsWith('/model/voice')) {
    if (path === '/model/voice/page' && m === 'get') {
      let list = S().voices.slice()
      const modelId = String(query.modelId ?? '').trim()
      if (modelId) list = list.filter((row) => row.modelId === modelId)
      const name = String(query.name ?? '').trim()
      if (name) list = list.filter((row) => row.name.includes(name))
      const createType = String(query.createType ?? '').trim()
      if (createType) list = list.filter((row) => Number(row.createType) === Number(createType))
      return ok(pageOf(list, query))
    }
    if (path === '/model/voice' && m === 'post') {
      S().voices.push({
        id: nextId('vv'),
        name: String(query.name ?? ''),
        description: String(query.description ?? ''),
        modelId: String(query.modelId ?? ''),
        voiceFile: String(query.voiceFile ?? ''),
        voiceId: String(query.voiceId ?? ''),
        createType: Number(query.createType ?? 0),
        createTime: now()
      })
      commitNow()
      return ok(true)
    }
    if (path === '/model/voice' && m === 'put') {
      const id = String(query.id ?? '')
      const row = S().voices.find((item) => item.id === id)
      if (!row) return miss()
      Object.assign(row, {
        name: String(query.name ?? row.name),
        description: String(query.description ?? row.description),
        modelId: String(query.modelId ?? row.modelId),
        voiceFile: String(query.voiceFile ?? row.voiceFile),
        voiceId: String(query.voiceId ?? row.voiceId),
        createType: query.createType === undefined ? row.createType : Number(query.createType)
      })
      commitNow()
      return ok(true)
    }
    const voiceIdMatch = /^\/model\/voice\/([^/]+)$/.exec(path)
    if (voiceIdMatch && m === 'get') {
      const row = S().voices.find((item) => item.id === voiceIdMatch[1])
      return row ? ok(row) : miss()
    }
    if (voiceIdMatch && m === 'delete') {
      S().voices = S().voices.filter((item) => item.id !== voiceIdMatch[1])
      commitNow()
      return ok(true)
    }
    return miss()
  }
  const modelProbe = /^\/model\/([^/]+)\/(probe|verify)$/.exec(path)
  if (modelProbe && m === 'post') {
    const row = S().models.find((item) => item.id === modelProbe[1])
    if (!row) return miss()
    if (modelProbe[2] === 'probe') {
      return ok({
        id: row.id,
        name: row.name,
        url: row.url,
        host: row.url.replace(/^https?:\/\//, '').split('/')[0],
        port: 443,
        reachable: true,
        dnsMillis: 21,
        connectMillis: 33,
        message: '连通性正常（演示）',
        checkedAt: now()
      })
    }
    return ok({
      id: row.id,
      name: row.name,
      provider: row.provider,
      protocol: row.protocol,
      model: row.model,
      url: row.url,
      steps: [
        { code: 'dns', title: '域名解析', ok: true, millis: 21 },
        { code: 'tcp', title: 'TCP 建连', ok: true, millis: 33 },
        { code: 'auth', title: 'Key 鉴权', ok: true, millis: 88 },
        { code: 'model', title: '模型名校验', ok: true, millis: 120 }
      ],
      conclusion: '接入检测通过（演示）',
      healthy: true,
      advice: '可绑定智能体使用',
      checkedAt: now()
    })
  }
  const modelIdMatch = /^\/model\/([^/]+)$/.exec(path)
  if (modelIdMatch && m !== 'post' && m !== 'put') {
    const row = S().models.find((item) => item.id === modelIdMatch[1])
    if (!row) return miss()
    if (m === 'get') return ok({ ...row, apiKeyMask: 'sk-****（演示密钥）', createUserName: 'admin' })
    if (m === 'delete') {
      S().models = S().models.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }

  // ---------- 智能体与智能体技能 ----------
  if (path === '/agent/page' && m === 'get') {
    let list = DEMO_AGENTS.slice()
    const name = String(query.name ?? '').trim()
    if (name) list = list.filter((row) => row.name.includes(name))
    return ok(pageOf(list, query))
  }
  if (path === '/agent-skill/page' && m === 'get') {
    let list = S().skills.slice()
    const agentId = String(query.agentId ?? '').trim()
    if (agentId) list = list.filter((row) => row.agentId === agentId)
    const skillName = String(query.skillName ?? '').trim()
    if (skillName) list = list.filter((row) => row.skillName.includes(skillName))
    const skillType = String(query.skillType ?? '').trim()
    if (skillType) list = list.filter((row) => row.skillType === skillType)
    const hookPoint = String(query.hookPoint ?? '').trim()
    if (hookPoint) list = list.filter((row) => row.hookPoint === hookPoint)
    if (query.enabled !== undefined) {
      const enabled = String(query.enabled) !== 'false'
      list = list.filter((row) => row.enabled === enabled)
    }
    list.sort((a, b) => Number(a.orderNo ?? 0) - Number(b.orderNo ?? 0))
    return ok(pageOf(list, query))
  }
  if (path === '/agent-skill' && m === 'post') {
    S().skills.push({
      id: nextId('sk'),
      agentId: String(query.agentId ?? ''),
      skillName: String(query.skillName ?? ''),
      skillCode: String(query.skillCode ?? ''),
      description: String(query.description ?? ''),
      skillType: String(query.skillType ?? 'INTERCEPTOR') as DemoSkillRow['skillType'],
      hookPoint: query.hookPoint ? String(query.hookPoint) : undefined,
      actionType: query.actionType ? String(query.actionType) : undefined,
      orderNo: Number(query.orderNo ?? 0),
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false',
      createTime: now(),
      conditionJson: query.conditionJson ?? null,
      actionJson: query.actionJson ?? null
    })
    commitNow()
    return ok(true)
  }
  if (path === '/agent-skill' && m === 'put') {
    const id = String(query.id ?? '')
    const row = S().skills.find((item) => item.id === id)
    if (!row) return miss()
    Object.assign(row, {
      agentId: String(query.agentId ?? row.agentId),
      skillName: String(query.skillName ?? row.skillName),
      skillCode: String(query.skillCode ?? row.skillCode ?? ''),
      description: String(query.description ?? row.description ?? ''),
      skillType: String(query.skillType ?? row.skillType) as DemoSkillRow['skillType'],
      hookPoint: query.hookPoint === undefined ? row.hookPoint : String(query.hookPoint),
      actionType: query.actionType === undefined ? row.actionType : String(query.actionType),
      orderNo: query.orderNo === undefined ? row.orderNo : Number(query.orderNo),
      enabled: query.enabled === undefined ? row.enabled : String(query.enabled) !== 'false',
      conditionJson: query.conditionJson ?? row.conditionJson,
      actionJson: query.actionJson ?? row.actionJson
    })
    commitNow()
    return ok(true)
  }
  const skillIdMatch = /^\/agent-skill\/([^/]+)$/.exec(path)
  if (skillIdMatch && m === 'get') {
    const row = S().skills.find((item) => item.id === skillIdMatch[1])
    return row ? ok(row) : miss()
  }
  if (skillIdMatch && m === 'delete') {
    S().skills = S().skills.filter((item) => item.id !== skillIdMatch[1])
    commitNow()
    return ok(true)
  }
  const skillActionMatch = /^\/agent-skill\/([^/]+)\/(enabled|simulate)$/.exec(path)
  if (skillActionMatch && m === 'post') {
    const row = S().skills.find((item) => item.id === skillActionMatch[1])
    if (!row) return miss()
    if (skillActionMatch[2] === 'enabled') {
      row.enabled = String(query.enabled) !== 'false'
      commitNow()
      return ok(true)
    }
    return ok({
      id: row.id,
      skillName: row.skillName,
      skillType: row.skillType,
      hookPoint: row.hookPoint,
      actionType: row.actionType,
      enabled: row.enabled,
      matched: true,
      ruleSummary: ['命中关键词「退款」', `动作：${row.actionType ?? '未配置'}`],
      note: '仅评估触发条件，不执行动作（演示）'
    })
  }

  // ---------- 号码池与计费（M3 批 3 收尾新增页面对应演示数据） ----------
  if (path === '/number-pool/list' && m === 'get') {
    return ok([
      { id: 'p501', name: '主叫显号池（演示）', type: 1, description: '外呼时按权重轮换的主叫号码', enabled: true },
      { id: 'p502', name: '被叫显号池（演示）', type: 2, description: '呼入时对外展示的固话号码', enabled: true }
    ])
  }
  const poolNumbersMatch = /^\/number-pool\/([^/]+)\/numbers$/.exec(path)
  if (poolNumbersMatch && m === 'get') {
    const poolId = poolNumbersMatch[1]
    const rows = poolId === 'p501'
      ? [
          { numberId: 'n701', phone: '022-58560101', type: 1, area: '天津', weight: 60, enabled: true },
          { numberId: 'n702', phone: '022-58560102', type: 1, area: '天津', weight: 40, enabled: true }
        ]
      : [
          { numberId: 'n801', phone: '022-58560201', type: 2, area: '天津', weight: 100, enabled: true }
        ]
    return ok(rows)
  }
  if (path === '/billing/rate/list' && m === 'get') {
    const dimension = String(query.dimension ?? 'TRUNK')
    const all = [
      { id: 'r901', dimension: 'TRUNK', targetId: 't301', connectFeeFen: 3, perMinuteFeeFen: 12, minSeconds: 6, roundSeconds: 60, enabled: true },
      { id: 'r902', dimension: 'TRUNK', targetId: 't302', connectFeeFen: 2, perMinuteFeeFen: 10, minSeconds: 6, roundSeconds: 60, enabled: true },
      { id: 'r903', dimension: 'NUMBER', targetId: 'n701', connectFeeFen: 5, perMinuteFeeFen: 15, minSeconds: 6, roundSeconds: 60, enabled: true }
    ]
    return ok(all.filter((row) => row.dimension === dimension))
  }
  if (path === '/billing/daily/page' && m === 'get') {
    const month = String(query.month ?? '')
    const all = [
      { billDate: '2026-12-01', dimension: 'TRUNK', targetId: 't301', callCount: 214, totalSeconds: 48210, billableSeconds: 49200, amountFen: 10290, recalculatedAt: now() },
      { billDate: '2026-12-01', dimension: 'TRUNK', targetId: 't302', callCount: 166, totalSeconds: 31080, billableSeconds: 31500, amountFen: 5538, recalculatedAt: now() },
      { billDate: '2026-12-02', dimension: 'TRUNK', targetId: 't301', callCount: 198, totalSeconds: 44020, billableSeconds: 44700, amountFen: 9441, recalculatedAt: now() },
      { billDate: '2026-12-02', dimension: 'TRUNK', targetId: 't302', callCount: 141, totalSeconds: 26900, billableSeconds: 27300, amountFen: 4809, recalculatedAt: now() },
      { billDate: '2026-12-03', dimension: 'TRUNK', targetId: 't301', callCount: 173, totalSeconds: 38110, billableSeconds: 38700, amountFen: 8082, recalculatedAt: now() }
    ]
    const rows = month ? all.filter((row) => String(row.billDate).startsWith(month)) : all
    return ok(pageOf(rows, query))
  }
  if (path === '/billing/budget/overview' && m === 'get') {
    return ok({ month: '2026-12', budgetFen: 500000, spentFen: 318400, usedPercent: 63, warnPercent: 80, stopEnabled: true, status: 'OK' })
  }
  // 费率与预算的写接口：演示站不落盘，统一回成功，保证表单流程能走通
  if (path.startsWith('/billing/') && (m === 'post' || m === 'put' || m === 'delete')) return ok(true)

  return miss()
}

/** store 变更后立即落盘（演示写接口必须真改 state，参照总纲 8.3 第二条） */
function commitNow(): void {
  commit()
}

/** 全量种子：store 首次写入浏览器时用；表结构见 demo/types.ts。
 *  每行浅拷贝一份，避免页面原地改数据污染种子常量（否则「复原演示数据」会拿到脏种子） */
function seedAll(): Omit<DemoState, 'version' | 'savedAt'> {
  return {
    seats: SEED_Seats.map((r) => ({ ...r })),
    cdr: SEED_Cdr.map((r) => ({ ...r })),
    outbound: SEED_Outbound.map((r) => ({ ...r })),
    lineNumbers: SEED_LineNumbers.map((r) => ({ ...r })),
    models: SEED_Models.map((r) => ({ ...r })),
    voices: SEED_Voices.map((r) => ({ ...r })),
    skills: SEED_Skills.map((r) => ({ ...r })),
    liveCalls: [],
    customers: SEED_Customers.map((r) => ({ ...r })),
    tickets: SEED_Tickets.map((r) => ({ ...r })),
    ticketLogs: SEED_TicketLogs.map((r) => ({ ...r })),
    notifies: SEED_Notifies.map((r) => ({ ...r })),
    inspects: SEED_INSPECTS.map(withInspectTotal),
    qualitySetting: { ...SEED_QualitySetting },
    appeals: SEED_APPEALS.map((r) => ({ ...r })),
    summaries: SEED_SUMMARIES.map((r) => ({ ...r })),
    samples: SEED_Samples.map((r) => ({ ...r })),
    dncs: SEED_Dncs.map((r) => ({ ...r })),
    webhooks: SEED_Webhooks.map((r) => ({ ...r })),
    webhookLogs: SEED_WebhookLogs.map((r) => ({ ...r })),
    outboundPhones: SEED_OutboundPhones.map((r) => ({ ...r })),
    sampleReviews: []
  }
}

bootstrap(seedAll)
