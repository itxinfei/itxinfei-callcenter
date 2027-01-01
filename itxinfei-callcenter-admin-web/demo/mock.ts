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
  DemoAudit,
  DemoCustomer,
  DemoDnc,
  DemoEvalRecord,
  DemoEvalSetting,
  DemoInspect,
  DemoInterceptLog,
  DemoKnowledge,
  DemoLineNumber,
  DemoLiveCall,
  DemoModel,
  DemoMonitorParam,
  DemoMonitorSetup,
  DemoNotify,
  DemoOperateLog,
  DemoOutboundPhone,
  DemoParam,
  DemoProfile,
  DemoPrompt,
  DemoQualitySetting,
  DemoQuietPeriod,
  DemoSchedule,
  DemoSeatSchedule,
  DemoShift,
  DemoSkillRow,
  DemoTenant,
  DemoTicket,
  DemoTicketLog,
  DemoSkillGroup,
  DemoTrunk,
  DemoVariable,
  DemoVariableField,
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
  { provider: 'cmcc', number: '022-58560001', providerRef: 'CMCC-REF-0001', status: 'AVAILABLE', numberType: '固话', region: '天津', monthlyFeeFen: 2600 },
  { provider: 'cmcc', number: '022-58560002', providerRef: 'CMCC-REF-0002', status: 'RESERVED', numberType: '固话', region: '天津', monthlyFeeFen: 2600 },
  { provider: 'cucc', number: '022-58560003', providerRef: 'CUCC-REF-0003', status: 'IN_USE', numberType: '固话', region: '天津', monthlyFeeFen: 2400 },
  { provider: 'cucc', number: '022-58560004', providerRef: 'CUCC-REF-0004', status: 'RELEASED', numberType: '固话', region: '天津', monthlyFeeFen: 2400 },
  { provider: 'ctcc', number: '022-58560005', providerRef: 'CTCC-REF-0005', status: 'DISABLED', numberType: '固话', region: '天津', monthlyFeeFen: 2200 },
  { provider: 'cmcc', number: '022-58560006', providerRef: 'CMCC-REF-0006', status: 'RESERVED', numberType: '固话', region: '天津', monthlyFeeFen: 2600 }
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
    createUserName: 'admin',
    modelId: 'mm1',
    greeting: '您好，这里是心飞呼叫会员服务热线，我是小美，请问有什么可以帮您？',
    instructions: '你是会员服务坐席，先确认来电会员身份，再按知识库回答套餐与活动问题；遇到投诉转人工售后组。',
    turnDetectionThreshold: 0.5,
    silenceDurationMs: 800,
    idleTimeoutMs: 60000,
    idleHangupCount: 2,
    idleHangupText: '久未听到您的声音，这边先不打扰了，再见。',
    modelParams: { temperature: 0.7, maxTokens: 512 }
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
    createUserName: 'admin',
    modelId: 'mm3',
    greeting: '您好，心飞呼叫售后支持，我是小霆，请描述您遇到的问题。',
    instructions: '你是售后支持坐席，按故障自查知识库引导客户；无法解决时创建工单并告知处理时效。',
    turnDetectionThreshold: 0.6,
    silenceDurationMs: 1000,
    idleTimeoutMs: 90000,
    idleHangupCount: 3,
    idleHangupText: '没有检测到您的回应，如仍需帮助请重新来电，再见。',
    modelParams: { temperature: 0.5, maxTokens: 768 }
  },
  {
    id: 'ag3',
    name: '新客邀约智能体（演示）',
    provider: 'deepseek',
    description: '宽带新装邀约与资费介绍',
    model: 'deepseek-flash',
    voice: 'qwen-voice-yunxi',
    status: false,
    createTime: '2026-11-26 15:20:00',
    createUserName: 'admin',
    modelId: 'mm2',
    greeting: '您好，我是心飞呼叫的宽带顾问，耽误您一分钟介绍当前优惠。',
    instructions: '你是外呼邀约坐席，介绍当月宽带资费；客户明确拒绝时停止推介并致谢。',
    turnDetectionThreshold: 0.55,
    silenceDurationMs: 700,
    idleTimeoutMs: 45000,
    idleHangupCount: 2,
    idleHangupText: '好的，不打扰您了，再见。',
    modelParams: { temperature: 0.8 }
  },
  {
    id: 'ag4',
    name: '满意度回访智能体（演示）',
    provider: 'dashscope',
    description: '完工后满意度回访与评价引导',
    model: 'qwen3.8-flash-realtime',
    voice: 'qwen-voice-yunting',
    status: true,
    createTime: '2026-11-29 09:40:00',
    createUserName: 'admin',
    modelId: 'mm1',
    greeting: '您好，我是心飞呼叫回访专员，想请您为刚才的服务打个分。',
    instructions: '你是回访坐席，引导客户完成 1 到 5 分的按键评价，并记录文字备注。',
    turnDetectionThreshold: 0.5,
    silenceDurationMs: 800,
    idleTimeoutMs: 60000,
    idleHangupCount: 2,
    idleHangupText: '感谢接听，祝您生活愉快，再见。',
    modelParams: null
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
  { id: 'N4', userId: 2001, type: 4, title: '工单 TK-20261202-004 已关闭', content: '处理结果：已辅导并复训', bizType: 'ticket', bizId: 1004, readStatus: 1, readTime: '2026-12-02 17:05:00', createTime: '2026-12-02 17:01:00' },
  { id: 'N5', userId: 2001, type: 1, title: '工单 TK-20261203-002 派给你处理', content: '客户咨询宽带移机费用与工期', bizType: 'ticket', bizId: 1006, readStatus: 0, createTime: '2026-12-03 11:12:00' },
  { id: 'N6', userId: 2001, type: 2, title: '工单 TK-20261204-001 等待认领', content: '售后支持组新增 1 条待认领工单', bizType: 'ticket', bizId: 1007, readStatus: 0, createTime: '2026-12-04 08:48:00' },
  { id: 'N7', userId: 2001, type: 5, title: '工单 TK-20261204-002 SLA 剩余 2 小时', content: '高优先级工单临近超时，请优先处理', bizType: 'ticket', bizId: 1008, readStatus: 0, createTime: '2026-12-04 13:20:00' },
  { id: 'N8', userId: 2001, type: 3, title: '工单 TK-20261203-002 已被认领', content: '坐席8002 已认领处理', bizType: 'ticket', bizId: 1006, readStatus: 1, readTime: '2026-12-03 11:25:00', createTime: '2026-12-03 11:24:00' },
  { id: 'N9', userId: 2001, type: 4, title: '工单 TK-20261203-001 已关闭', content: '处理结果：已为客户登记费用减免', bizType: 'ticket', bizId: 1009, readStatus: 1, readTime: '2026-12-03 15:02:00', createTime: '2026-12-03 15:00:00' },
  { id: 'N10', userId: 2001, type: 1, title: '工单 TK-20261205-001 派给你处理', content: '预测外呼命中高意向客户，需人工跟进', bizType: 'ticket', bizId: 1010, readStatus: 0, createTime: '2026-12-05 09:05:00' },
  { id: 'N11', userId: 2001, type: 5, title: '工单 TK-20261201-003 SLA 即将超时', content: '中优先级工单 8 小时内需闭环', bizType: 'ticket', bizId: 1011, readStatus: 1, readTime: '2026-12-01 16:40:00', createTime: '2026-12-01 16:30:00' },
  { id: 'N12', userId: 2001, type: 2, title: '工单 TK-20261205-002 等待认领', content: '客户投诉装机时效，需值班长认领', bizType: 'ticket', bizId: 1012, readStatus: 0, createTime: '2026-12-05 10:18:00' },
  // 站内通知页默认只看未读，这里保持 11 条未读，首屏就是一满屏真实待办
  { id: 'N13', userId: 2001, type: 5, title: '工单 TK-20261228-001 SLA 剩余 1 小时', content: '高优先级工单临近超时，请优先处理并回填处理结果', bizType: 'ticket', bizId: 1013, readStatus: 0, createTime: '2026-12-28 15:40:00' },
  { id: 'N14', userId: 2001, type: 1, title: '工单 TK-20261229-001 派给你处理', content: '客户咨询融合套餐续约优惠与合约期', bizType: 'ticket', bizId: 1014, readStatus: 0, createTime: '2026-12-29 09:12:00' },
  { id: 'N15', userId: 2001, type: 2, title: '工单 TK-20261229-002 等待认领', content: '客户反映装机延误，需值班长认领', bizType: 'ticket', bizId: 1015, readStatus: 0, createTime: '2026-12-29 10:05:00' },
  { id: 'N16', userId: 2001, type: 3, title: '工单 TK-20261229-001 已被认领', content: '坐席8002 已认领处理', bizType: 'ticket', bizId: 1014, readStatus: 0, createTime: '2026-12-29 10:22:00' }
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

/* ---------- 技能组（/calling/skill，数据统一走 store） ----------
   列表页可增删改、启停、分配坐席；成员关系落在坐席的 queues 上（SeedSeat.queues），
   与真实后端「坐席属于哪些队列」的口径一致，刷新不丢。 */
const SEED_SkillGroups: DemoSkillGroup[] = [
  { id: '2001', name: '售前咨询组', queueName: 'q_sales', strategyType: 2, fullBusyType: 0, overflowType: 0, overflowValue: '', timeOut: 30, queueLength: 50, musiconhold: 'httpMusic', queueVoice: 3001, agentVoice: 3003, description: '新装、资费与套餐咨询', enabled: true },
  { id: '2002', name: '售后支持组', queueName: 'q_aftersale', strategyType: 1, fullBusyType: 0, overflowType: 2, overflowValue: '2003', timeOut: 25, queueLength: 30, musiconhold: 'default', queueVoice: 3002, agentVoice: 3003, description: '故障申报与工单跟进', enabled: true },
  { id: '2003', name: '回访组', queueName: 'q_callback', strategyType: 0, fullBusyType: 2, overflowType: 0, overflowValue: '', timeOut: 40, queueLength: 10, musiconhold: '', queueVoice: undefined, agentVoice: undefined, description: '满意度回访（当前停用）', enabled: false }
]

/** 技能组筛选：名称/队列名模糊匹配，启用状态精确匹配（口径同 SkillGroupQuery） */
function skillGroupMatches(row: DemoSkillGroup, query: Record<string, unknown>): boolean {
  if (query.name && !String(row.name).includes(String(query.name))) return false
  if (query.queueName && !String(row.queueName ?? '').includes(String(query.queueName))) return false
  if (
    query.enabled !== undefined &&
    query.enabled !== null &&
    String(query.enabled) !== '' &&
    Boolean(row.enabled) !== (String(query.enabled) === 'true')
  ) {
    return false
  }
  return true
}

/* ---------- 线路中继（数据统一走 store） ---------- */
const SEED_Trunks: DemoTrunk[] = [
  { id: 't301', name: '移动CMCC-Trunk-01', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560001', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 30, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 移动中继（呼入）', endpoint: 'trunk_t301', status: 1, maxChannels: 30, currentChannels: 18 },
  { id: 't302', name: '联通CUCC-Trunk-01', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560002', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 20, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 联通中继（呼入）', endpoint: 'trunk_t302', status: 1, maxChannels: 20, currentChannels: 7 },
  { id: 't303', name: '电信CTCC-Trunk-01', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560003', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 20, waitAnswerSeconds: 30, enabled: false, description: '演示线路 · 电信中继（已停用待割接）', endpoint: 'trunk_t303', status: 0, maxChannels: 20, currentChannels: 0 },
  { id: 't304', name: '移动CMCC-Trunk-02', trunkType: 2, connectType: 2, host: 'sip.cmcc-sbc.example.com', port: 5080, transport: 'tcp', lineNumber: '022-58560004', authUsername: 'itxinfei-out-01', authPassword: '******', fromUser: 'itxinfei-out-01', fromDomain: 'sip.cmcc-sbc.example.com', prefix: '', addZero: false, maxContacts: 50, waitAnswerSeconds: 25, enabled: true, description: '演示线路 · 移动中继（呼出）', endpoint: 'trunk_t304', status: 1, maxChannels: 50, currentChannels: 22 },
  { id: 't305', name: '联通CUCC-Trunk-02', trunkType: 2, connectType: 2, host: 'sip.cucc-sbc.example.com', port: 5080, transport: 'tcp', lineNumber: '022-58560005', authUsername: 'itxinfei-out-02', authPassword: '******', fromUser: 'itxinfei-out-02', fromDomain: 'sip.cucc-sbc.example.com', prefix: '', addZero: false, maxContacts: 40, waitAnswerSeconds: 25, enabled: true, description: '演示线路 · 联通中继（呼出）', endpoint: 'trunk_t305', status: 1, maxChannels: 40, currentChannels: 11 },
  { id: 't306', name: '电信CTCC-Trunk-02', trunkType: 3, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560006', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 60, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 电信中继（双向）', endpoint: 'trunk_t306', status: 1, maxChannels: 60, currentChannels: 35 },
  { id: 't307', name: '广电CBC-Trunk-01', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560007', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 10, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 广电中继（呼入）', endpoint: 'trunk_t307', status: 1, maxChannels: 10, currentChannels: 2 },
  { id: 't308', name: '虚商170-Trunk-01', trunkType: 2, connectType: 2, host: 'sip.170-sbc.example.com', port: 5080, transport: 'tls', lineNumber: '17058560008', authUsername: 'itxinfei-out-03', authPassword: '******', fromUser: 'itxinfei-out-03', fromDomain: 'sip.170-sbc.example.com', prefix: '', addZero: false, maxContacts: 30, waitAnswerSeconds: 25, enabled: true, description: '演示线路 · 虚拟运营商中继（呼出）', endpoint: 'trunk_t308', status: 1, maxChannels: 30, currentChannels: 9 },
  { id: 't309', name: '教育网CEDU-Trunk-01', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560009', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 8, waitAnswerSeconds: 30, enabled: false, description: '演示线路 · 教育网中继（停用）', endpoint: 'trunk_t309', status: 0, maxChannels: 8, currentChannels: 0 },
  { id: 't310', name: '移动CMCC-Trunk-03', trunkType: 2, connectType: 2, host: 'sip.cmcc-sbc.example.com', port: 5080, transport: 'tcp', lineNumber: '022-58560010', authUsername: 'itxinfei-out-04', authPassword: '******', fromUser: 'itxinfei-out-04', fromDomain: 'sip.cmcc-sbc.example.com', prefix: '', addZero: false, maxContacts: 50, waitAnswerSeconds: 25, enabled: true, description: '演示线路 · 移动中继（呼出备份）', endpoint: 'trunk_t310', status: 1, maxChannels: 50, currentChannels: 9 },
  { id: 't311', name: '联通CUCC-Trunk-03', trunkType: 3, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560011', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 40, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 联通中继（双向）', endpoint: 'trunk_t311', status: 1, maxChannels: 40, currentChannels: 16 },
  { id: 't312', name: '电信CTCC-Trunk-03', trunkType: 1, connectType: 1, host: '192.168.20.88', port: 5060, transport: 'udp', lineNumber: '022-58560012', authUsername: 'itxinfei-callcenter', authPassword: '******', fromUser: 'itxinfei-callcenter', fromDomain: '192.168.20.88', prefix: '', addZero: false, maxContacts: 30, waitAnswerSeconds: 30, enabled: true, description: '演示线路 · 电信中继（呼入备份）', endpoint: 'trunk_t312', status: 1, maxChannels: 30, currentChannels: 12 }
]

/**
 * 线路筛选：名称/对端/线路号模糊匹配，用途/对接方式/启用状态精确匹配。
 * <br/>参数名与 src/apis/trunk.ts 的 TrunkQuery 保持一致，空串视为不筛选。
 */
function trunkMatches(row: DemoTrunk, query: Record<string, unknown>): boolean {
  if (query.name && !String(row.name).includes(String(query.name))) return false
  if (query.host && !String(row.host).includes(String(query.host))) return false
  if (query.lineNumber && !String(row.lineNumber ?? '').includes(String(query.lineNumber))) return false
  if (query.trunkType !== undefined && String(query.trunkType) !== '' && Number(row.trunkType) !== Number(query.trunkType)) return false
  if (query.connectType !== undefined && String(query.connectType) !== '' && Number(row.connectType) !== Number(query.connectType)) return false
  if (
    query.enabled !== undefined &&
    query.enabled !== null &&
    String(query.enabled) !== '' &&
    Boolean(row.enabled) !== (String(query.enabled) === 'true')
  ) {
    return false
  }
  return true
}

/** 列表行去掉认证密码：密码只写不读，前端编辑时留空即沿用原密码 */
function trunkRowOf(row: DemoTrunk): Omit<DemoTrunk, 'authPassword'> {
  const { authPassword, ...rest } = row
  void authPassword
  return rest
}

/** 线路接口归属资源服务，操作日志按域记录控制器全名 */
const TRUNK_CONTROLLER = {
  serverName: 'itxinfei-callcenter-resource',
  methodClass: 'com.itxinfei.callcenter.resource.controller.TrunkController'
}

/* ---------- 外呼日程（拨打时段模板） ---------- */
const SEED_Schedules: DemoSchedule[] = [
  { id: 's1', name: '工作日白天外呼', level: 1, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:00', endTime: '12:00', workCycle: '1,2,3,4,5', enabled: true },
  { id: 's2', name: '工作日下午外呼', level: 1, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '14:00', endTime: '18:00', workCycle: '1,2,3,4,5', enabled: true },
  { id: 's3', name: '工作日夜间外呼', level: 2, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '19:00', endTime: '21:00', workCycle: '1,2,3,4,5', enabled: false },
  { id: 's4', name: '周末全天外呼', level: 1, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:30', endTime: '20:00', workCycle: '6,7', enabled: true },
  { id: 's5', name: '节假日专用时段', level: 2, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:00', endTime: '21:00', workCycle: '1,2,3,4,5,6,7', enabled: false },
  { id: 's6', name: '月初账单提醒', level: 1, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:00', endTime: '11:30', workCycle: '1,2,3,4,5', enabled: true },
  { id: 's7', name: '月末客户回访', level: 2, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '14:00', endTime: '17:30', workCycle: '1,2,3,4,5', enabled: true },
  { id: 's8', name: '高意向客户优先', level: 1, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:00', endTime: '21:00', workCycle: '1,2,3,4,5,6,7', enabled: true },
  { id: 's9', name: '沉默客户唤醒', level: 2, type: 1, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '10:00', endTime: '18:00', workCycle: '1,2,3,4,5', enabled: true },
  { id: 's10', name: '会员日专场', level: 2, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:00', endTime: '21:00', workCycle: '6,7', enabled: false },
  { id: 's11', name: '宽带到期提醒', level: 1, type: 0, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '09:00', endTime: '18:00', workCycle: '1,2,3,4,5', enabled: true },
  { id: 's12', name: '投诉客户回访', level: 1, type: 1, startDay: '2026-01-01', endDay: '2026-12-31', startTime: '15:00', endTime: '17:00', workCycle: '1,2,3,4,5', enabled: true }
]

/* ---------- 服务评价：设置与按键明细 ---------- */
const SEED_EvalSetting: DemoEvalSetting = {
  id: 'es1',
  mode: 1,
  promptFile: '/demo/audio/service_eval_prompt.wav',
  keyTimeoutSeconds: 5,
  repeatTimes: 1,
  allowComment: true,
  autoTicketOnLow: 1,
  enabled: true
}
const SEED_EvalRecords: DemoEvalRecord[] = [
  { id: 'e1', callId: '90011', phone: '138****2345', extension: '8001', mode: 1, rawKey: '5', score: 5, evaluated: true, channelType: 1, comment: '客服解释清楚，问题当场解决', createTime: '2026-12-28 09:12:30' },
  { id: 'e2', callId: '90012', phone: '139****8876', extension: '8002', mode: 1, rawKey: '4', score: 4, evaluated: true, channelType: 1, comment: '等待时间稍长，其他都满意', createTime: '2026-12-28 09:40:11' },
  { id: 'e3', callId: '90013', phone: '137****5543', extension: '8003', mode: 1, rawKey: '4', score: 4, evaluated: true, channelType: 1, comment: '', createTime: '2026-12-28 10:05:42' },
  { id: 'e4', callId: '90014', phone: '136****9902', extension: '8001', mode: 1, rawKey: '3', score: 3, evaluated: true, channelType: 1, comment: '问题已登记，等后续回复', createTime: '2026-12-28 10:32:05' },
  { id: 'e5', callId: '90015', phone: '135****3321', extension: '8005', mode: 1, rawKey: '3', score: 3, evaluated: true, channelType: 1, comment: '态度好，处理速度一般', createTime: '2026-12-28 11:08:19' },
  { id: 'e6', callId: '90016', phone: '138****7765', extension: '8002', mode: 1, rawKey: '2', score: 2, evaluated: true, channelType: 1, comment: '没有解决我的问题', createTime: '2026-12-28 13:26:50' },
  { id: 'e7', callId: '90017', phone: '139****4432', extension: '8003', mode: 1, rawKey: '1', score: 1, evaluated: true, channelType: 1, comment: '一直占线，体验很差', createTime: '2026-12-28 14:15:33' },
  { id: 'e8', callId: '90018', phone: '137****2210', extension: '8004', mode: 2, rawKey: '1', score: 5, evaluated: true, channelType: 1, comment: '两键评价：满意', createTime: '2026-12-28 15:02:07' },
  { id: 'e9', callId: '90019', phone: '136****8877', extension: '8001', mode: 2, rawKey: '0', score: 1, evaluated: true, channelType: 1, comment: '两键评价：不满意', createTime: '2026-12-28 15:41:26' },
  { id: 'e10', callId: '90020', phone: '135****6654', extension: '8005', mode: 1, rawKey: '', score: null, evaluated: false, channelType: 1, comment: '', createTime: '2026-12-28 16:20:14' },
  { id: 'e11', callId: '90021', phone: '138****3309', extension: '8002', mode: 1, rawKey: '5', score: 5, evaluated: true, channelType: 2, comment: '短信评价：5 分', createTime: '2026-12-29 09:05:48' },
  { id: 'e12', callId: '90022', phone: '139****1198', extension: '8003', mode: 1, rawKey: '3', score: 3, evaluated: true, channelType: 3, comment: '页面评价：中评', createTime: '2026-12-29 10:12:31' },
  { id: 'e13', callId: '90023', phone: '137****9987', extension: '8001', mode: 1, rawKey: '2', score: 2, evaluated: true, channelType: 1, comment: '承诺回电一直没有兑现', createTime: '2026-12-29 11:36:02' },
  { id: 'e14', callId: '90024', phone: '136****5541', extension: '8004', mode: 1, rawKey: '4', score: 4, evaluated: true, channelType: 1, comment: '', createTime: '2026-12-29 14:47:55' }
]

/** 评价汇总：全部 / 已评价 / 参评率 / 满意率（4-5 分占比）/ 平均分 */
function evalSummaryOf() {
  const all = S().evalRecords
  const evaluated = all.filter((r) => r.evaluated && typeof r.score === 'number')
  const satisfied = evaluated.filter((r) => (r.score ?? 0) >= 4)
  const avg = evaluated.length ? Math.round((evaluated.reduce((sum, r) => sum + (r.score ?? 0), 0) / evaluated.length) * 10) / 10 : 0
  return {
    total: all.length,
    evaluated: evaluated.length,
    joinRate: all.length ? Math.round((evaluated.length / all.length) * 100) : 0,
    satisfyRate: evaluated.length ? Math.round((satisfied.length / evaluated.length) * 100) : 0,
    avgScore: avg
  }
}

/* ---------- 用户画像模版 ---------- */
const profileTemplate = (...lines: string[]) => lines.join('\n')
const SEED_Profiles: DemoProfile[] = [
  { id: 'p1', title: '月度消费画像', name: '${c1.姓名}', enabled: true, createTime: '2026-11-18 10:12:00', updateTime: '2026-12-20 09:30:00', template: profileTemplate('## 用户信息（通话时按以下信息灵活沟通）', '姓名：${c1.姓名}', '当前套餐：${c1.当前套餐}', '近三月消费：${c1.近三月消费} 元', '账户余额：${c1.账户余额} 元') },
  { id: 'p2', title: '套餐适配画像', name: '${c2.姓名}', enabled: true, createTime: '2026-11-19 11:20:00', updateTime: '2026-12-18 15:05:00', template: profileTemplate('## 用户信息', '姓名：${c2.姓名}', '在网时长：${c2.在网时长}', '当前速率：${c2.当前速率}', '本月已用流量：${c2.本月已用流量}') },
  { id: 'p3', title: '投诉倾向画像', name: '${c3.姓名}', enabled: true, createTime: '2026-11-21 09:40:00', updateTime: '2026-12-22 10:10:00', template: profileTemplate('## 用户信息', '姓名：${c3.姓名}', '历史投诉次数：${c3.历史投诉次数}', '最近投诉时间：${c3.最近投诉时间}', '敏感事项：${c3.敏感事项}') },
  { id: 'p4', title: '续约意向画像', name: '${c4.姓名}', enabled: true, createTime: '2026-11-22 14:15:00', updateTime: '2026-12-19 16:45:00', template: profileTemplate('## 用户信息', '姓名：${c4.姓名}', '合约到期时间：${c4.合约到期时间}', '近半年停机次数：${c4.近半年停机次数}', '欠费金额：${c4.欠费金额} 元') },
  { id: 'p5', title: '宽带到期画像', name: '${c5.姓名}', enabled: false, createTime: '2026-11-25 10:05:00', updateTime: '2026-12-15 11:20:00', template: profileTemplate('## 用户信息', '姓名：${c5.姓名}', '宽带速率：${c5.宽带速率}', '到期时间：${c5.到期时间}', '覆盖小区：${c5.覆盖小区}') },
  { id: 'p6', title: '高价值客户画像', name: '${c6.姓名}', enabled: true, createTime: '2026-11-27 16:30:00', updateTime: '2026-12-23 09:12:00', template: profileTemplate('## 用户信息', '姓名：${c6.姓名}', '客户等级：${c6.客户等级}', '累计消费：${c6.累计消费} 元', '信用额度：${c6.信用额度} 元') },
  { id: 'p7', title: '沉默客户画像', name: '${c7.姓名}', enabled: true, createTime: '2026-11-29 13:25:00', updateTime: '2026-12-21 14:40:00', template: profileTemplate('## 用户信息', '姓名：${c7.姓名}', '末次通话时间：${c7.末次通话时间}', '沉默天数：${c7.沉默天数}', '上次沟通意向：${c7.上次沟通意向}') },
  { id: 'p8', title: '新装意向画像', name: '${c8.姓名}', enabled: true, createTime: '2026-12-01 09:50:00', updateTime: '2026-12-24 10:25:00', template: profileTemplate('## 用户信息', '姓名：${c8.姓名}', '意向地址：${c8.意向地址}', '意向速率：${c8.意向速率}', '预约上门时间：${c8.预约上门时间}') },
  { id: 'p9', title: '发票偏好画像', name: '${c9.姓名}', enabled: true, createTime: '2026-12-03 15:10:00', updateTime: '2026-12-26 17:00:00', template: profileTemplate('## 用户信息', '姓名：${c9.姓名}', '发票类型：${c9.发票类型}', '开票主体：${c9.开票主体}', '最近开票时间：${c9.最近开票时间}') },
  { id: 'p10', title: '服务满意度画像', name: '${c10.姓名}', enabled: true, createTime: '2026-12-05 11:45:00', updateTime: '2026-12-28 08:50:00', template: profileTemplate('## 用户信息', '姓名：${c10.姓名}', '最近一次评分：${c10.最近一次评分} 分', '未结投诉数：${c10.未结投诉数}', '偏好联系渠道：${c10.偏好联系渠道}') }
]

/** 渲染预览：${...} 按变量取值，取不到显示「无」，并回引用的占位符与未解析清单 */
function profilePreview(row: DemoProfile, variables?: Record<string, unknown>) {
  const template = row.template ?? ''
  const vars = variables ?? {}
  const matched = Array.from(template.matchAll(/\$\{([^}]+)\}/g)).map((item) => ({
    token: `${'$'}{${item[1]}}`,
    key: item[1].trim()
  }))
  const placeholders = matched.map((item) => item.token)
  const unresolved = matched
    .filter((item) => vars[item.key] === undefined || vars[item.key] === null)
    .map((item) => item.token)
  let rendered = template
  for (const item of matched) {
    const value = vars[item.key]
    rendered = rendered.split(item.token).join(value === undefined || value === null ? '无' : String(value))
  }
  const nameKey = (row.name ?? '').replace(/^\$\{/, '').replace(/\}$/, '').trim()
  const nameValue = nameKey && vars[nameKey] !== undefined && vars[nameKey] !== null ? String(vars[nameKey]) : ''
  return {
    template,
    rendered,
    placeholders,
    unresolved,
    namePlaceholder: row.name ?? null,
    nameValue
  }
}

/* ---------- 智能体变量（HTTP 取数） ---------- */
const SEED_Variables: DemoVariable[] = [
  {
    id: 'v1', name: '客户档案取数', url: 'https://crm.example.com/api/v1/customer/profile', method: 'GET', status: true, createTime: '2026-11-18 10:20:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token', 'Content-Type': 'application/json' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '当前套餐', value: 'data.packageName', type: 'string' },
      { label: '近三月消费', value: 'data.recentFee', type: 'number' },
      { label: '账户余额', value: 'data.balance', type: 'number' }
    ]
  },
  {
    id: 'v2', name: '套餐与资费取数', url: 'https://crm.example.com/api/v1/customer/plan', method: 'GET', status: true, createTime: '2026-11-19 11:30:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '在网时长', value: 'data.onlineMonths', type: 'number' },
      { label: '当前速率', value: 'data.speed', type: 'string' },
      { label: '本月已用流量', value: 'data.usedFlow', type: 'number' }
    ]
  },
  {
    id: 'v3', name: '投诉工单取数', url: 'https://crm.example.com/api/v1/complaint/summary', method: 'POST', status: true, createTime: '2026-11-21 09:50:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: { phone: '${phone}' },
    variableInfo: [
      { label: '姓名', value: 'data.customerName', type: 'string' },
      { label: '历史投诉次数', value: 'data.totalCount', type: 'number' },
      { label: '最近投诉时间', value: 'data.lastTime', type: 'datetime' },
      { label: '敏感事项', value: 'data.sensitiveItem', type: 'string' }
    ]
  },
  {
    id: 'v4', name: '合约与续约取数', url: 'https://crm.example.com/api/v1/contract/detail', method: 'GET', status: true, createTime: '2026-11-22 14:25:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '合约到期时间', value: 'data.expireDate', type: 'date' },
      { label: '近半年停机次数', value: 'data.suspendCount', type: 'number' },
      { label: '欠费金额', value: 'data.arrears', type: 'number' }
    ]
  },
  {
    id: 'v5', name: '宽带覆盖取数', url: 'https://res.example.com/api/v1/broadband/coverage', method: 'POST', status: false, createTime: '2026-11-25 10:15:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: { address: '${address}' },
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '宽带速率', value: 'data.speed', type: 'string' },
      { label: '到期时间', value: 'data.expireDate', type: 'date' },
      { label: '覆盖小区', value: 'data.community', type: 'string' }
    ]
  },
  {
    id: 'v6', name: '客户价值取数', url: 'https://bi.example.com/api/v1/customer/value', method: 'GET', status: true, createTime: '2026-11-27 16:40:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '客户等级', value: 'data.level', type: 'string' },
      { label: '累计消费', value: 'data.totalFee', type: 'number' },
      { label: '信用额度', value: 'data.creditLimit', type: 'number' }
    ]
  },
  {
    id: 'v7', name: '沉默识别取数', url: 'https://bi.example.com/api/v1/customer/silence', method: 'GET', status: true, createTime: '2026-11-29 13:35:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '末次通话时间', value: 'data.lastCallTime', type: 'datetime' },
      { label: '沉默天数', value: 'data.silentDays', type: 'number' },
      { label: '上次沟通意向', value: 'data.lastIntent', type: 'string' }
    ]
  },
  {
    id: 'v8', name: '新装意向取数', url: 'https://crm.example.com/api/v1/intent/install', method: 'POST', status: true, createTime: '2026-12-01 10:00:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: { phone: '${phone}' },
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '意向地址', value: 'data.address', type: 'string' },
      { label: '意向速率', value: 'data.speed', type: 'string' },
      { label: '预约上门时间', value: 'data.appointTime', type: 'datetime' }
    ]
  },
  {
    id: 'v9', name: '发票信息取数', url: 'https://fin.example.com/api/v1/invoice/preference', method: 'GET', status: true, createTime: '2026-12-03 15:20:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '发票类型', value: 'data.invoiceType', type: 'string' },
      { label: '开票主体', value: 'data.title', type: 'string' },
      { label: '最近开票时间', value: 'data.lastInvoiceTime', type: 'date' }
    ]
  },
  {
    id: 'v10', name: '满意度取数', url: 'https://bi.example.com/api/v1/customer/satisfaction', method: 'GET', status: true, createTime: '2026-12-05 11:55:00', createUserName: 'admin',
    headers: { Authorization: 'Bearer demo-token' }, forms: {},
    variableInfo: [
      { label: '姓名', value: 'data.name', type: 'string' },
      { label: '最近一次评分', value: 'data.lastScore', type: 'number' },
      { label: '未结投诉数', value: 'data.openComplaints', type: 'number' },
      { label: '偏好联系渠道', value: 'data.preferChannel', type: 'string' }
    ]
  }
]

/* ---------- 知识库 ---------- */
const KB_SOURCE_LABEL: Record<number, string> = { 0: '系统知识库', 1: 'MaxKB', 99: '自定义 HTTP' }
const SEED_Knowledges: DemoKnowledge[] = [
  { id: 'k1', agentId: 'ag1', code: 'KB-DEMO-001', name: '套餐资费知识库', description: '宽带、手机与融合套餐的资费口径与常见问题', triggerType: 'interceptor', source: 0, searchMode: 'hybrid', similarity: 0.75, topNumber: 3, enabled: true, createTime: '2026-11-18 10:30:00', createUserName: 'admin', searchConfig: { systemKbId: 'sys-tariff' }, triggerConfig: { logic: 'OR', keywords: ['资费', '套餐', '多少钱'], questionMarkers: ['多少', '怎么收费'], minLength: 2 } },
  { id: 'k2', agentId: 'ag1', code: 'KB-DEMO-002', name: '故障自查知识库', description: '家庭宽带与机顶盒常见故障的自查步骤', triggerType: 'interceptor', source: 0, searchMode: 'keywords', similarity: 0.6, topNumber: 4, enabled: true, createTime: '2026-11-19 11:00:00', createUserName: 'admin', searchConfig: { systemKbId: 'sys-fault' }, triggerConfig: { logic: 'OR', keywords: ['断网', '无法上网', '卡顿'], questionMarkers: ['怎么办', '为什么'], minLength: 3 } },
  { id: 'k3', agentId: 'ag2', code: 'KB-0001', name: '活动与优惠知识库', description: '当期促销、优惠券与老带新活动规则', triggerType: 'function', source: 1, searchMode: 'embedding', similarity: 0.7, topNumber: 3, enabled: true, createTime: '2026-11-21 14:20:00', createUserName: 'admin', searchConfig: { workspaceId: 'default', knowledgeId: 'a1b2c3d4-0001' }, triggerConfig: { logic: 'OR', keywords: ['活动', '优惠'], questionMarkers: ['有活动吗'] } },
  { id: 'k4', agentId: 'ag2', code: 'KB-0002', name: '宽带报装知识库', description: '新装、移机与报装资料的办理流程', triggerType: 'interceptor', source: 1, searchMode: 'hybrid', similarity: 0.72, topNumber: 3, enabled: true, createTime: '2026-11-22 09:10:00', createUserName: 'admin', searchConfig: { workspaceId: 'default', knowledgeId: 'a1b2c3d4-0002' }, triggerConfig: { logic: 'AND', keywords: ['报装', '新装'], minLength: 2 } },
  { id: 'k5', agentId: 'ag2', code: 'KB-HTTP-001', name: '投诉处理口径库', description: '投诉分级、处理时效与升级路径（自建 HTTP）', triggerType: 'function', source: 99, searchMode: 'keywords', similarity: 0.65, topNumber: 3, enabled: true, createTime: '2026-11-25 15:40:00', createUserName: 'admin', searchConfig: { url: 'https://kb.example.com/api/search', method: 'POST', queryParamName: 'q', resultPath: 'data.chunks', titleField: 'title', contentField: 'content', scoreField: 'score', timeoutMs: 3000 }, triggerConfig: { logic: 'OR', keywords: ['投诉', '不满'], minLength: 2 } },
  { id: 'k6', agentId: 'ag3', code: 'KB-DEMO-006', name: '账务与发票知识库', description: '出账周期、缴费方式与电子发票开具', triggerType: 'interceptor', source: 0, searchMode: 'embedding', similarity: 0.68, topNumber: 3, enabled: true, createTime: '2026-11-27 10:05:00', createUserName: 'admin', searchConfig: { systemKbId: 'sys-billing' }, triggerConfig: { logic: 'OR', keywords: ['发票', '账单', '欠费'], questionMarkers: ['怎么开'] } },
  { id: 'k7', agentId: 'ag3', code: 'KB-DEMO-007', name: '服务规范话术库', description: '开场白、结束语与禁忌话术', triggerType: 'function', source: 0, searchMode: 'keywords', similarity: 0.6, topNumber: 5, enabled: false, createTime: '2026-11-29 16:15:00', createUserName: 'admin', searchConfig: { systemKbId: 'sys-script' }, triggerConfig: { logic: 'KEYWORD_ONLY', keywords: ['话术', '开场白'] } },
  { id: 'k8', agentId: 'ag1', code: 'KB-0003', name: '常用问答库', description: '高频问题的标准答复口径', triggerType: 'interceptor', source: 1, searchMode: 'hybrid', similarity: 0.78, topNumber: 3, enabled: true, createTime: '2026-12-01 09:25:00', createUserName: 'admin', searchConfig: { workspaceId: 'default', knowledgeId: 'a1b2c3d4-0003' }, triggerConfig: { logic: 'OR', keywords: ['客服', '人工'], questionMarkers: ['转人工'] } },
  { id: 'k9', agentId: 'ag4', code: 'KB-0004', name: '产品对比库', description: '不同速率与套餐的适用人群对比', triggerType: 'function', source: 1, searchMode: 'embedding', similarity: 0.7, topNumber: 3, enabled: true, createTime: '2026-12-03 11:45:00', createUserName: 'admin', searchConfig: { workspaceId: 'default', knowledgeId: 'a1b2c3d4-0004' }, triggerConfig: { logic: 'OR', keywords: ['对比', '区别'] } },
  { id: 'k10', agentId: 'ag4', code: 'KB-DEMO-010', name: '应急故障预案库', description: '大面积故障时的对外口径与安抚话术', triggerType: 'interceptor', source: 0, searchMode: 'keywords', similarity: 0.62, topNumber: 2, enabled: true, createTime: '2026-12-05 14:30:00', createUserName: 'admin', searchConfig: { systemKbId: 'sys-emergency' }, triggerConfig: { logic: 'AND', keywords: ['故障', '中断'], minLength: 4 } },
  { id: 'k11', agentId: 'ag3', code: 'KB-HTTP-002', name: '会员权益库', description: '会员等级权益与积分规则（自建 HTTP）', triggerType: 'function', source: 99, searchMode: 'hybrid', similarity: 0.74, topNumber: 4, enabled: true, createTime: '2026-12-08 10:20:00', createUserName: 'admin', searchConfig: { url: 'https://member.example.com/api/kb/search', method: 'GET', queryParamName: 'keyword', resultPath: 'result.items', titleField: 'name', contentField: 'text', scoreField: 'similarity', timeoutMs: 2000 }, triggerConfig: { logic: 'OR', keywords: ['会员', '积分'] } },
  { id: 'k12', agentId: 'ag2', code: 'KB-DEMO-012', name: '外呼合规口径库', description: '禁呼时段、频次与授权留痕的合规要求', triggerType: 'interceptor', source: 0, searchMode: 'keywords', similarity: 0.66, topNumber: 3, enabled: true, createTime: '2026-12-10 09:00:00', createUserName: 'admin', searchConfig: { systemKbId: 'sys-compliance' }, triggerConfig: { logic: 'OR', keywords: ['合规', '频次', '授权'], minLength: 3 } }
]

/** 检索试搜：演示站按关键词拼片段，不真实调用 MaxKB / HTTP */
function knowledgeRetrieve(row: DemoKnowledge, text: string, topNumber?: number) {
  const trigger = (row.triggerConfig ?? {}) as { keywords?: unknown }
  const keywords = Array.isArray(trigger.keywords) ? (trigger.keywords as string[]) : []
  const limit = Math.max(1, Number(topNumber ?? row.topNumber ?? 3))
  const baseScore = Number(row.similarity ?? 0.7)
  const chunks = keywords.slice(0, limit).map((keyword, index) => ({
    title: `${row.name} · ${keyword}`,
    content: `命中片段：${row.description ?? row.name}（关键词「${keyword}」，检索方式 ${row.searchMode}，命中的是本地演示文档）。`,
    score: Math.round((baseScore - index * 0.05) * 100) / 100
  }))
  if (!chunks.length) {
    chunks.push({
      title: `${row.name} · 默认片段`,
      content: row.description ?? '该知识库暂无可展示片段',
      score: baseScore
    })
  }
  return {
    source: row.source,
    sourceName: KB_SOURCE_LABEL[row.source] ?? '未知来源',
    searchMode: row.searchMode,
    threshold: baseScore,
    chunks: chunks.slice(0, limit),
    bestScore: chunks[0].score,
    hit: true,
    elapsedMs: 86 + Math.floor(Math.random() * 120),
    error: null,
    note: text ? `演示数据：按「${text}」生成片段，未真实调用检索引擎` : '演示数据：未输入检索词，返回默认片段'
  }
}

/* ---------- AI 提示词（列表只回摘要，全文走详情） ---------- */
const SEED_Prompts: DemoPrompt[] = [
  { id: 'pr1', contextKey: 'INTENT_SYSTEM_PROMPT', content: '你是心飞呼叫的意图识别助手。根据客户最近一句话判断意图，只输出 JSON：{"intent":"咨询|投诉|报修|办理|其他","confidence":0-1}。', note: '用于实时意图路由', updateUser: 'admin', updateTime: '2026-12-20 10:00:00' },
  { id: 'pr2', contextKey: 'SUMMARY_SYSTEM_PROMPT', content: '请把下面的通话转写总结为 100 字以内摘要，包含客户诉求、处理结果与待办事项，不要编造未提及的信息。', note: '通话摘要生成', updateUser: 'admin', updateTime: '2026-12-19 15:30:00' },
  { id: 'pr3', contextKey: 'QA_SYSTEM_PROMPT', content: '你是客服知识库问答助手。优先引用给定知识库片段回答，知识库没有的内容直接说明「暂时没有查到」，禁止猜测。', note: '知识库问答', updateUser: 'admin', updateTime: '2026-12-18 09:20:00' },
  { id: 'pr4', contextKey: 'COMPLAINT_HANDLE_PROMPT', content: '客户情绪激动时先致歉并复述诉求，再给出处理时效；不要承诺超出权限的补偿，也不要与客户争辩。', note: '投诉场景话术', updateUser: 'admin', updateTime: '2026-12-17 14:10:00' },
  { id: 'pr5', contextKey: 'APPOINTMENT_REMIND_PROMPT', content: '生成一条安装预约提醒，包含地址、时间段与联系电话，语气简洁，不超过 80 字。', note: '预约提醒短信/外呼', updateUser: 'admin', updateTime: '2026-12-16 11:45:00' },
  { id: 'pr6', contextKey: 'VOICEMAIL_PROMPT', content: '留言场景下用一句话说明身份与回电号码，语速放慢，避免透露账户敏感信息。', note: '留言应答', updateUser: 'admin', updateTime: '2026-12-15 16:20:00' },
  { id: 'pr7', contextKey: 'TRANSFER_REASON_PROMPT', content: '生成转人工原因描述，格式为「客户诉求 + 已尝试方案 + 转接组」，便于接续坐席快速上手。', note: '转人工摘要', updateUser: 'admin', updateTime: '2026-12-14 10:35:00' },
  { id: 'pr8', contextKey: 'EMOTION_CALM_PROMPT', content: '当检测到客户音量提高或出现负面词时，先表达理解，再询问具体问题，避免使用「但是」「规定如此」等对抗性措辞。', note: '情绪安抚', updateUser: 'admin', updateTime: '2026-12-13 09:15:00' },
  { id: 'pr9', contextKey: 'SLA_ESCALATE_PROMPT', content: '工单临近 SLA 超时前 30 分钟，生成一段催办提醒，注明工单号、剩余时间与当前处理人。', note: 'SLA 催办', updateUser: 'admin', updateTime: '2026-12-12 13:50:00' },
  { id: 'pr10', contextKey: 'OUTBOUND_OPENING_PROMPT', content: '外呼开场白：自报公司与来意，确认接听人身份，询问是否方便通话，被拒绝则礼貌结束。', note: '预测外呼开场', updateUser: 'admin', updateTime: '2026-12-11 17:25:00' },
  { id: 'pr11', contextKey: 'SURVEY_GUIDE_PROMPT', content: '引导客户完成 1 到 5 分按键评价，说明「1 分非常不满意，5 分非常满意」，结束后致谢。', note: '满意度回访', updateUser: 'admin', updateTime: '2026-12-10 08:40:00' },
  { id: 'pr12', contextKey: 'FOLLOWUP_SUMMARY_PROMPT', content: '回电跟进时先说明上次沟通结论，再确认本次进展，最后明确下一步责任人与时间。', note: '回电跟进', updateUser: 'admin', updateTime: '2026-12-09 12:05:00' }
]

/** 列表摘要：截前 60 字并去掉换行 */
function promptSummary(content: string): string {
  const flat = content.replace(/\s+/g, ' ').trim()
  return flat.length > 60 ? `${flat.slice(0, 60)}…` : flat
}

/* ---------- 系统参数 ---------- */
const SEED_Params: DemoParam[] = [
  { id: 'sp1', code: 'ITXINFEI_CALLCENTER_IS_REGISTER', name: '是否开放注册', value: '0', note: '0 关闭 1 开启', createUser: 'admin', createTime: '2026-11-18 10:00:00' },
  { id: 'sp2', code: 'ITXINFEI_CALLCENTER_REGISTER_DEFAULT_ROLE', name: '注册默认角色', value: 'callcenter_user', note: '新用户注册后的默认角色编码', createUser: 'admin', createTime: '2026-11-18 10:05:00' },
  { id: 'sp3', code: 'ITXINFEI_CALLCENTER_PASSWORD_MIN_LENGTH', name: '密码最小长度', value: '8', note: '注册与改密校验', createUser: 'admin', createTime: '2026-11-18 10:10:00' },
  { id: 'sp4', code: 'ITXINFEI_CALLCENTER_LOGIN_CAPTCHA_ENABLE', name: '登录验证码开关', value: '0', note: '0 关闭 1 开启', createUser: 'admin', createTime: '2026-11-18 10:15:00' },
  { id: 'sp5', code: 'ITXINFEI_CALLCENTER_TOKEN_EXPIRE_MINUTES', name: '登录令牌有效期（分钟）', value: '720', note: '默认 12 小时', createUser: 'admin', createTime: '2026-11-18 10:20:00' },
  { id: 'sp6', code: 'ITXINFEI_CALLCENTER_AI_MODEL_TIMEOUT_SECONDS', name: '大模型调用超时（秒）', value: '30', note: '实时语音链路单独配置', createUser: 'admin', createTime: '2026-11-19 09:00:00' },
  { id: 'sp7', code: 'ITXINFEI_CALLCENTER_OUTBOUND_DAILY_LIMIT', name: '单任务日呼叫上限', value: '500', note: '超出后任务自动暂停', createUser: 'admin', createTime: '2026-11-19 09:10:00' },
  { id: 'sp8', code: 'ITXINFEI_CALLCENTER_CDR_RETENTION_DAYS', name: '通话记录保留天数', value: '180', note: '超期转归档', createUser: 'admin', createTime: '2026-11-19 09:20:00' },
  { id: 'sp9', code: 'ITXINFEI_CALLCENTER_QUALITY_SAMPLE_RATIO', name: '质检抽检比例（%）', value: '10', note: '按坐席每日通话量抽样', createUser: 'admin', createTime: '2026-11-20 10:30:00' },
  { id: 'sp10', code: 'ITXINFEI_CALLCENTER_WEBHOOK_RETRY_TIMES', name: 'Webhook 重试次数', value: '3', note: '指数退避重试', createUser: 'admin', createTime: '2026-11-20 10:40:00' },
  { id: 'sp11', code: 'ITXINFEI_CALLCENTER_SEAT_IDLE_TIMEOUT_SECONDS', name: '坐席无会话超时（秒）', value: '120', note: '超时自动登出软电话', createUser: 'admin', createTime: '2026-11-21 11:00:00' },
  { id: 'sp12', code: 'ITXINFEI_CALLCENTER_EVAL_KEY_TIMEOUT_SECONDS', name: '评价按键超时（秒）', value: '5', note: '与ivr录音提示音配套', createUser: 'admin', createTime: '2026-11-21 11:10:00' }
]

/* ---------- 操作日志 ---------- */
const SEED_OperateLogs: DemoOperateLog[] = [
  { id: 'ol1', title: '新增租户', businessType: 'INSERT', status: 0, operName: '王演示', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-system', clientCode: 'CALLCENTER', url: '/core/tenant/add', method: 'POST', methodClass: 'com.itxinfei.callcenter.system.controller.TenantController', methodName: 'add', param: '{"tenantName":"武汉智联物业"}', returnContent: '{"code":0}', recordId: 'T10001', createTime: '2026-12-28 09:02:11' },
  { id: 'ol2', title: '修改系统参数', businessType: 'UPDATE', status: 0, operName: '李体验', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-system', clientCode: 'CALLCENTER', url: '/core/param/update', method: 'PUT', methodClass: 'com.itxinfei.callcenter.system.controller.ParamController', methodName: 'update', param: '{"id":"sp7","value":"500"}', recordId: 'sp7', createTime: '2026-12-28 09:40:35' },
  { id: 'ol3', title: '删除菜单权限', businessType: 'DELETE', status: 1, errorMsg: '存在子节点，禁止删除', operName: '张接听', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-system', clientCode: 'CALLCENTER', url: '/core/function/delete', method: 'DELETE', methodClass: 'com.itxinfei.callcenter.system.controller.FunctionController', methodName: 'delete', param: '{"ids":"f33"}', returnContent: '{"code":500,"msg":"存在子节点，禁止删除"}', createTime: '2026-12-28 10:15:02' },
  { id: 'ol4', title: '导出通话记录', businessType: 'EXPORT', status: 0, operName: '刘回访', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-log', clientCode: 'CALLCENTER', url: '/cdr/export', method: 'GET', methodClass: 'com.itxinfei.callcenter.log.controller.CdrController', methodName: 'export', param: '{"beginTime":"2026-12-01","endTime":"2026-12-28"}', recordId: '', createTime: '2026-12-28 11:05:47' },
  { id: 'ol5', title: '授权角色菜单', businessType: 'GRANT', status: 0, operName: 'admin', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-system', clientCode: 'CALLCENTER', url: '/core/role/saveRoleFunction', method: 'POST', methodClass: 'com.itxinfei.callcenter.system.controller.RoleController', methodName: 'saveRoleFunction', param: '{"roleId":"2","functionIds":["f11","f12"]}', recordId: '2', createTime: '2026-12-27 14:22:09' },
  { id: 'ol6', title: '强退在线用户', businessType: 'FORCE', status: 0, operName: '陈值班', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-auth', clientCode: 'CALLCENTER', url: '/auth/forceLogout', method: 'POST', methodClass: 'com.itxinfei.callcenter.auth.controller.AuthController', methodName: 'forceLogout', param: '{"userIds":[2002]}', recordId: '2002', createTime: '2026-12-27 16:48:31' },
  { id: 'ol7', title: '导入线路中继', businessType: 'IMPORT', status: 1, errorMsg: '第 8 行 host 为空', operName: 'admin', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-resource', clientCode: 'CALLCENTER', url: '/trunk/import', method: 'POST', methodClass: 'com.itxinfei.callcenter.resource.controller.TrunkController', methodName: 'import', param: '{"fileName":"trunk-20261227.xlsx"}', returnContent: '{"code":500,"msg":"第 8 行 host 为空"}', createTime: '2026-12-27 10:12:55' },
  { id: 'ol8', title: '修改中继启用状态', businessType: 'UPDATE', status: 0, operName: '王演示', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-resource', clientCode: 'CALLCENTER', url: '/trunk/t303/enabled', method: 'POST', methodClass: 'com.itxinfei.callcenter.resource.controller.TrunkController', methodName: 'changeEnabled', param: '{"enabled":false}', recordId: 't303', createTime: '2026-12-26 15:30:18' },
  { id: 'ol9', title: '审核质检申诉', businessType: 'REVIEW', status: 0, operName: '李体验', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-quality', clientCode: 'CALLCENTER', url: '/quality/appeal/review', method: 'POST', methodClass: 'com.itxinfei.callcenter.quality.controller.AppealController', methodName: 'review', param: '{"id":"ap1","status":2,"revisedScore":82}', recordId: 'ap1', createTime: '2026-12-26 11:20:44' },
  { id: 'ol10', title: '清空测试通话记录', businessType: 'CLEAN', status: 1, errorMsg: '生产环境禁止清空', operName: '张接听', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-log', clientCode: 'CALLCENTER', url: '/cdr/clean', method: 'DELETE', methodClass: 'com.itxinfei.callcenter.log.controller.CdrController', methodName: 'clean', param: '{"date":"2026-12-25"}', returnContent: '{"code":500,"msg":"生产环境禁止清空"}', createTime: '2026-12-25 09:14:27' },
  { id: 'ol11', title: '新增坐席账号', businessType: 'INSERT', status: 0, operName: 'admin', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-auth', clientCode: 'CALLCENTER', url: '/seat/add', method: 'POST', methodClass: 'com.itxinfei.callcenter.auth.controller.SeatController', methodName: 'add', param: '{"seatNo":"8005","name":"陈值班"}', recordId: '1005', createTime: '2026-12-24 10:45:03' },
  { id: 'ol12', title: '导出租户配额报表', businessType: 'EXPORT', status: 0, operName: '刘回访', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-system', clientCode: 'CALLCENTER', url: '/platform/tenant/quota/export', method: 'GET', methodClass: 'com.itxinfei.callcenter.system.controller.TenantController', methodName: 'exportQuota', param: '{}', recordId: '', createTime: '2026-12-23 16:02:40' },
  { id: 'ol13', title: '修改智能体阈值', businessType: 'UPDATE', status: 0, operName: '王演示', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-agent', clientCode: 'CALLCENTER', url: '/agent/ag1', method: 'PUT', methodClass: 'com.itxinfei.callcenter.agent.controller.AgentController', methodName: 'update', param: '{"id":"ag1","silenceDurationMs":800}', recordId: 'ag1', createTime: '2026-12-22 14:38:12' },
  { id: 'ol14', title: '删除Webhook订阅', businessType: 'DELETE', status: 0, operName: 'admin', operIp: '192.168.20.88', serverName: 'itxinfei-callcenter-message', clientCode: 'CALLCENTER', url: '/webhook/8003', method: 'DELETE', methodClass: 'com.itxinfei.callcenter.message.controller.WebhookController', methodName: 'remove', param: '{}', recordId: '8003', createTime: '2026-12-21 09:27:56' }
]

/* ---------- 坐席班次与排班 ---------- */
const SEED_Shifts: DemoShift[] = [
  { id: 'sh1', name: '早班', startTime: '08:00', endTime: '16:00', remark: '含 1 小时午休', enabled: true },
  { id: 'sh2', name: '中班', startTime: '09:00', endTime: '18:00', remark: '主力接听班次', enabled: true },
  { id: 'sh3', name: '晚班', startTime: '13:00', endTime: '22:00', remark: '兼顾晚间咨询高峰', enabled: true },
  { id: 'sh4', name: '夜班', startTime: '22:00', endTime: '06:00', remark: '跨天班次，次日 06:00 下班', enabled: true },
  { id: 'sh5', name: '全天班', startTime: '08:00', endTime: '20:00', remark: '节假日机动使用', enabled: true },
  { id: 'sh6', name: '半天班', startTime: '09:00', endTime: '13:00', remark: '仅上午在线', enabled: true },
  { id: 'sh7', name: '机动班', startTime: '10:00', endTime: '19:00', remark: '由值班长临时安排', enabled: true },
  { id: 'sh8', name: '节假日班', startTime: '09:00', endTime: '21:00', remark: '法定节假日专用', enabled: false }
]

const SEED_SeatSchedules: DemoSeatSchedule[] = (() => {
  const seats = [
    { id: '1001', name: '王演示', seatNo: '8001', extension: '8001' },
    { id: '1002', name: '李体验', seatNo: '8002', extension: '8002' },
    { id: '1003', name: '张接听', seatNo: '8003', extension: '8003' },
    { id: '1004', name: '刘回访', seatNo: '8004', extension: '8004' },
    { id: '1005', name: '陈值班', seatNo: '8005', extension: '8005' }
  ]
  const rows: Array<[string, string, string]> = [
    ['2026-12-29', '1001', 'sh1'],
    ['2026-12-29', '1002', 'sh1'],
    ['2026-12-29', '1003', 'sh2'],
    ['2026-12-29', '1005', 'sh4'],
    ['2026-12-30', '1001', 'sh2'],
    ['2026-12-30', '1002', 'sh2'],
    ['2026-12-30', '1004', 'sh6'],
    ['2026-12-30', '1005', 'sh4'],
    ['2026-12-31', '1001', 'sh1'],
    ['2026-12-31', '1002', 'sh2'],
    ['2026-12-31', '1003', 'sh3'],
    ['2026-12-31', '1004', 'sh1'],
    ['2027-01-01', '1001', 'sh5'],
    ['2027-01-01', '1002', 'sh1'],
    ['2027-01-01', '1003', 'sh5'],
    ['2027-01-01', '1004', 'sh2'],
    ['2027-01-01', '1005', 'sh4'],
    ['2027-01-02', '1001', 'sh2'],
    ['2027-01-02', '1002', 'sh2'],
    ['2027-01-02', '1003', 'sh6'],
    ['2027-01-02', '1004', 'sh1'],
    ['2027-01-03', '1001', 'sh1'],
    ['2027-01-03', '1002', 'sh1'],
    ['2027-01-03', '1003', 'sh2'],
    ['2027-01-03', '1004', 'sh6'],
    ['2027-01-03', '1005', 'sh5'],
    ['2027-01-04', '1001', 'sh6'],
    ['2027-01-04', '1002', 'sh2'],
    ['2027-01-04', '1003', 'sh3']
  ]
  return rows.map(([workDate, seatId, shiftId], index) => {
    const seat = seats.find((item) => item.id === seatId)!
    const shift = SEED_Shifts.find((item) => item.id === shiftId)!
    return {
      id: `sc${index + 1}`,
      workDate,
      seatId,
      seatName: seat.name,
      seatNo: seat.seatNo,
      extension: seat.extension,
      shiftId,
      shiftName: shift.name,
      startTime: shift.startTime,
      endTime: shift.endTime,
      remark: ''
    }
  })
})()

/* ---------- 禁呼时段 ---------- */
const SEED_QuietPeriods: DemoQuietPeriod[] = [
  { id: 'q1', startTime: '22:00', endTime: '08:00', enabled: true, createTime: '2026-11-18 10:00:00', updateTime: '2026-12-20 09:10:00' },
  { id: 'q2', startTime: '12:00', endTime: '14:00', enabled: true, createTime: '2026-11-18 10:05:00', updateTime: '2026-12-20 09:12:00' },
  { id: 'q3', startTime: '20:00', endTime: '21:00', enabled: false, createTime: '2026-11-19 11:00:00', updateTime: '2026-12-18 15:30:00' },
  { id: 'q4', startTime: '00:00', endTime: '06:00', enabled: true, createTime: '2026-11-19 11:10:00', updateTime: '2026-12-19 10:00:00' },
  { id: 'q5', startTime: '09:00', endTime: '09:30', enabled: false, createTime: '2026-11-20 09:20:00', updateTime: '2026-12-15 14:20:00' },
  { id: 'q6', startTime: '23:00', endTime: '07:00', enabled: true, createTime: '2026-11-20 09:30:00', updateTime: '2026-12-21 16:40:00' }
]

/** 当前是否落在某个已启用的禁呼时段内（起点晚于终点视为跨零点） */
function quietNowResult() {
  const pad = (n: number) => String(n).padStart(2, '0')
  const current = `${pad(new Date().getHours())}:${pad(new Date().getMinutes())}`
  const hit = S().quietPeriods.find((period) => {
    if (!period.enabled) return false
    const start = String(period.startTime).slice(0, 5)
    const end = String(period.endTime).slice(0, 5)
    return start <= end ? current >= start && current < end : current >= start || current < end
  })
  return { quiet: Boolean(hit), period: hit ?? null }
}

/* ---------- 外呼拦截记录 ---------- */
const SEED_InterceptLogs: DemoInterceptLog[] = [
  { id: 'il1', phone: '138****2345', scene: '预测式外呼', ruleType: '禁呼名单', ruleLevel: '强拦截', allowed: false, reason: '命中禁呼名单', operator: '系统', taskId: 'o1', createTime: '2026-12-29 08:12:33' },
  { id: 'il2', phone: '138****7120', scene: 'IVR 回访', ruleType: '频次限制', ruleLevel: '提示', allowed: true, reason: '今日第 1 次呼叫，未超频', operator: '系统', taskId: 'o2', createTime: '2026-12-29 08:20:05' },
  { id: 'il3', phone: '139****8876', scene: '人工外呼', ruleType: '黑名单', ruleLevel: '强拦截', allowed: false, reason: '客户标记为拒接', operator: '王演示', taskId: '', createTime: '2026-12-29 08:47:19' },
  { id: 'il4', phone: '137****5543', scene: '预测式外呼', ruleType: '禁呼时段', ruleLevel: '强拦截', allowed: false, reason: '当前处于午间禁呼时段', operator: '系统', taskId: 'o3', createTime: '2026-12-29 12:30:41' },
  { id: 'il5', phone: '136****9901', scene: 'IVR 通知', ruleType: '白名单', ruleLevel: '放行', allowed: true, reason: 'VIP 客户优先通道', operator: '李体验', taskId: '', createTime: '2026-12-29 13:15:22' },
  { id: 'il6', phone: '135****6622', scene: '预测式外呼', ruleType: '频次限制', ruleLevel: '强拦截', allowed: false, reason: '该号码今日已被呼叫 3 次', operator: '系统', taskId: 'o1', createTime: '2026-12-29 14:02:58' },
  { id: 'il7', phone: '134****3311', scene: '人工外呼', ruleType: '黑名单', ruleLevel: '提示', allowed: true, reason: '曾投诉但已解除标记', operator: '张接听', taskId: '', createTime: '2026-12-29 15:11:07' },
  { id: 'il8', phone: '133****7788', scene: 'IVR 回访', ruleType: '禁呼名单', ruleLevel: '强拦截', allowed: false, reason: '命中行业共享禁呼库', operator: '系统', taskId: 'o2', createTime: '2026-12-29 16:25:36' },
  { id: 'il9', phone: '132****2299', scene: '预测式外呼', ruleType: '黑名单', ruleLevel: '提示', allowed: true, reason: '标记已过期自动放行', operator: '系统', taskId: 'o4', createTime: '2026-12-29 17:03:44' },
  { id: 'il10', phone: '131****4455', scene: '人工外呼', ruleType: '白名单', ruleLevel: '放行', allowed: true, reason: '客户主动要求回电', operator: '刘回访', taskId: '', createTime: '2026-12-29 18:12:19' },
  { id: 'il11', phone: '130****8866', scene: 'IVR 通知', ruleType: '禁呼时段', ruleLevel: '强拦截', allowed: false, reason: '夜间禁呼时段禁止外呼', operator: '系统', taskId: 'o5', createTime: '2026-12-29 22:31:08' },
  { id: 'il12', phone: '158****1278', scene: '预测式外呼', ruleType: '频次限制', ruleLevel: '提示', allowed: true, reason: '间隔超过 2 小时，允许重试', operator: '系统', taskId: 'o3', createTime: '2026-12-28 09:44:52' },
  { id: 'il13', phone: '159****3300', scene: '人工外呼', ruleType: '禁呼名单', ruleLevel: '强拦截', allowed: false, reason: '客户已明确要求不再联系', operator: '陈值班', taskId: '', createTime: '2026-12-28 11:28:15' },
  { id: 'il14', phone: '186****7543', scene: 'IVR 回访', ruleType: '黑名单', ruleLevel: '放行', allowed: true, reason: '号码不在任何限制库中', operator: '李体验', taskId: '', createTime: '2026-12-28 15:36:27' }
]

/* ---------- 平台租户与审计 ---------- */
const SEED_Tenants: DemoTenant[] = [
  { id: 'T0000', tenantCode: 'DEMO', tenantName: '演示租户（平台自建）', domain: 'demo.callcenter.example.com', contactName: '心飞', contactPhone: '138****0000', address: '湖北省武汉市洪山区光谷大道', accountNumber: 2000, expireTime: 1893456000000, enabled: 1, createTime: 1761696000000, seatCount: 5, skillCount: 3, didCount: 4, trunkCount: 12, platform: true, source: 'PLATFORM' },
  { id: 'T10001', tenantCode: 'T10001', tenantName: '武汉智联物业', domain: 'zhilian.callcenter.example.com', contactName: '刘经理', contactPhone: '138****0101', address: '湖北省武汉市江岸区解放大道', accountNumber: 50, expireTime: 1793635200000, enabled: 1, createTime: 1766966400000, seatCount: 12, skillCount: 4, didCount: 6, trunkCount: 2, platform: null, source: 'CORE' },
  { id: 'T10002', tenantCode: 'T10002', tenantName: '湖北恒信商贸', domain: 'hengxin.callcenter.example.com', contactName: '周主管', contactPhone: '138****0202', address: '湖北省武汉市硚口区汉正街', accountNumber: 30, expireTime: 1796227200000, enabled: 1, createTime: 1767225600000, seatCount: 8, skillCount: 2, didCount: 3, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10003', tenantCode: 'T10003', tenantName: '江城家政服务', domain: 'jiangcheng.callcenter.example.com', contactName: '赵店长', contactPhone: '138****0303', address: '湖北省武汉市武昌区中南路', accountNumber: 20, expireTime: 1798819200000, enabled: 1, createTime: 1767571200000, seatCount: 6, skillCount: 2, didCount: 2, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10004', tenantCode: 'T10004', tenantName: '襄阳快运物流', domain: 'xiangyang.callcenter.example.com', contactName: '钱调度', contactPhone: '138****0404', address: '湖北省襄阳市樊城区长虹路', accountNumber: 40, expireTime: 1801411200000, enabled: 1, createTime: 1767830400000, seatCount: 10, skillCount: 3, didCount: 4, trunkCount: 2, platform: null, source: 'CORE' },
  { id: 'T10005', tenantCode: 'T10005', tenantName: '宜昌康泰大药房', domain: 'kangtai.callcenter.example.com', contactName: '孙药师', contactPhone: '138****0505', address: '湖北省宜昌市西陵区云集路', accountNumber: 15, expireTime: 1804003200000, enabled: 0, createTime: 1768176000000, seatCount: 4, skillCount: 1, didCount: 2, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10006', tenantCode: 'T10006', tenantName: '黄石永兴机械厂', domain: 'yongxing.callcenter.example.com', contactName: '吴主任', contactPhone: '138****0606', address: '湖北省黄石市下陆区杭州西路', accountNumber: 12, expireTime: 1806595200000, enabled: 1, createTime: 1768521600000, seatCount: 3, skillCount: 1, didCount: 1, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10007', tenantCode: 'T10007', tenantName: '孝感友邦电器', domain: 'youbang.callcenter.example.com', contactName: '郑客服', contactPhone: '138****0707', address: '湖北省孝感市孝南区城站路', accountNumber: 25, expireTime: 1809187200000, enabled: 1, createTime: 1768867200000, seatCount: 7, skillCount: 2, didCount: 3, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10008', tenantCode: 'T10008', tenantName: '荆州顺达汽配', domain: 'shunda.callcenter.example.com', contactName: '冯老板', contactPhone: '138****0808', address: '湖北省荆州市沙市区北京中路', accountNumber: 18, expireTime: 1811779200000, enabled: 1, createTime: 1769212800000, seatCount: 5, skillCount: 1, didCount: 2, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10009', tenantCode: 'T10009', tenantName: '十堰绿源农产品', domain: 'lvyuan.callcenter.example.com', contactName: '何场长', contactPhone: '138****0909', address: '湖北省十堰市张湾区车城路', accountNumber: 10, expireTime: 1814371200000, enabled: 0, createTime: 1769558400000, seatCount: 2, skillCount: 1, didCount: 1, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10010', tenantCode: 'T10010', tenantName: '荆门宏图教育', domain: 'hongtu.callcenter.example.com', contactName: '许老师', contactPhone: '138****1010', address: '湖北省荆门市东宝区象山大道', accountNumber: 22, expireTime: 1816963200000, enabled: 1, createTime: 1769904000000, seatCount: 9, skillCount: 2, didCount: 3, trunkCount: 1, platform: null, source: 'CORE' },
  { id: 'T10011', tenantCode: 'T10011', tenantName: '随州丰源食品', domain: 'fengyuan.callcenter.example.com', contactName: '曹经理', contactPhone: '138****1111', address: '湖北省随州市曾都区青年路', accountNumber: 16, expireTime: 1819555200000, enabled: 1, createTime: 1770249600000, seatCount: 6, skillCount: 1, didCount: 2, trunkCount: 1, platform: null, source: 'CORE' }
]

const SEED_Audits: DemoAudit[] = [
  { id: 'a1', operatorId: '1', operatorLogin: 'admin', sourceTenant: 'DEMO', targetTenant: 'T10001', action: 'ENTER_TENANT', reason: '处理工单答疑', detail: '进入租户后台排查坐席登录问题', tokenFingerprint: 'fp_8f2c1d', expireTime: '2026-12-29 20:00:00', createTime: '2026-12-29 18:00:00' },
  { id: 'a2', operatorId: '1', operatorLogin: 'admin', sourceTenant: 'DEMO', targetTenant: 'T10002', action: 'UPDATE_QUOTA', reason: '客户续费扩容', detail: '账号数 20 调整为 30，到期时间顺延', expireTime: null, createTime: '2026-12-28 11:20:30' },
  { id: 'a3', operatorId: '2001', operatorLogin: 'super_admin', sourceTenant: 'DEMO', targetTenant: 'T10005', action: 'DISABLE_TENANT', reason: '欠费超 30 天', detail: '停用前已电话通知客户联系人', expireTime: null, createTime: '2026-12-27 15:45:12' },
  { id: 'a4', operatorId: '1', operatorLogin: 'admin', sourceTenant: 'DEMO', targetTenant: 'T10003', action: 'ENABLE_TENANT', reason: '试用期转正', detail: '由试用切换为正式租户', expireTime: null, createTime: '2026-12-26 09:10:05' },
  { id: 'a5', operatorId: '1', operatorLogin: 'admin', sourceTenant: 'DEMO', targetTenant: 'T10004', action: 'ENTER_TENANT', reason: '培训交付', detail: '现场交付时临时进入后台配置技能组', tokenFingerprint: 'fp_71ab90', expireTime: '2026-12-25 22:30:00', createTime: '2026-12-25 18:30:00' },
  { id: 'a6', operatorId: '2', operatorLogin: 'ops_li', sourceTenant: 'DEMO', targetTenant: 'T10009', action: 'DISABLE_TENANT', reason: '违反服务条款', detail: '多次收到骚扰投诉后停用', expireTime: null, createTime: '2026-12-24 16:22:41' },
  { id: 'a7', operatorId: '2001', operatorLogin: 'super_admin', sourceTenant: 'DEMO', targetTenant: 'T10007', action: 'UPDATE_QUOTA', reason: '新增分机', detail: '坐席账号数 5 调整为 7', expireTime: null, createTime: '2026-12-23 10:05:18' },
  { id: 'a8', operatorId: '1', operatorLogin: 'admin', sourceTenant: 'DEMO', targetTenant: 'T10010', action: 'ENTER_TENANT', reason: '活动支持', detail: '双十二活动期间临时进场值守', tokenFingerprint: 'fp_c41d77', expireTime: '2026-12-22 23:59:00', createTime: '2026-12-22 20:00:00' },
  { id: 'a9', operatorId: '2', operatorLogin: 'ops_li', sourceTenant: 'DEMO', targetTenant: 'T10006', action: 'ENABLE_TENANT', reason: '续费完成', detail: '恢复已停用账号的登录权限', expireTime: null, createTime: '2026-12-21 14:33:56' },
  { id: 'a10', operatorId: '1', operatorLogin: 'admin', sourceTenant: 'DEMO', targetTenant: 'T10011', action: 'ENTER_TENANT', reason: '季度回访', detail: '远程查看客户使用情况并收集反馈', tokenFingerprint: 'fp_3e90b2', expireTime: '2026-12-20 12:00:00', createTime: '2026-12-20 09:30:00' }
]

/** 平台审计追加一条；演示站人工台手动写审计，保证审计列表能持续看到新动作 */
function pushAudit(row: Omit<DemoAudit, 'id' | 'createTime'>) {
  S().audits.unshift({ ...row, id: nextId('a'), createTime: now() })
  commitNow()
}

/**
 * 操作日志追加一条：与 pushAudit 分开——审计只记租户后台的人工动作（进入/启停/配额），
 * 业务写接口的留痕进操作日志表，操作日志页（/system/log）能持续看到新动作。
 * <br/>serverName/methodClass 由调用方按域传入，避免公共 helper 写死某个服务。
 */
function pushOperateLog(
  row: Omit<DemoOperateLog, 'id' | 'createTime' | 'serverName' | 'methodClass'>,
  controller: { serverName: string; methodClass: string }
) {
  S().operateLogs.unshift({
    operName: 'admin',
    operIp: '192.168.20.88',
    clientCode: 'CALLCENTER',
    status: 0,
    ...row,
    ...controller,
    id: nextId('ol'),
    createTime: now()
  })
  commitNow()
}

/** 顶栏当前租户：取平台租户；没有就退回第一条，保证 platform 恒为 true */
function currentTenantRow(): DemoTenant {
  const first = S().tenants.find((item) => item.platform) ?? S().tenants[0]
  return { ...first, platform: true }
}

/* ---------- 接口监控（日志服务） ---------- */
const DEMO_MONITOR_SERVERS: Array<{ name: string; location: string }> = [
  { name: 'itxinfei-callcenter-log', location: '日志服务：操作日志 / 通话记录 / 质检抽检' },
  { name: 'itxinfei-callcenter-system', location: '底座：租户 / 组织 / 参数 / 字典' }
]

/**
 * 接口树层级固定：服务 → 分组(tag) → 请求方式(method) → 接口路径(叶子)。
 * <br/>
 * 顶层节点 name 必须等于服务名，页面按它过滤出当前服务分支。
 */
type MonitorTreeNodeLike = { name: string; children?: MonitorTreeNodeLike[] }

const DEMO_MONITOR_TREE: MonitorTreeNodeLike[] = [
  {
    name: 'itxinfei-callcenter-log',
    children: [
      {
        name: '操作日志',
        children: [
          { name: 'GET', children: [{ name: '/log/operate/list' }, { name: '/log/operate/detail/{id}' }] },
          { name: 'DELETE', children: [{ name: '/log/operate/delete' }] }
        ]
      },
      {
        name: '通话记录',
        children: [
          { name: 'GET', children: [{ name: '/cdr/page' }, { name: '/cdr/export' }, { name: '/cdr/{id}' }] },
          { name: 'POST', children: [{ name: '/cdr/annotate' }] }
        ]
      },
      {
        name: '监控设置',
        children: [
          { name: 'GET', children: [{ name: '/monitor/setting/servers' }, { name: '/monitor/setting/monitors' }] },
          { name: 'POST', children: [{ name: '/monitor/setting/save-setup' }, { name: '/monitor/setting/save-param' }] }
        ]
      }
    ]
  },
  {
    name: 'itxinfei-callcenter-system',
    children: [
      {
        name: '租户管理',
        children: [
          { name: 'GET', children: [{ name: '/platform/tenant/page' }, { name: '/tenant/current' }, { name: '/tenant/quota' }] },
          { name: 'POST', children: [{ name: '/core/tenant/add' }] },
          { name: 'PUT', children: [{ name: '/platform/tenant/{code}/quota' }] }
        ]
      },
      {
        name: '组织与权限',
        children: [
          { name: 'GET', children: [{ name: '/core/user/page' }, { name: '/core/function/listMenuTree' }] },
          { name: 'POST', children: [{ name: '/core/role/add' }, { name: '/core/function/add' }] }
        ]
      },
      {
        name: '参数与字典',
        children: [
          { name: 'GET', children: [{ name: '/core/param/list' }, { name: '/core/dict/list' }] },
          { name: 'PUT', children: [{ name: '/core/param/update' }] }
        ]
      }
    ]
  }
]

const SEED_MonitorSetups: DemoMonitorSetup[] = [
  { id: 'ms1', server: 'itxinfei-callcenter-log', path: '/cdr/page', tag: '通话记录', method: 'GET', isMonitor: 1, code: '0,200', execJs: '' },
  { id: 'ms2', server: 'itxinfei-callcenter-log', path: '/log/operate/list', tag: '操作日志', method: 'GET', isMonitor: 1, code: '0', execJs: '' },
  { id: 'ms3', server: 'itxinfei-callcenter-log', path: '/monitor/setting/save-setup', tag: '监控设置', method: 'POST', isMonitor: 1, code: '0', execJs: 'if (!response.data?.data) { throw new Error("保存失败") }' },
  { id: 'ms4', server: 'itxinfei-callcenter-log', path: '/cdr/export', tag: '通话记录', method: 'GET', isMonitor: 0, code: '', execJs: '' },
  { id: 'ms5', server: 'itxinfei-callcenter-system', path: '/platform/tenant/page', tag: '租户管理', method: 'GET', isMonitor: 1, code: '0', execJs: '' },
  { id: 'ms6', server: 'itxinfei-callcenter-system', path: '/core/tenant/add', tag: '租户管理', method: 'POST', isMonitor: 1, code: '0', execJs: '' },
  { id: 'ms7', server: 'itxinfei-callcenter-system', path: '/core/param/list', tag: '参数与字典', method: 'GET', isMonitor: 1, code: '0', execJs: '' },
  { id: 'ms8', server: 'itxinfei-callcenter-system', path: '/core/param/update', tag: '参数与字典', method: 'PUT', isMonitor: 1, code: '0', execJs: '' }
]

const SEED_MonitorParams: DemoMonitorParam[] = [
  { id: 'mp1', server: 'itxinfei-callcenter-log', path: '/cdr/page', method: 'GET', type: 'query', name: 'pageNum', value: '1' },
  { id: 'mp2', server: 'itxinfei-callcenter-log', path: '/cdr/page', method: 'GET', type: 'query', name: 'pageSize', value: '20' },
  { id: 'mp3', server: 'itxinfei-callcenter-log', path: '/cdr/page', method: 'GET', type: 'header', name: 'Authorization', value: 'Bearer demo-token' },
  { id: 'mp4', server: 'itxinfei-callcenter-log', path: '/log/operate/list', method: 'GET', type: 'query', name: 'title', value: '导出' },
  { id: 'mp5', server: 'itxinfei-callcenter-log', path: '/log/operate/list', method: 'GET', type: 'query', name: 'businessType', value: 'EXPORT' },
  { id: 'mp6', server: 'itxinfei-callcenter-log', path: '/monitor/setting/save-setup', method: 'POST', type: 'body', name: 'server', value: 'itxinfei-callcenter-log' },
  { id: 'mp7', server: 'itxinfei-callcenter-log', path: '/monitor/setting/save-setup', method: 'POST', type: 'body', name: 'path', value: '/cdr/page' },
  { id: 'mp8', server: 'itxinfei-callcenter-log', path: '/monitor/setting/save-setup', method: 'POST', type: 'header', name: 'server', value: 'itxinfei-callcenter-log' },
  { id: 'mp9', server: 'itxinfei-callcenter-system', path: '/platform/tenant/page', method: 'GET', type: 'query', name: 'pageNum', value: '1' },
  { id: 'mp10', server: 'itxinfei-callcenter-system', path: '/platform/tenant/page', method: 'GET', type: 'query', name: 'tenantName', value: '武汉' },
  { id: 'mp11', server: 'itxinfei-callcenter-system', path: '/core/param/list', method: 'GET', type: 'query', name: 'code', value: 'ITXINFEI_CALLCENTER_' },
  { id: 'mp12', server: 'itxinfei-callcenter-system', path: '/core/param/update', method: 'PUT', type: 'body', name: 'id', value: 'sp7' }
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
    userId: demoSeatUserMap[s.id] ?? '',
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

/* =====================================================================
 * 演示扩展域：模块级内存态（刷新页面即复位），不写 localStorage。
 * 用途：按钮级写接口在演示环境给出真实可见反馈，又不改 store.ts 的持久化口径。
 * 种子口径与既有 SEED_* 一致：姓名用「演示/体验」，手机号打码，列表凑够首屏。
 * ===================================================================== */

const DEMO_RESOURCE_CONTROLLER = { serverName: 'itixinfei-callcenter-resource', methodClass: 'com.itxinfei.callcenter.resource.controller.ResourceController' }
const DEMO_ASTER_CONTROLLER = { serverName: 'itixinfei-callcenter-aster', methodClass: 'com.itxinfei.callcenter.aster.controller.AsterController' }
const DEMO_SYSTEM_CONTROLLER = { serverName: 'itixinfei-callcenter-system', methodClass: 'com.itxinfei.callcenter.system.controller.SystemController' }
const DEMO_VOICE_CONTROLLER = { serverName: 'itixinfei-callcenter-resource', methodClass: 'com.itxinfei.callcenter.resource.controller.VoiceController' }
const DEMO_SEAT_CONTROLLER = { serverName: 'itixinfei-callcenter-auth', methodClass: 'com.itixinfei.callcenter.auth.controller.SeatController' }
const DEMO_LOG_CONTROLLER = { serverName: 'itixinfei-callcenter-log', methodClass: 'com.itixinfei.callcenter.log.controller.CdrController' }

/** 号码脱敏：前三后二，中间打星（与后端 mask 同口径） */
function maskPhoneOf(phone: unknown): string {
  const digits = normalizePhone(phone)
  return digits.length >= 7 ? `${digits.slice(0, 3)}****${digits.slice(-2)}` : `${digits.slice(0, 2)}****`
}

/* ---------- 语音文件（技能组排队音 / 转坐席音 / IVR 放音） ---------- */
let demoVoiceFiles: Array<Record<string, unknown>> = [
  { id: '3001', name: '排队提示-欢迎来电', fileId: 'v3001', duration: 3200, format: 'wav', purpose: 1, enabled: true },
  { id: '3002', name: '排队提示-请稍候', fileId: 'v3002', duration: 2100, format: 'wav', purpose: 1, enabled: true },
  { id: '3003', name: '转坐席-正在为您转接', fileId: 'v3003', duration: 1800, format: 'wav', purpose: 2, enabled: true },
  { id: '3004', name: 'IVR-欢迎词', fileId: 'v3004', duration: 5200, format: 'wav', purpose: 3, enabled: true },
  { id: '3005', name: '停用示例-不再参与选择', fileId: 'v3005', duration: 900, format: 'mp3', purpose: 1, enabled: false }
]
let demoVoiceFileSeq = 3005


/* ---------- 号码（type 1 主叫显号 / 2 被叫显号） ---------- */
let demoNumbers: Array<Record<string, unknown>> = [
  { id: 'n001', phone: '022-58561234', type: 1, area: '天津', trunkId: 't301', enabled: true },
  { id: 'n002', phone: '022-58561235', type: 1, area: '天津', trunkId: 't302', enabled: true },
  { id: 'n003', phone: '022-58561236', type: 1, area: '天津', trunkId: 't303', enabled: true },
  { id: 'n004', phone: '022-58561237', type: 1, area: '天津', trunkId: 't304', enabled: false },
  { id: 'n005', phone: '022-58560101', type: 2, area: '天津', trunkId: 't305', enabled: true },
  { id: 'n006', phone: '022-58560102', type: 2, area: '天津', trunkId: 't306', enabled: true },
  { id: 'n007', phone: '022-58560103', type: 1, area: '天津', trunkId: 't307', enabled: true },
  { id: 'n008', phone: '010-66880011', type: 1, area: '北京', trunkId: 't308', enabled: true },
  { id: 'n009', phone: '010-66880012', type: 2, area: '北京', trunkId: 't309', enabled: true },
  { id: 'n010', phone: '022-58560104', type: 2, area: '天津', trunkId: 't310', enabled: false },
  { id: 'n011', phone: '022-58560105', type: 1, area: '天津', trunkId: 't311', enabled: true },
  { id: 'n012', phone: '022-58560106', type: 1, area: '天津', trunkId: 't312', enabled: true }
]

/* ---------- DID 归属：号码进来后按这条决定走哪条中继、哪个路由 ---------- */
let demoDids: Array<Record<string, unknown>> = [
  { id: 'd001', phone: '02258561234', trunkId: 't301', routeId: 'r1', description: '总机默认进售前咨询组', enabled: true },
  { id: 'd002', phone: '02258561235', trunkId: 't302', routeId: 'r5', description: 'VIP 客户专线直连坐席', enabled: true },
  { id: 'd003', phone: '02258561236', trunkId: 't303', routeId: 'r2', description: '夜间值班组', enabled: true },
  { id: 'd004', phone: '02258561237', trunkId: 't304', routeId: null, description: '停用以防误接入', enabled: false },
  { id: 'd005', phone: '02258560101', trunkId: 't305', routeId: 'r1', description: '售后支持组', enabled: true },
  { id: 'd006', phone: '02258560102', trunkId: 't306', routeId: 'r1', description: '售后支持组', enabled: true },
  { id: 'd007', phone: '02258560103', trunkId: 't307', routeId: 'r3', description: '欠费提醒 IVR', enabled: true },
  { id: 'd008', phone: '01066880011', trunkId: 't308', routeId: 'r4', description: '北京呼入转外呼中继', enabled: true },
  { id: 'd009', phone: '01066880012', trunkId: 't309', routeId: 'r4', description: '北京呼入转外呼中继', enabled: false },
  { id: 'd010', phone: '02258560104', trunkId: 't310', routeId: 'r6', description: '新装引导 IVR', enabled: true },
  { id: 'd011', phone: '02258560105', trunkId: 't311', routeId: 'r7', description: '回访组专用', enabled: true },
  { id: 'd012', phone: '02258560106', trunkId: 't312', routeId: 'r1', description: '备用进线', enabled: true }
]

/* ---------- 路由：routeNum 命中优先，其次按 type + level 取最优 ---------- */
let demoRoutes: Array<Record<string, unknown>> = [
  { id: 'r1', name: '默认呼入路由', routeNum: '', type: 1, level: 9, scheduleId: null, routeType: 4, routeValue: '2001', description: '未命中专用号段时进售前咨询组', enabled: true },
  { id: 'r2', name: '夜间值班路由', routeNum: '', type: 1, level: 9, scheduleId: 's11', routeType: 4, routeValue: '2002', description: '排班到夜间时段改派值班组', enabled: true },
  { id: 'r3', name: '欠费提醒 IVR', routeNum: '', type: 1, level: 5, scheduleId: null, routeType: 6, routeValue: 'f3', description: '欠费客户进自助查询', enabled: true },
  { id: 'r4', name: '默认呼出路由', routeNum: '', type: 2, level: 1, scheduleId: null, routeType: 2, routeValue: 't301', description: '外呼统一走移动中继', enabled: true },
  { id: 'r5', name: 'VIP 直连坐席', routeNum: '02258561235', type: 1, level: 1, scheduleId: null, routeType: 1, routeValue: '8002', description: 'VIP 号码不排队直接到坐席 8002', enabled: true },
  { id: 'r6', name: '新装引导 IVR', routeNum: '', type: 1, level: 6, scheduleId: null, routeType: 6, routeValue: 'f4', description: '宽带新装自助登记', enabled: true },
  { id: 'r7', name: '回访组路由', routeNum: '02258560105', type: 1, level: 2, scheduleId: null, routeType: 4, routeValue: '2003', description: '回访号线直进回访组', enabled: true },
  { id: 'r8', name: '放音公告路由', routeNum: '', type: 1, level: 8, scheduleId: null, routeType: 5, routeValue: 'v3004', description: '非工作时间播放公告', enabled: true },
  { id: 'r9', name: 'SIP 对接路由', routeNum: '', type: 2, level: 2, scheduleId: null, routeType: 3, routeValue: 'sip:gateway@192.168.20.88', description: '对端 SIP 网关直连', enabled: false },
  { id: 'r10', name: '会员活动 IVR', routeNum: '13911112222', type: 1, level: 1, scheduleId: null, routeType: 6, routeValue: 'f1', description: '陈先生专线走会员流程', enabled: true }
]


/* ---------- IVR 流程编排（status 是 boolean：true 启用） ---------- */
const demoIvrFlowNodes = (codes: Array<[string, string, string, string]>): Array<Record<string, unknown>> =>
  codes.map(([code, name, type, nextNode]) => (nextNode ? { code, name, type, nextNode } : { code, name, type }))
let demoIvrFlows: Array<Record<string, unknown>> = [
  {
    id: 'f1', routeCode: 'IVR-MEMBER', routeName: '会员咨询流程', callingReg: '', calledReg: '', process: 1, priority: 1, status: true, type: 1,
    updateTime: '2026-12-20 14:20:00', createTime: '2026-11-18 10:02:00',
    flow: demoIvrFlowNodes([['start', '开始', 'start', 'menu'], ['menu', '自助菜单', 'menu', 'queue'], ['queue', '转技能组', 'queue', 'end'], ['end', '结束', 'end', '']])
  },
  {
    id: 'f2', routeCode: 'IVR-REPAIR', routeName: '售后报修流程', callingReg: '', calledReg: '', process: 1, priority: 2, status: true, type: 1,
    updateTime: '2026-12-18 09:10:00', createTime: '2026-11-20 15:40:00',
    flow: demoIvrFlowNodes([['start', '开始', 'start', 'collect'], ['collect', '采集故障描述', 'collect', 'queue'], ['queue', '转售后支持组', 'queue', 'end'], ['end', '结束', 'end', '']])
  },
  {
    id: 'f3', routeCode: 'IVR-ARREARS', routeName: '欠费提醒流程', callingReg: '', calledReg: '', process: 2, priority: 3, status: false, type: 1,
    updateTime: '2026-12-12 16:45:00', createTime: '2026-11-25 11:11:00',
    flow: demoIvrFlowNodes([['start', '开始', 'start', 'play'], ['play', '播放欠费金额', 'play', 'menu'], ['menu', '自助缴费引导', 'menu', 'end'], ['end', '结束', 'end', '']])
  },
  {
    id: 'f4', routeCode: 'IVR-NEWINSTALL', routeName: '宽带新装引导', callingReg: '', calledReg: '', process: 1, priority: 4, status: true, type: 1,
    updateTime: '2026-12-08 13:05:00', createTime: '2026-12-01 09:30:00',
    flow: demoIvrFlowNodes([['start', '开始', 'start', 'collect'], ['collect', '采集地址与套餐', 'collect', 'end'], ['end', '结束', 'end', '']])
  }
]

/* ---------- 号码池与成员（type 1 随机 / 2 轮询） ---------- */
let demoPools: Array<Record<string, unknown>> = [
  { id: 'p501', name: '主叫显号池', type: 1, description: '外呼时按权重轮换的主叫号码', enabled: true },
  { id: 'p502', name: '被叫显号池', type: 2, description: '呼入时对外展示的固话号码', enabled: true },
  { id: 'p503', name: '备用显号池', type: 1, description: '主线路故障时切换使用', enabled: false }
]
let demoPoolMembers: Record<string, Array<Record<string, unknown>>> = {
  p501: [
    { numberId: 'n701', phone: '022-58560101', type: 1, area: '天津', weight: 60, enabled: true },
    { numberId: 'n702', phone: '022-58560102', type: 1, area: '天津', weight: 40, enabled: true },
    { numberId: 'n703', phone: '022-58560107', type: 1, area: '天津', weight: 20, enabled: true }
  ],
  p502: [
    { numberId: 'n801', phone: '022-58560201', type: 2, area: '天津', weight: 100, enabled: true },
    { numberId: 'n802', phone: '022-58560202', type: 2, area: '天津', weight: 50, enabled: true }
  ],
  p503: [
    { numberId: 'n707', phone: '022-58560108', type: 1, area: '天津', weight: 10, enabled: true }
  ]
}
const poolCursor: Record<string, number> = {}

/* ---------- 禁呼人工覆盖（mode allow 放行 / block 拉黑；effect single 单次 / day 当日 / permanent 长期） ---------- */
let demoDncOverrides: Array<Record<string, unknown>> = [
  { id: 'ov1', phone: '13911112222', mode: 'allow', effect: 'permanent', expireTime: '', createTime: '2026-12-01 10:00:00' },
  { id: 'ov2', phone: '13755556666', mode: 'allow', effect: 'day', expireTime: '2026-12-30 23:59:59', createTime: '2026-12-30 08:20:00' },
  { id: 'ov3', phone: '18633334444', mode: 'block', effect: 'single', expireTime: '', createTime: '2026-12-28 14:10:00' },
  { id: 'ov4', phone: '13800001234', mode: 'block', effect: 'permanent', expireTime: '', createTime: '2026-11-30 16:05:00' },
  { id: 'ov5', phone: '13699990000', mode: 'allow', effect: 'day', expireTime: '2026-12-31 23:59:59', createTime: '2026-12-31 09:40:00' },
  { id: 'ov6', phone: '15977778888', mode: 'block', effect: 'single', expireTime: '', createTime: '2026-12-26 11:15:00' }
]

/* ---------- 录音转写（status 0 待转写 / 1 成功 / 2 失败） ---------- */
let demoTranscripts: Array<Record<string, unknown>> = [
  { id: 't90001', callId: '90001', fileId: 'rec-90001', engine: 'demo-asr', status: 1, textContent: '客户：咨询融合套餐资费。坐席：为您介绍当前 129 元档……', sentenceCount: 12, durationSeconds: 382, costMs: 1820, errorMsg: '', retryCount: 0, createTime: '2026-12-02 09:19:10', updateTime: '2026-12-02 09:20:30' },
  { id: 't90004', callId: '90004', fileId: 'rec-90004', engine: 'demo-asr', status: 0, textContent: '', sentenceCount: 0, durationSeconds: 147, costMs: 0, errorMsg: '排队中，尚未触发转写', retryCount: 0, createTime: '2026-12-02 09:35:00', updateTime: '2026-12-02 09:35:00' },
  { id: 't90006', callId: '90006', fileId: 'rec-90006', engine: 'demo-asr', status: 2, textContent: '', sentenceCount: 0, durationSeconds: 446, costMs: 980, errorMsg: 'ASR 返回空结果（疑似留言信箱）', retryCount: 1, createTime: '2026-12-02 09:53:00', updateTime: '2026-12-02 09:55:20' }
]

/* ---------- TTS 批量预生成任务（轮询推进状态） ---------- */
let demoTtsTasks: Array<Record<string, unknown>> = []
let demoTtsTaskSeq = 0

/* ---------- 实时监控强制挂断黑名单（挂断后该会话从快照里消失） ---------- */
const demoHungUpChannels = new Set<string>()

/* ---------- 坐席绑定系统用户（SeedSeat 没这个字段，用内存映射补齐） ---------- */
const demoSeatUserMap: Record<string, string> = { '1001': '2001', '1002': '2002' }


/* ---------- 系统用户：新建后 pageUsers(loginId) 必须能查到，写接口才能走通 ---------- */
let demoSystemUsers: Array<Record<string, unknown>> = [
  { id: '2001', loginId: 'admin', nickName: '王演示', userName: '系统管理员', sex: '男', telephone: '138****0001', email: 'admin@itxinfei.cn', orgId: 'o1', postId: null, userType: 0, activationStatus: true, roleIds: 'r1', orgName: '心飞呼叫科技有限公司', postName: '', roleName: '超级管理员', onLine: 1, loginCount: 36, lastLoginTime: '2026-12-30 08:55:12', createTime: '2026-11-01 09:00:00' },
  { id: '2002', loginId: 'seat8001', nickName: '王演示', userName: '坐席8001', sex: '女', telephone: '139****0002', email: 'seat8001@itxinfei.cn', orgId: 'o11', postId: null, userType: 0, activationStatus: true, roleIds: 'r3', orgName: '坐席中心', postName: '', roleName: '坐席', onLine: 1, loginCount: 52, lastLoginTime: '2026-12-30 09:12:40', createTime: '2026-11-02 10:20:00' },
  { id: '2003', loginId: 'seat8002', nickName: '李体验', userName: '坐席8002', sex: '男', telephone: '137****0003', email: 'seat8002@itxinfei.cn', orgId: 'o11', postId: null, userType: 0, activationStatus: true, roleIds: 'r3', orgName: '坐席中心', postName: '', roleName: '坐席', onLine: 1, loginCount: 41, lastLoginTime: '2026-12-30 08:48:03', createTime: '2026-11-02 10:24:00' },
  { id: '2004', loginId: 'leader8003', nickName: '张接听', userName: '班组长8003', sex: '女', telephone: '136****0004', email: 'leader8003@itxinfei.cn', orgId: 'o11', postId: null, userType: 0, activationStatus: true, roleIds: 'r2', orgName: '坐席中心', postName: '', roleName: '班组长', onLine: 0, loginCount: 18, lastLoginTime: '2026-12-29 18:02:11', createTime: '2026-11-05 14:30:00' },
  { id: '2005', loginId: 'qa8004', nickName: '刘回访', userName: '质检员8004', sex: '男', telephone: '135****0005', email: 'qa8004@itxinfei.cn', orgId: 'o12', postId: null, userType: 0, activationStatus: true, roleIds: 'r2', orgName: '质检组', postName: '', roleName: '质检员', onLine: 0, loginCount: 9, lastLoginTime: '2026-12-28 17:40:55', createTime: '2026-11-06 09:15:00' },
  { id: '2006', loginId: 'ops8005', nickName: '陈值班', userName: '坐席8005', sex: '女', telephone: '134****0006', email: 'ops8005@itxinfei.cn', orgId: 'o11', postId: null, userType: 0, activationStatus: false, roleIds: 'r3', orgName: '坐席中心', postName: '', roleName: '坐席', onLine: 0, loginCount: 3, lastLoginTime: '2026-12-20 10:10:10', createTime: '2026-12-20 10:10:10' }
]
const demoUserRoles: Record<string, string[]> = {
  '2001': ['r1'], '2002': ['r3'], '2003': ['r3'], '2004': ['r2'], '2005': ['r2'], '2006': ['r3']
}

/* ---------- 角色（listTree 输出结构保持原样：r2 带两个子级） ---------- */
let demoRoles: Array<Record<string, unknown>> = [
  { id: 'r1', parentId: -1, alias: 'admin', name: '超级管理员', ancestorId: '0', isSysRole: 1, sort: 0, remark: '内置角色，不可删改', hasChildren: false },
  { id: 'r2', parentId: -1, alias: 'seat-leader', name: '坐席主管', ancestorId: '0', sort: 1, remark: '带班组与质检管理', hasChildren: true },
  { id: 'r21', parentId: 'r2', name: '班组长', ancestorId: '0,r2', sort: 1, hasChildren: false },
  { id: 'r22', parentId: 'r2', name: '质检员', ancestorId: '0,r2', sort: 2, hasChildren: false },
  { id: 'r3', parentId: -1, alias: 'seat', name: '坐席', ancestorId: '0', sort: 2, remark: '一线接听与外呼', hasChildren: false }
]

/* ---------- 组织机构 ---------- */
let demoOrgs: Array<Record<string, unknown>> = [
  { id: 'o1', parentId: 0, code: 'ITXINFEI', name: '心飞呼叫科技有限公司', ancestorId: '0', type: 1, sort: 1, headName: '王演示', hasChildren: true },
  { id: 'o11', parentId: 'o1', code: 'ITXINFEI-SEAT', name: '坐席中心', ancestorId: '0,o1', type: 2, sort: 1, headName: '李体验', hasChildren: false },
  { id: 'o12', parentId: 'o1', code: 'ITXINFEI-QA', name: '质检组', ancestorId: '0,o1', type: 2, sort: 2, headName: '张接听', hasChildren: false }
]

/* ---------- 字典类型 ---------- */
let demoDictTypes: Array<Record<string, unknown>> = [
  { id: 'dt1', dictTypeName: '禁呼来源', dictTypeCode: 'dnc_source', note: '黑名单号码的来源口径', delEnabled: true, isTree: false, sortNum: 1, hasChildren: true },
  { id: 'dt2', dictTypeName: '挂断原因', dictTypeCode: 'hangup_reason', note: '通话结束原因的归类', delEnabled: true, isTree: false, sortNum: 2, hasChildren: true },
  { id: 'dt3', dictTypeName: '语言种类', dictTypeCode: 'YYZL', note: '后端 @Dict 回填用的语言字典', delEnabled: true, isTree: false, sortNum: 3, hasChildren: false }
]

/* ---------- 角色已授权功能 / 顶部菜单（权限面板保存后回显） ---------- */
const demoRoleFunctions: Record<string, string[]> = {}
const demoRoleTopMenus: Record<string, string[]> = {}

/* ---------- 菜单功能点：listByParent 数据源（listMenuTree 仍走静态，保证左侧导航收敛不受影响） ---------- */
const DEMO_FUNCTION_ROOTS: Array<[string, string, string, number]> = [
  ['f0', '工作台', 'ITXINFEI_CALLCENTER_PAGE_DASHBOARD', 0],
  ['f1', '坐席与技能', 'ITXINFEI_CALLCENTER_CALL_SEAT_OPS', 1],
  ['f2', '线路与号码', 'ITXINFEI_CALLCENTER_CALL_RESOURCE', 2],
  ['f3', '外呼与触达', 'ITXINFEI_CALLCENTER_CALL_OUTBOUND', 3],
  ['f4', '记录与报表', 'ITXINFEI_CALLCENTER_CALL_RECORD', 4],
  ['f5', '质量与服务', 'ITXINFEI_CALLCENTER_CALL_QUALITY', 5],
  ['f6', 'IVR 编排', 'ITXINFEI_CALLCENTER_CALL_IVR', 6],
  ['f7', '智能体与 AI', 'ITXINFEI_CALLCENTER_CALL_AGENT_AI', 7],
  ['f8', '组织与账号', 'SYSTEM_USER', 8],
  ['f9', '系统配置', 'SYSTEM_DICT', 9]
]
const DEMO_FUNCTION_CHILDREN: Record<string, Array<[string, string, string, number]>> = {
  f1: [['f11', '坐席管理', 'ITXINFEI_CALLCENTER_PAGE_SEAT', 1], ['f12', '坐席工作台', 'ITXINFEI_CALLCENTER_PAGE_WORKBENCH', 2], ['f13', '技能组', 'ITXINFEI_CALLCENTER_PAGE_SKILL', 3], ['f14', '实时监控', 'ITXINFEI_CALLCENTER_PAGE_MONITOR', 4], ['f15', '实时大屏', 'ITXINFEI_CALLCENTER_PAGE_WALLBOARD', 5], ['f16', '坐席排班', 'ITXINFEI_CALLCENTER_PAGE_SEAT_SCHEDULE', 6]],
  f2: [['f21', '线路管理', 'ITXINFEI_CALLCENTER_PAGE_TRUNK', 1], ['f22', '线路供应商', 'ITXINFEI_CALLCENTER_PAGE_LINE_PROVIDER', 2], ['f23', '号码管理', 'ITXINFEI_CALLCENTER_PAGE_NUMBER', 3], ['f24', 'DID 归属', 'ITXINFEI_CALLCENTER_PAGE_DID', 4], ['f25', '语音文件', 'ITXINFEI_CALLCENTER_PAGE_VOICE', 5], ['f26', '路由管理', 'ITXINFEI_CALLCENTER_PAGE_ROUTE', 6]],
  f3: [['f31', '外呼任务', 'ITXINFEI_CALLCENTER_PAGE_OUTBOUND', 1], ['f32', '禁呼名单', 'ITXINFEI_CALLCENTER_PAGE_DNC', 2], ['f33', '禁呼时段', 'ITXINFEI_CALLCENTER_PAGE_QUIET_PERIOD', 3], ['f34', '拦截记录', 'ITXINFEI_CALLCENTER_PAGE_INTERCEPT_LOG', 4], ['f35', '日程管理', 'ITXINFEI_CALLCENTER_PAGE_SCHEDULE', 5]],
  f4: [['f41', '通话记录', 'ITXINFEI_CALLCENTER_PAGE_CDR', 1], ['f42', '通话报表', 'ITXINFEI_CALLCENTER_PAGE_CDR_REPORT', 2], ['f43', '服务水平报表', 'ITXINFEI_CALLCENTER_PAGE_SLA', 3], ['f44', '坐席工时', 'ITXINFEI_CALLCENTER_PAGE_WORKTIME', 4], ['f45', '通话摘要', 'ITXINFEI_CALLCENTER_PAGE_SUMMARY', 5], ['f46', '费率配置', 'ITXINFEI_CALLCENTER_PAGE_BILLING_RATE', 6], ['f47', '月度预算', 'ITXINFEI_CALLCENTER_PAGE_BILLING_BUDGET', 7]],
  f5: [['f51', '录音质检', 'ITXINFEI_CALLCENTER_PAGE_QUALITY', 1], ['f52', '质检抽检', 'ITXINFEI_CALLCENTER_PAGE_QUALITY_SAMPLE', 2], ['f53', '服务评价', 'ITXINFEI_CALLCENTER_PAGE_EVAL', 3], ['f54', '客户档案', 'ITXINFEI_CALLCENTER_PAGE_CUSTOMER', 4], ['f55', '用户画像', 'ITXINFEI_CALLCENTER_PAGE_AGENT_PROFILE', 5], ['f56', '站内通知', 'ITXINFEI_CALLCENTER_PAGE_NOTIFY', 6], ['f57', '工单', 'ITXINFEI_CALLCENTER_PAGE_TICKET', 7]],
  f6: [['f61', '流程管理', 'ITXINFEI_CALLCENTER_PAGE_IVR_FLOW', 1], ['f62', '智能体技能', 'ITXINFEI_CALLCENTER_PAGE_AGENT_SKILL', 2], ['f63', '智能体变量', 'ITXINFEI_CALLCENTER_PAGE_AGENT_VARIABLE', 3]],
  f7: [['f71', '智能体管理', 'ITXINFEI_CALLCENTER_PAGE_AGENT', 1], ['f72', '模型配置', 'ITXINFEI_CALLCENTER_PAGE_MODEL', 2], ['f73', '知识库', 'ITXINFEI_CALLCENTER_PAGE_KNOWLEDGE', 3], ['f74', 'AI 提示词', 'ITXINFEI_CALLCENTER_PAGE_PROMPT', 4]],
  f8: [['f81', '用户管理', 'SYSTEM_USER', 1], ['f82', '角色管理', 'SYSTEM_ROLE', 2], ['f83', '组织机构', 'SYSTEM_ORG', 3], ['f84', '菜单权限', 'SYSTEM_FUNCTION', 4]],
  f9: [['f91', '字典管理', 'SYSTEM_DICT', 1], ['f92', '系统参数', 'SYSTEM_PARAMS', 2], ['f93', '监控设置', 'SYSTEM_MONITOR_CONFIG', 3], ['f94', '操作日志', 'OPERATE_LOG', 4], ['f95', '事件订阅', 'SYSTEM_EVENT_SUBSCRIBE', 5]]
}
function buildDemoFunctions(): Array<Record<string, unknown>> {
  const rows: Array<Record<string, unknown>> = []
  DEMO_FUNCTION_ROOTS.forEach(([id, name, code, sort]) => {
    rows.push({ id, clientId: 'c1', functionName: name, code, parentId: 0, functionType: 1, sort, isHide: false, hasChildren: id !== 'f0' })
  })
  Object.keys(DEMO_FUNCTION_CHILDREN).forEach((parentId) => {
    DEMO_FUNCTION_CHILDREN[parentId].forEach(([id, name, code, sort]) => {
      rows.push({ id, clientId: 'c1', functionName: name, code, parentId, functionType: 1, sort })
    })
  })
  return rows
}
let demoFunctions: Array<Record<string, unknown>> = buildDemoFunctions()

/* ---------- 坐席实时助手话术库（suggest 关键词粗筛，无命中给通用兜底） ---------- */
const DEMO_ASSISTANT_KB: Array<Record<string, unknown>> = [
  { kbName: '资费政策库', title: '融合套餐资费解释', content: '当前 129 元档含 300M 宽带 + 两张手机卡共享 30G 流量，合约期 24 个月，提前解约需补缴已享优惠。', score: 0.92, keywords: '套餐,资费,多少钱,合约,解约' },
  { kbName: '故障处理库', title: '宽带故障自助排查', content: '先让用户重启光猫并观察 PON 灯是否常亮，再确认路由器拨号报错码；691 为账号问题、678 为链路无响应。', score: 0.88, keywords: '断网,故障,连不上,打不开,慢' },
  { kbName: '投诉应对库', title: '等待时长安抚话术', content: '先致歉并复述客户诉求，再说明当前排队人数与预计等待时间，必要时承诺 30 分钟内回电。', score: 0.85, keywords: '投诉,等太久,催,不满,生气' },
  { kbName: '业务办理库', title: '停机保号与复机', content: '停机保号期间月租 5 元/月，可通过 App 或客服热线复机；欠费超 90 天将自动销号。', score: 0.82, keywords: '停机,保号,复机,销号,欠费' }
]

/* 上传文件的演示登记：fileId -> 原始文件名（演示环境不落地字节） */
const DEMO_UPLOADED_FILES: Record<string, string> = {}
/* 演示扩展域结束 */

export function resolveDemo(
  url: string,
  method: string,
  body: unknown,
  params: Record<string, unknown> = {}
): { data: unknown; persisted?: boolean; binary?: string } | null {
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
  // 批量导入禁呼名单：换行/逗号/分号拆分，规范化后与批内、库内（含停用）去重，source=3（人工导入）
  if (path === '/dnc/import' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const raw = String(b.phones ?? '')
    const remark = String(b.remark ?? '')
    const parts = raw.split(/[\n,;，；]+/).map((s) => normalizePhone(s)).filter(Boolean)
    const seen = new Set<string>()
    let imported = 0
    let duplicateSkipped = 0
    for (const phone of parts) {
      if (seen.has(phone) || S().dncs.some((d) => d.phone === phone)) {
        duplicateSkipped++
        continue
      }
      seen.add(phone)
      S().dncs.unshift({
        id: nextId('D'),
        phone,
        source: 3,
        remark,
        enabled: true,
        createTime: now()
      })
      imported++
    }
    commitNow()
    return ok({ imported, duplicateSkipped })
  }

  /* ---------- 禁呼人工覆盖（优先级高于全局/租户名单的临时裁决） ---------- */
  const overrideExpireOf = (effect: string): string => {
    if (effect === 'day') {
      const d = new Date()
      const pad = (n: number) => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} 23:59:59`
    }
    return ''
  }
  const overrideRowsOf = () => demoDncOverrides.slice().sort((a, b) => String(b.createTime).localeCompare(String(a.createTime)))
  if (path === '/dnc-override/page' && m === 'get') {
    const phone = normalizePhone(query.phone)
    const mode = String(query.mode ?? '')
    const effect = String(query.effect ?? '')
    const list = overrideRowsOf().filter((v) => {
      if (phone && !normalizePhone(String(v.phone)).includes(phone)) return false
      if (mode && String(v.mode) !== mode) return false
      if (effect && String(v.effect) !== effect) return false
      return true
    })
    return ok(pageOf(list, query))
  }
  const overrideIdMatch = /^\/dnc-override\/([^/]+)$/.exec(path)
  if (overrideIdMatch && overrideIdMatch[1] !== 'page' && m === 'get') {
    const row = demoDncOverrides.find((v) => v.id === decodeURIComponent(overrideIdMatch[1]))
    return ok(row ?? null)
  }
  if (path === '/dnc-override' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const effect = String(b.effect ?? 'single')
    const row = {
      id: nextId('ov'),
      phone: normalizePhone(String(b.phone ?? '')),
      mode: String(b.mode ?? 'allow'),
      effect,
      expireTime: overrideExpireOf(effect),
      createTime: now()
    }
    demoDncOverrides.push(row)
    commitNow()
    pushOperateLog(
      { title: '新增人工覆盖', businessType: 'INSERT', url: '/dnc-override', method: 'POST', methodName: 'createDncOverride', param: JSON.stringify({ phone: row.phone, mode: row.mode, effect }), recordId: row.id },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/dnc-override' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const row = demoDncOverrides.find((v) => v.id === String(b.id ?? ''))
    if (row) {
      row.phone = normalizePhone(String(b.phone ?? row.phone))
      row.mode = String(b.mode ?? row.mode)
      row.effect = String(b.effect ?? row.effect)
      row.expireTime = overrideExpireOf(String(row.effect))
      commitNow()
      pushOperateLog(
        { title: '修改人工覆盖', businessType: 'UPDATE', url: '/dnc-override', method: 'PUT', methodName: 'updateDncOverride', param: JSON.stringify({ id: row.id, phone: row.phone, mode: row.mode, effect: row.effect }), recordId: String(row.id) },
        DEMO_RESOURCE_CONTROLLER
      )
    }
    return ok(true)
  }
  if (overrideIdMatch && overrideIdMatch[1] !== 'page' && m === 'delete') {
    const id = decodeURIComponent(overrideIdMatch[1])
    const idx = demoDncOverrides.findIndex((v) => v.id === id)
    if (idx >= 0) {
      const [row] = demoDncOverrides.splice(idx, 1)
      commitNow()
      pushOperateLog(
        { title: '删除人工覆盖', businessType: 'DELETE', url: path, method: 'DELETE', methodName: 'removeDncOverride', param: JSON.stringify({ id }), recordId: id },
        DEMO_RESOURCE_CONTROLLER
      )
    }
    return ok(true)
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
    // 录音标识按后端契约回 fileId：只有人工坐席、真正接通过的通话才有录音，
    // 详情抽屉靠这个字段决定显示「播放录音」还是「无录音」
    const callId = decodeURIComponent(path.split('/')[2])
    const detail = S().cdr.find((c) => String(c.id) === callId)
    const fileId = detail && !detail.isAi && detail.talkSeconds > 0 ? `rec-${detail.id}` : undefined
    return ok({ fileId, url: fileId ? `demo-recording-${callId}.wav` : '' })
  }
  // 录音转写：一段录音一条；手动补转写只重试未成功的段（无记录 false、全部成功 true）
  if (path.startsWith('/cdr/') && path.endsWith('/transcript') && m === 'get') {
    const callId = decodeURIComponent(path.split('/')[2])
    return ok(demoTranscripts.filter((t) => String(t.callId) === callId))
  }
  if (path.startsWith('/cdr/') && path.endsWith('/transcript/retry') && m === 'post') {
    const callId = decodeURIComponent(path.split('/')[2])
    const rows = demoTranscripts.filter((t) => String(t.callId) === callId)
    if (rows.length === 0) return ok(false)
    const failed = rows.filter((t) => Number(t.status) !== 1)
    if (failed.length === 0) return ok(true)
    for (const row of failed) {
      row.status = 1
      row.textContent = '补转写文本（演示）：客户咨询业务办理流程，坐席完成解答并与客户确认回访时间。'
      row.errorMsg = ''
      row.costMs = 1500
      row.retryCount = Number(row.retryCount ?? 0) + 1
      row.updateTime = now()
    }
    commitNow()
    pushOperateLog(
      { title: '补录音转写', businessType: 'INSERT', url: path, method: 'POST', methodName: 'retryCdrTranscript', param: JSON.stringify({ callId }), recordId: callId },
      DEMO_LOG_CONTROLLER
    )
    return ok(true)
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
  // 实时监控强制挂断：把会话记入黑名单，快照里不再出现；命中在途通话则同步出列
  if (path === '/monitor/session/hangup' && m === 'post') {
    const channel = String(query.channel ?? '')
    if (channel) demoHungUpChannels.add(channel)
    const idx = S().liveCalls.findIndex((c) => c.agentChannel === channel)
    if (idx >= 0) {
      const [call] = S().liveCalls.splice(idx, 1)
      const seat = S().seats.find((s) => s.id === String(call.seatId))
      if (seat && seat.status === 2) seat.status = 1
    }
    commitNow()
    pushOperateLog(
      {
        title: '强制挂断实时会话',
        businessType: 'UPDATE',
        url: '/monitor/session/hangup',
        method: 'POST',
        methodName: 'hangup',
        param: JSON.stringify({ channel }),
        recordId: channel
      },
      DEMO_LOG_CONTROLLER
    )
    return ok(true)
  }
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
    const sessionRows = S().cdr.filter((c) => c.isAi && c.talkSeconds > 0)
      .filter((c) => !demoHungUpChannels.has(`PJSIP/${c.extension || 'ai'}-${c.id}`))
      .slice(0, 3)
    const sessions = sessionRows.map((c) => ({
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
    // platform:true 才能过 router 的 group.platformOnly 校验（否则跳 /404）
    return ok(currentTenantRow())
  }
  if (path === '/tenant/quota' && m === 'get') {
    return ok(currentTenantRow())
  }
  if (path === '/platform/tenant/page' && m === 'get') {
    const rows = S().tenants.filter((row) => {
      if (query.tenantCode && !String(row.tenantCode).includes(String(query.tenantCode))) return false
      if (query.tenantName && !String(row.tenantName).includes(String(query.tenantName))) return false
      if (query.enabled !== undefined && query.enabled !== null && String(row.enabled) !== String(query.enabled)) return false
      return true
    })
    return ok(pageOf(rows, query))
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
        leaf('16', 'g1', '坐席排班', 'ITXINFEI_CALLCENTER_PAGE_SEAT_SCHEDULE'),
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
        leaf('33', 'g3', '禁呼时段', 'ITXINFEI_CALLCENTER_PAGE_QUIET_PERIOD'),
        leaf('34', 'g3', '拦截记录', 'ITXINFEI_CALLCENTER_PAGE_INTERCEPT_LOG'),
        leaf('35', 'g3', '日程管理', 'ITXINFEI_CALLCENTER_PAGE_SCHEDULE'),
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
        leaf('55', 'g5', '用户画像', 'ITXINFEI_CALLCENTER_PAGE_AGENT_PROFILE'),
        leaf('56', 'g5', '站内通知', 'ITXINFEI_CALLCENTER_PAGE_NOTIFY'),
        leaf('57', 'g5', '工单', 'ITXINFEI_CALLCENTER_PAGE_TICKET'),
      ]},
      { id: 'g6', parentId: 0, functionName: 'IVR 编排', code: 'ITXINFEI_CALLCENTER_CALL_IVR', functionType: 1, children: [
        leaf('61', 'g6', '流程管理', 'ITXINFEI_CALLCENTER_PAGE_IVR_FLOW'),
        leaf('62', 'g6', '智能体技能', 'ITXINFEI_CALLCENTER_PAGE_AGENT_SKILL'),
        leaf('63', 'g6', '智能体变量', 'ITXINFEI_CALLCENTER_PAGE_AGENT_VARIABLE'),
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
  /* ---------- 菜单功能点：懒加载读内存态，增删改/隐藏/扫描同步可写 ---------- */
  const functionsOfParent = (parentId?: string) => {
    const pid = parentId === undefined || parentId === null || parentId === '' ? '0' : String(parentId)
    return demoFunctions.filter((f) => String(f.parentId) === pid)
  }
  if (path.startsWith('/core/function/listByParent/') && m === 'get') {
    const parentId = query.parentId_eq === undefined || query.parentId_eq === null || query.parentId_eq === ''
      ? undefined
      : String(query.parentId_eq)
    return ok(functionsOfParent(parentId))
  }
  if (path === '/core/function/add' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = nextId('f')
    const parentId = b.parentId === undefined || b.parentId === null ? 0 : Number(b.parentId)
    demoFunctions.push({
      id,
      clientId: b.clientId === undefined ? 'c1' : String(b.clientId),
      functionName: String(b.functionName ?? ''),
      code: String(b.code ?? ''),
      parentId,
      functionType: b.functionType === undefined ? 1 : Number(b.functionType),
      route: b.route === undefined ? null : String(b.route),
      url: b.url === undefined ? null : String(b.url),
      target: b.target === undefined ? null : String(b.target),
      isHide: Boolean(b.isHide ?? false),
      icon: b.icon === undefined ? null : String(b.icon),
      sort: b.sort === undefined ? 99 : Number(b.sort),
      remark: b.remark === undefined ? null : String(b.remark),
      hasChildren: false
    })
    const parent = demoFunctions.find((f) => String(f.id) === String(parentId))
    if (parent) parent.hasChildren = true
    commitNow()
    pushOperateLog(
      { title: '新增菜单功能', businessType: 'INSERT', url: '/core/function/add', method: 'POST', methodName: 'addFunction', param: JSON.stringify({ functionName: String(b.functionName ?? '') }), recordId: id },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(id)
  }
  if (path === '/core/function/update' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const row = demoFunctions.find((f) => String(f.id) === String(b.id ?? ''))
    if (row) {
      if (b.functionName !== undefined) row.functionName = String(b.functionName)
      if (b.code !== undefined) row.code = String(b.code)
      if (b.route !== undefined) row.route = b.route === null ? null : String(b.route)
      if (b.url !== undefined) row.url = b.url === null ? null : String(b.url)
      if (b.sort !== undefined) row.sort = Number(b.sort)
      if (b.remark !== undefined) row.remark = b.remark === null ? null : String(b.remark)
      commitNow()
      pushOperateLog(
        { title: '修改菜单功能', businessType: 'UPDATE', url: '/core/function/update', method: 'PUT', methodName: 'updateFunction', param: JSON.stringify({ id: row.id, functionName: row.functionName }), recordId: String(row.id) },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/function/delete' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    let removed = 0
    for (const id of ids) {
      if (demoFunctions.some((c) => String(c.parentId) === id)) continue
      const idx = demoFunctions.findIndex((f) => String(f.id) === id)
      if (idx >= 0) { demoFunctions.splice(idx, 1); removed++ }
    }
    commitNow()
    pushOperateLog(
      { title: '删除菜单功能', businessType: 'DELETE', url: '/core/function/delete', method: 'DELETE', methodName: 'deleteFunctions', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(removed > 0 || ids.length === 0)
  }
  const functionHideMatch = /^\/core\/function\/hide\/([^/]+)$/.exec(path)
  if (functionHideMatch && m === 'post') {
    const id = decodeURIComponent(functionHideMatch[1])
    const row = demoFunctions.find((f) => String(f.id) === id)
    if (row) {
      const hideRaw = (body as Record<string, unknown>)?.hide ?? query.hide
      row.isHide = hideRaw === undefined ? !Boolean(row.isHide) : String(hideRaw) === 'true'
      commitNow()
      pushOperateLog(
        { title: row.isHide ? '隐藏菜单' : '显示菜单', businessType: 'UPDATE', url: path, method: 'POST', methodName: 'hideFunction', param: JSON.stringify({ id, hide: row.isHide }), recordId: id },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/function/generate' && m === 'post') {
    commitNow()
    pushOperateLog(
      { title: '扫描同步功能点', businessType: 'INSERT', url: '/core/function/generate', method: 'POST', methodName: 'generateFunctions', param: '{}', recordId: '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/core/function/queryUrlIdByRole' && m === 'get') {
    // 带 roleIds 时回显该角色已保存的功能集；不带参维持全量（兼容旧调用）
    const roleKey = String(query.roleIds ?? '').trim()
    if (roleKey) return ok(demoRoleFunctions[roleKey] ?? [])
    return ok(['f0', 'f1', 'f2', 'f3', 'f4', 'f5', 'f6', 'f7', 'f8', 'f9'])
  }
  if (path.startsWith('/core/role/topMenuId/') && m === 'get') {
    const roleId = decodeURIComponent(path.split('/').pop() ?? '')
    return ok(demoRoleTopMenus[roleId] ?? ['m0', 'm1', 'm2', 'm3', 'm4', 'm5', 'm6', 'm7', 'm8', 'm9'])
  }
  /* ---------- 角色写操作：新增/修改/逻辑删除/授权功能与顶部菜单 ---------- */
  const ALL_FUNCTION_IDS = ['f0', 'f1', 'f2', 'f3', 'f4', 'f5', 'f6', 'f7', 'f8', 'f9']
  if (path === '/core/role/add' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = nextId('r')
    const parentId = b.parentId === undefined ? -1 : Number(b.parentId)
    demoRoles.push({
      id,
      parentId,
      alias: String(b.alias ?? ''),
      name: String(b.name ?? ''),
      ancestorId: parentId > 0 ? `0,${parentId}` : '0',
      isSysRole: 0,
      sort: b.sort === undefined ? 99 : Number(b.sort),
      remark: String(b.remark ?? ''),
      hasChildren: false
    })
    commitNow()
    pushOperateLog(
      { title: '新增角色', businessType: 'INSERT', url: '/core/role/add', method: 'POST', methodName: 'addRole', param: JSON.stringify({ name: String(b.name ?? '') }), recordId: id },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(id)
  }
  if (path === '/core/role/update' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = String(b.id ?? '')
    const row = demoRoles.find((r) => String(r.id) === id)
    if (row) {
      if (b.name !== undefined) row.name = String(b.name)
      if (b.alias !== undefined) row.alias = String(b.alias)
      if (b.remark !== undefined) row.remark = String(b.remark)
      if (b.sort !== undefined) row.sort = Number(b.sort)
      if (b.parentId !== undefined) {
        row.parentId = Number(b.parentId)
        const pid = Number(b.parentId)
        row.ancestorId = pid > 0 ? `0,${pid}` : '0'
      }
      commitNow()
      pushOperateLog(
        { title: '修改角色', businessType: 'UPDATE', url: '/core/role/update', method: 'PUT', methodName: 'updateRole', param: JSON.stringify({ id, name: row.name }), recordId: id },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(id)
  }
  if (path === '/core/role/deleteStatus' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    const before = demoRoles.length
    demoRoles = demoRoles.filter((r) => !ids.includes(String(r.id)))
    for (const id of ids) { delete demoRoleFunctions[id]; delete demoRoleTopMenus[id] }
    commitNow()
    pushOperateLog(
      { title: '删除角色', businessType: 'DELETE', url: '/core/role/deleteStatus', method: 'DELETE', methodName: 'deleteRoles', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(demoRoles.length < before || ids.length === 0)
  }
  if (path === '/core/role/addFunction' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const roleId = String(b.roleId ?? '')
    const functionIds = Array.isArray(b.functionIds) ? (b.functionIds as unknown[]).map(String) : []
    const topMenuIds = Array.isArray(b.topMenuIds) ? (b.topMenuIds as unknown[]).map(String) : []
    demoRoleFunctions[roleId] = functionIds.length ? functionIds : ALL_FUNCTION_IDS.slice()
    demoRoleTopMenus[roleId] = topMenuIds
    commitNow()
    pushOperateLog(
      { title: '角色授权功能', businessType: 'GRANT', url: '/core/role/addFunction', method: 'POST', methodName: 'saveRoleFunctions', param: JSON.stringify({ roleId, functionIds: demoRoleFunctions[roleId], topMenuIds }), recordId: roleId },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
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
  /* ---------- 组织机构：读走内存态，支持新增/修改/删除（父节点下有子级时拒绝删除） ---------- */
  const orgRowsOf = (): Array<Record<string, unknown>> => demoOrgs.map((o) => ({ ...o, hasChildren: demoOrgs.some((c) => String(c.parentId) === String(o.id)) }))
  const orgTreeOf = () => orgRowsOf()
    .filter((o) => Number(o.parentId) === 0 || String(o.parentId) === '0')
    .map((r) => ({ ...r, children: orgRowsOf().filter((c) => String(c.parentId) === String(r.id)) }))
  if (path === '/core/org/tree' && m === 'get') return ok(orgTreeOf())
  if (path === '/core/org/listLazy' && m === 'get') {
    return ok(orgRowsOf().filter((o) => Number(o.parentId) === 0 || String(o.parentId) === '0'))
  }
  if (path === '/core/org/listLazyByParent' && m === 'get') {
    const pid = String(query.parentId_eq ?? '')
    return ok(orgRowsOf().filter((o) => String(o.parentId) === pid))
  }
  if (path === '/core/org/add' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = nextId('o')
    const parentId = b.parentId === undefined ? 0 : Number(b.parentId)
    demoOrgs.push({
      id,
      parentId,
      code: String(b.code ?? ''),
      name: String(b.name ?? ''),
      ancestorId: parentId > 0 ? `0,${parentId}` : '0',
      type: b.type === undefined ? 2 : Number(b.type),
      sort: b.sort === undefined ? 99 : Number(b.sort),
      headName: String(b.headName ?? ''),
      headPhone: b.headPhone === undefined ? '' : String(b.headPhone),
      address: b.address === undefined ? '' : String(b.address),
      remark: b.remark === undefined ? '' : String(b.remark),
      hasChildren: false
    })
    commitNow()
    pushOperateLog(
      { title: '新增组织机构', businessType: 'INSERT', url: '/core/org/add', method: 'POST', methodName: 'addOrg', param: JSON.stringify({ name: String(b.name ?? '') }), recordId: id },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(id)
  }
  if (path === '/core/org/update' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = String(b.id ?? '')
    const row = demoOrgs.find((o) => String(o.id) === id)
    if (row) {
      if (b.name !== undefined) row.name = String(b.name)
      if (b.code !== undefined) row.code = String(b.code)
      if (b.type !== undefined) row.type = Number(b.type)
      if (b.sort !== undefined) row.sort = Number(b.sort)
      if (b.headName !== undefined) row.headName = String(b.headName)
      if (b.parentId !== undefined) {
        const pid = Number(b.parentId)
        row.parentId = pid
        row.ancestorId = pid > 0 ? `0,${pid}` : '0'
      }
      commitNow()
      pushOperateLog(
        { title: '修改组织机构', businessType: 'UPDATE', url: '/core/org/update', method: 'PUT', methodName: 'updateOrg', param: JSON.stringify({ id, name: row.name }), recordId: id },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/org/delete' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    let removed = 0
    for (const id of ids) {
      if (demoOrgs.some((c) => String(c.parentId) === id)) continue
      const idx = demoOrgs.findIndex((o) => String(o.id) === id)
      if (idx >= 0) { demoOrgs.splice(idx, 1); removed++ }
    }
    commitNow()
    pushOperateLog(
      { title: '删除组织机构', businessType: 'DELETE', url: '/core/org/delete', method: 'DELETE', methodName: 'deleteOrgs', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(removed > 0 || ids.length === 0)
  }
  /* ---------- 字典：类型树/明细分页与下拉/新增修改启停删除（内存态，DICT_ITEMS 真改） ---------- */
  const dictTypeTreeOf = () => demoDictTypes.map((t) => {
    const items = DICT_ITEMS[String(t.dictTypeCode)] ?? []
    const children = Boolean(t.hasChildren)
      ? items.map((it) => ({
          id: String(it.id),
          parentId: String(t.id),
          dictTypeName: String(it.name ?? ''),
          dictTypeCode: String(it.code ?? ''),
          delEnabled: true,
          isTree: false,
          sortNum: it.sortNum === undefined || it.sortNum === null ? null : Number(it.sortNum)
        }))
      : []
    return { ...t, hasChildren: Boolean(t.hasChildren), children }
  })
  const findDictItem = (id: string) => {
    for (const code of Object.keys(DICT_ITEMS)) {
      const hit = (DICT_ITEMS[code] ?? []).find((it) => String(it.id) === id)
      if (hit) return hit
    }
    return undefined
  }
  if (path === '/core/dict/dictTypeTree' && m === 'get') return ok(dictTypeTreeOf())
  if (path === '/core/dict/listByType' && m === 'get') {
    const rows = DICT_ITEMS[String(query.dictTypeCode_eq ?? '')] ?? []
    const codeKey = String(query.code ?? '').trim()
    const nameKey = String(query.name ?? '').trim()
    const filtered = rows.filter((r) => {
      if (codeKey && !String(r.code).includes(codeKey)) return false
      if (nameKey && !String(r.name).includes(nameKey)) return false
      return true
    })
    return ok(pageOf(filtered, query))
  }
  // 模型表单下拉专用接口（dictRequest 未导出，靠 demoBoot 覆盖 axios.create 才走到这里）；
  // 命中后页面优先用字典、取不到回落 apis/model.ts 的前端常量
  if (path === '/core/dict/getDictListByType' && m === 'get') {
    return ok(DICT_ITEMS[String(query.dictTypeCode_eq ?? '')] ?? [])
  }
  if (path.startsWith('/core/dict/getDictType/') && m === 'get') {
    const id = decodeURIComponent(path.split('/').pop() ?? '')
    const row = demoDictTypes.find((t) => String(t.id) === id)
    return ok(row ?? { id, dictTypeName: '未命名字典', dictTypeCode: 'demo_dict', delEnabled: true, isTree: false, sortNum: 9 })
  }
  if (path.startsWith('/core/dict/getDict/') && m === 'get') {
    const id = decodeURIComponent(path.split('/').pop() ?? '')
    const row = findDictItem(id)
    return ok(row ?? miss())
  }
  if (path === '/core/dict/add' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = nextId('dt')
    const typeCode = String(b.dictTypeCode ?? '')
    demoDictTypes.push({
      id,
      dictTypeName: String(b.dictTypeName ?? ''),
      dictTypeCode: typeCode,
      note: b.note === undefined ? null : String(b.note),
      delEnabled: true,
      isTree: Boolean(b.isTree ?? false),
      sortNum: b.sortNum === undefined || b.sortNum === null ? null : Number(b.sortNum),
      hasChildren: false
    })
    if (typeCode) DICT_ITEMS[typeCode] = DICT_ITEMS[typeCode] ?? []
    commitNow()
    pushOperateLog(
      { title: '新增字典类型', businessType: 'INSERT', url: '/core/dict/add', method: 'POST', methodName: 'addDictType', param: JSON.stringify({ dictTypeName: String(b.dictTypeName ?? ''), dictTypeCode: typeCode }), recordId: id },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(id)
  }
  if (path === '/core/dict/update' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const row = demoDictTypes.find((t) => String(t.id) === String(b.id ?? ''))
    if (row) {
      const oldCode = String(row.dictTypeCode)
      if (b.dictTypeName !== undefined) row.dictTypeName = String(b.dictTypeName)
      if (b.dictTypeCode !== undefined) row.dictTypeCode = String(b.dictTypeCode)
      if (b.note !== undefined) row.note = b.note === null ? null : String(b.note)
      if (b.sortNum !== undefined) row.sortNum = b.sortNum === null ? null : Number(b.sortNum)
      const newCode = String(row.dictTypeCode)
      if (newCode !== oldCode && DICT_ITEMS[oldCode]) {
        for (const it of DICT_ITEMS[oldCode]) it.dictTypeCode = newCode
        DICT_ITEMS[newCode] = DICT_ITEMS[newCode] ?? []
        DICT_ITEMS[newCode].push(...(DICT_ITEMS[oldCode] ?? []))
        delete DICT_ITEMS[oldCode]
      }
      commitNow()
      pushOperateLog(
        { title: '修改字典类型', businessType: 'UPDATE', url: '/core/dict/update', method: 'PUT', methodName: 'updateDictType', param: JSON.stringify({ id: row.id, dictTypeName: row.dictTypeName }), recordId: String(row.id) },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/dict/deleteDictType' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    const codes = demoDictTypes.filter((t) => ids.includes(String(t.id))).map((t) => String(t.dictTypeCode))
    demoDictTypes = demoDictTypes.filter((t) => !ids.includes(String(t.id)))
    for (const code of codes) delete DICT_ITEMS[code]
    commitNow()
    pushOperateLog(
      { title: '删除字典类型', businessType: 'DELETE', url: '/core/dict/deleteDictType', method: 'DELETE', methodName: 'deleteDictTypes', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/core/dict/saveDict' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const typeCode = String(b.dictTypeCode ?? '')
    const bucket = DICT_ITEMS[typeCode] ?? (DICT_ITEMS[typeCode] = [])
    const id = b.id === undefined || b.id === null || b.id === '' ? nextId('di') : String(b.id)
    const payload: Record<string, unknown> = {
      id,
      dictTypeCode: typeCode,
      code: String(b.code ?? ''),
      name: String(b.name ?? ''),
      locale: b.locale === undefined ? undefined : String(b.locale),
      isStop: b.isStop === undefined ? false : Boolean(b.isStop),
      note: b.note === undefined ? null : String(b.note),
      sortNum: b.sortNum === undefined || b.sortNum === null ? null : Number(b.sortNum)
    }
    const exist = bucket.find((it) => String(it.id) === id)
    if (exist) Object.assign(exist, payload)
    else bucket.push(payload)
    commitNow()
    pushOperateLog(
      { title: exist ? '修改字典项' : '新增字典项', businessType: exist ? 'UPDATE' : 'INSERT', url: '/core/dict/saveDict', method: 'POST', methodName: 'saveDict', param: JSON.stringify({ dictTypeCode: typeCode, code: payload.code, name: payload.name }), recordId: id },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(id)
  }
  const dictStopMatch = /^\/core\/dict\/stopDict\/([^/]+)$/.exec(path)
  if (dictStopMatch && m === 'post') {
    const id = decodeURIComponent(dictStopMatch[1])
    const row = findDictItem(id)
    if (row) {
      row.isStop = String((body as Record<string, unknown>)?.status ?? query.status) !== 'false'
      commitNow()
      pushOperateLog(
        { title: '启停字典项', businessType: 'UPDATE', url: path, method: 'POST', methodName: 'stopDict', param: JSON.stringify({ id, status: row.isStop }), recordId: id },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/dict/deleteDict' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    for (const code of Object.keys(DICT_ITEMS)) {
      DICT_ITEMS[code] = (DICT_ITEMS[code] ?? []).filter((it) => !ids.includes(String(it.id)))
    }
    commitNow()
    pushOperateLog(
      { title: '删除字典项', businessType: 'DELETE', url: '/core/dict/deleteDict', method: 'DELETE', methodName: 'deleteDicts', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/trunk/list' && m === 'get') {
    // 线路管理列表取 state（与 /trunk/page 同数据源、同筛选口径），至少 12 条真实口径
    return ok(S().trunks.filter((row) => trunkMatches(row, query)).map(trunkRowOf))
  }
  /* ---------- 系统用户：列表筛选 + 增删改/启停/重置密码/角色授权（内存态） ---------- */
  const sysUserRowsOf = () => demoSystemUsers.map((u) => ({ ...u }))
  const syncUserRoleName = (u: Record<string, unknown>) => {
    const rids = String(u.roleIds ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    u.roleIds = rids.join(',')
    u.roleName = rids.map((rid) => String(demoRoles.find((r) => String(r.id) === rid)?.name ?? '')).filter(Boolean).join('、')
    demoUserRoles[String(u.id)] = rids
  }
  if ((path === '/core/user/list' || path === '/core/user/listByRole') && m === 'get') {
    const loginId = String(query.loginId ?? '').trim()
    const nickName = String(query.nickName ?? '').trim()
    const userName = String(query.userName ?? '').trim()
    const telephone = String(query.telephone ?? '').trim()
    const orgId = String(query.orgId ?? '').trim()
    const roleIdEq = String(query.roleIdEq ?? '').trim()
    const roleIdNe = String(query.roleIdNe ?? '').trim()
    const list = sysUserRowsOf().filter((u) => {
      if (loginId && !String(u.loginId).includes(loginId)) return false
      if (nickName && !String(u.nickName ?? '').includes(nickName)) return false
      if (userName && !String(u.userName ?? '').includes(userName)) return false
      if (telephone && !String(u.telephone ?? '').includes(telephone)) return false
      if (orgId && String(u.orgId ?? '') !== orgId) return false
      const roles = demoUserRoles[String(u.id)] ?? []
      if (roleIdEq && !roles.includes(roleIdEq)) return false
      if (roleIdNe && roles.includes(roleIdNe)) return false
      return true
    })
    return ok(pageOf(list, query))
  }
  if (path === '/core/user/add' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const id = nextId('u')
    const row: Record<string, unknown> = {
      id,
      loginId: String(b.loginId ?? ''),
      nickName: String(b.nickName ?? ''),
      userName: String(b.userName ?? ''),
      sex: String(b.sex ?? ''),
      telephone: String(b.telephone ?? '') ? maskPhoneOf(String(b.telephone ?? '')) : '',
      email: String(b.email ?? ''),
      orgId: b.orgId === undefined ? undefined : String(b.orgId),
      postId: b.postId === undefined ? null : String(b.postId),
      userType: b.userType === undefined ? 0 : Number(b.userType),
      activationStatus: b.activationStatus === undefined ? true : Boolean(b.activationStatus),
      roleIds: '',
      orgName: '',
      postName: '',
      roleName: '',
      onLine: 0,
      loginCount: 0,
      lastLoginTime: '',
      createTime: now()
    }
    demoSystemUsers.push(row)
    syncUserRoleName(row)
    const org = demoOrgs.find((o) => String(o.id) === String(b.orgId ?? ''))
    if (org) row.orgName = String(org.name)
    commitNow()
    pushOperateLog(
      { title: '新增系统用户', businessType: 'INSERT', url: '/core/user/add', method: 'POST', methodName: 'createUser', param: JSON.stringify({ loginId: row.loginId, userName: row.userName }), recordId: id },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/core/user/update' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const row = demoSystemUsers.find((u) => String(u.id) === String(b.id ?? ''))
    if (row) {
      if (b.loginId !== undefined) row.loginId = String(b.loginId)
      if (b.nickName !== undefined) row.nickName = String(b.nickName)
      if (b.userName !== undefined) row.userName = String(b.userName)
      if (b.sex !== undefined) row.sex = String(b.sex)
      if (b.telephone !== undefined) row.telephone = String(b.telephone) ? maskPhoneOf(String(b.telephone)) : ''
      if (b.email !== undefined) row.email = String(b.email)
      if (b.orgId !== undefined) {
        row.orgId = String(b.orgId)
        const org = demoOrgs.find((o) => String(o.id) === String(b.orgId))
        row.orgName = org ? String(org.name) : ''
      }
      if (b.activationStatus !== undefined) row.activationStatus = Boolean(b.activationStatus)
      if (b.roleIds !== undefined) syncUserRoleName(row)
      commitNow()
      pushOperateLog(
        { title: '修改系统用户', businessType: 'UPDATE', url: '/core/user/update', method: 'PUT', methodName: 'updateUser', param: JSON.stringify({ id: row.id, loginId: row.loginId }), recordId: String(row.id) },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/user/delete' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    const before = demoSystemUsers.length
    demoSystemUsers = demoSystemUsers.filter((u) => !ids.includes(String(u.id)))
    for (const id of ids) delete demoUserRoles[id]
    commitNow()
    pushOperateLog(
      { title: '删除系统用户', businessType: 'DELETE', url: '/core/user/delete', method: 'DELETE', methodName: 'deleteUsers', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(demoSystemUsers.length < before || ids.length === 0)
  }
  const userEnableMatch = /^\/core\/user\/enable\/([^/]+)$/.exec(path)
  if (userEnableMatch && m === 'post') {
    const row = demoSystemUsers.find((u) => String(u.id) === decodeURIComponent(userEnableMatch[1]))
    if (row) {
      row.activationStatus = String((body as Record<string, unknown>)?.status ?? query.status) === 'true'
      commitNow()
      pushOperateLog(
        { title: '启停系统用户', businessType: 'UPDATE', url: path, method: 'POST', methodName: 'enableUser', param: JSON.stringify({ id: row.id, status: row.activationStatus }), recordId: String(row.id) },
        DEMO_SYSTEM_CONTROLLER
      )
    }
    return ok(true)
  }
  if (path === '/core/user/resetPassword' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const ids = Array.isArray(b.ids) ? (b.ids as unknown[]).map(String) : []
    commitNow()
    pushOperateLog(
      { title: '重置登录密码', businessType: 'UPDATE', url: '/core/user/resetPassword', method: 'PUT', methodName: 'resetUserPassword', param: JSON.stringify({ ids }), recordId: ids[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/core/user/userRole' && m === 'get') {
    const userId = String(query.userId ?? '')
    return ok(demoUserRoles[userId] ?? [])
  }
  if (path === '/core/user/addRole' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const userIds = Array.isArray(b.userIds) ? (b.userIds as unknown[]).map(String) : []
    const roleIds = Array.isArray(b.roleIds) ? (b.roleIds as unknown[]).map(String) : []
    for (const uid of userIds) {
      const row = demoSystemUsers.find((u) => String(u.id) === uid)
      if (!row) continue
      const merged = Array.from(new Set([...(demoUserRoles[uid] ?? []), ...roleIds]))
      row.roleIds = merged.join(',')
      syncUserRoleName(row)
    }
    commitNow()
    pushOperateLog(
      { title: '分配用户角色', businessType: 'GRANT', url: '/core/user/addRole', method: 'POST', methodName: 'setUserRoles', param: JSON.stringify({ userIds, roleIds }), recordId: userIds[0] ?? '' },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
  }
  if ((path === '/core/user/addRoleUser' || path === '/core/user/deleteRoleUser') && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const roleId = String(b.roleId ?? '')
    const userIds = Array.isArray(b.userIds) ? (b.userIds as unknown[]).map(String) : []
    for (const uid of userIds) {
      const row = demoSystemUsers.find((u) => String(u.id) === uid)
      if (!row) continue
      const cur = new Set(demoUserRoles[uid] ?? [])
      if (path === '/core/user/addRoleUser') cur.add(roleId)
      else cur.delete(roleId)
      row.roleIds = Array.from(cur).join(',')
      syncUserRoleName(row)
    }
    commitNow()
    pushOperateLog(
      { title: path === '/core/user/addRoleUser' ? '角色添加成员' : '角色移除成员', businessType: 'GRANT', url: path, method: 'POST', methodName: path === '/core/user/addRoleUser' ? 'addRoleUsers' : 'removeRoleUsers', param: JSON.stringify({ roleId, userIds }), recordId: roleId },
      DEMO_SYSTEM_CONTROLLER
    )
    return ok(true)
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
  const seatBindMatch = /^\/seat\/([^/]+)\/bind-user$/.exec(path)
  if (seatBindMatch && m === 'post') {
    const seatId = decodeURIComponent(seatBindMatch[1])
    const userId = String(query.userId ?? '')
    demoSeatUserMap[seatId] = userId
    commitNow()
    pushOperateLog(
      {
        title: '坐席绑定系统用户',
        businessType: 'UPDATE',
        url: `/seat/${seatId}/bind-user`,
        method: 'POST',
        methodName: 'bindUser',
        param: JSON.stringify({ userId }),
        recordId: seatId
      },
      DEMO_SEAT_CONTROLLER
    )
    return ok(true)
  }
  if (path.startsWith('/seat/') && path.endsWith('/unbind-user') && m === 'post') {
    const seatId = path.split('/')[2]
    delete demoSeatUserMap[seatId]
    commitNow()
    return ok(true)
  }
  const seatForceResetMatch = /^\/seat\/([^/]+)\/force-reset$/.exec(path)
  if (seatForceResetMatch && m === 'post') {
    const seat = S().seats.find((s) => s.id === decodeURIComponent(seatForceResetMatch[1]))
    if (!seat) return miss()
    const busy = S().liveCalls.some((c) => String(c.seatId) === seat.id && c.status === 'ANSWERED')
    if (busy) return ok(false)
    seat.status = Number(query.status ?? 1)
    commitNow()
    pushOperateLog(
      {
        title: '强制重置坐席状态',
        businessType: 'UPDATE',
        url: `/seat/${seat.id}/force-reset`,
        method: 'POST',
        methodName: 'forceReset',
        param: JSON.stringify({ status: seat.status }),
        recordId: seat.id
      },
      DEMO_SEAT_CONTROLLER
    )
    return ok(true)
  }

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
  // 点击外呼 / 客户档案拨打共用：坐席终端振铃接听后接通被叫，演示直接落到「通话中」
  const originateDemoCall = (seatId: string, target: string): DemoLiveCall | null => {
    const seat = S().seats.find((s) => s.id === String(seatId))
    if (!seat) return null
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
      target,
      status: 'ANSWERED',
      linkedId: `demo-linked-${liveSeq}`,
      held: false,
      createdAt: new Date().toISOString(),
      answeredAt: new Date().toISOString()
    }
    S().liveCalls.push(call)
    seat.status = 2
    commitNow()
    return call
  }
  if (path === '/call-control/originate' && m === 'post') {
    return ok(originateDemoCall(String(query.seatId ?? ''), String(query.target ?? '')))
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
  // ---------- 客户档案写操作：同号码重复提交按更新（与后端一致） ----------
  const customerFieldsOf = (b: Record<string, unknown>) => ({
    name: b.name === undefined || b.name === null ? undefined : String(b.name),
    company: b.company === undefined || b.company === null ? undefined : String(b.company),
    tags: b.tags === undefined || b.tags === null ? undefined : String(b.tags),
    level: b.level === undefined || b.level === null ? undefined : Number(b.level),
    remark: b.remark === undefined || b.remark === null ? undefined : String(b.remark)
  })
  if (path === '/customer/save' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const phone = normalizePhone(b.phone)
    const exist = S().customers.find((c) => normalizePhone(String(c.phone)) === phone)
    if (exist) {
      Object.assign(exist, customerFieldsOf(b))
      commitNow()
      return ok(true)
    }
    S().customers.unshift({
      id: nextId('cu'),
      phone: String(b.phone ?? ''),
      maskedPhone: maskPhoneOf(phone),
      ...customerFieldsOf(b),
      totalCalls: 0,
      connectedCalls: 0,
      lastCallTime: now(),
      source: b.source === undefined ? undefined : Number(b.source)
    })
    commitNow()
    return ok(true)
  }
  if (path === '/customer/update' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const row = S().customers.find((c) => c.id === String(b.id ?? ''))
    if (!row) return miss()
    if (b.phone !== undefined) {
      row.phone = String(b.phone)
      row.maskedPhone = maskPhoneOf(row.phone)
    }
    Object.assign(row, customerFieldsOf(b))
    commitNow()
    return ok(true)
  }
  if (path === '/customer/remove' && m === 'post') {
    const id = String(query.id ?? '')
    const before = S().customers.length
    S().customers = S().customers.filter((c) => c.id !== id)
    commitNow()
    return ok(S().customers.length < before)
  }
  const customerDialMatch = /^\/customer\/([^/]+)\/dial$/.exec(path)
  if (customerDialMatch && m === 'post') {
    const row = S().customers.find((c) => c.id === decodeURIComponent(customerDialMatch[1]))
    const call = originateDemoCall(String(query.seatId ?? ''), row ? String(row.phone) : '')
    if (row && call) {
      row.lastCallTime = now()
      row.totalCalls = Number(row.totalCalls ?? 0) + 1
      row.connectedCalls = Number(row.connectedCalls ?? 0) + 1
      commitNow()
    }
    return ok(call ?? null)
  }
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
  if (path === '/ticket/cancel' && m === 'post') {
    const t = S().tickets.find((x) => x.id === Number(query.id))
    const operator = operatorOf(query)
    if (!t) return ok(false)
    // 已关闭的工单不允许作废（与后端一致）
    if (Number(t.status) === 3) return ok(false)
    const from = Number(t.status)
    t.status = 4
    t.closeTime = now()
    t.closeRemark = String(query.remark ?? '')
    pushTicketLog(t.id, 'cancel', from, 4, operator, String(query.remark ?? ''))
    if (t.creator && String(t.creator) !== String(operator)) {
      pushNotify(t.creator, 5, `工单 ${t.ticketNo} 已作废`, t.title, t.id)
    }
    return ok(true)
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
  // ---------- 坐席实时助手：按文本关键词粗筛知识库，无命中给通用兜底 ----------
  if (path === '/seat-assistant/suggest' && m === 'get') {
    const text = String(query.text ?? '').trim()
    const hits = DEMO_ASSISTANT_KB.filter((kb) => {
      if (!text) return true
      const keywords = String(kb.keywords ?? '').split(',')
      return keywords.some((k) => k && text.includes(k)) || String(kb.title ?? '').includes(text)
    }).slice(0, 3)
    if (!hits.length) {
      return ok([{ kbName: '通用话术库', title: '先复述再处理', content: '先复述客户诉求确认理解一致，再说明下一步动作与预计完成时间。', score: 0.6 }])
    }
    return ok(hits.map((kb) => ({ kbName: kb.kbName, title: kb.title, content: kb.content, score: kb.score })))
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

  // ---------- 语音文件（技能组排队音 / 转坐席音 / IVR 放音；演示可增删改、可 TTS 预生成） ----------
  if (path === '/voice/list' && m === 'get') {
    const purpose = Number(query.purpose)
    return ok(Number.isNaN(purpose)
      ? demoVoiceFiles.filter((v) => v.enabled)
      : demoVoiceFiles.filter((v) => v.enabled && Number(v.purpose) === purpose))
  }
  if (path === '/voice/page' && m === 'get') {
    const purpose = Number(query.purpose)
    const name = String(query.name ?? '').trim()
    const enabledRaw = query.enabled
    const wantEnabled = enabledRaw === undefined || enabledRaw === '' ? null : String(enabledRaw) === 'true'
    const list = demoVoiceFiles.filter((v) => {
      if (!Number.isNaN(purpose) && Number(v.purpose) !== purpose) return false
      if (name && !String(v.name ?? '').includes(name)) return false
      if (wantEnabled !== null && Boolean(v.enabled) !== wantEnabled) return false
      return true
    })
    return ok(pageOf(list, query))
  }
  if (path === '/voice' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    demoVoiceFileSeq += 1
    const id = String(demoVoiceFileSeq)
    const row: Record<string, unknown> = {
      id,
      name: String(b.name ?? '未命名音频'),
      fileId: String(b.fileId ?? `v${id}`),
      duration: Number(b.duration ?? 0),
      format: String(b.format ?? 'wav'),
      purpose: Number(b.purpose ?? 0),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled),
      createType: Number(b.createType ?? 1),
      createTime: now()
    }
    demoVoiceFiles.unshift(row)
    commitNow()
    pushOperateLog(
      {
        title: `新增语音文件 ${row.name}`,
        businessType: 'INSERT',
        url: '/voice',
        method: 'POST',
        methodName: 'add',
        param: JSON.stringify({ name: row.name, fileId: row.fileId }),
        recordId: id
      },
      DEMO_VOICE_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/voice' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = String(b.id ?? '')
    const idx = demoVoiceFiles.findIndex((v) => String(v.id) === id)
    if (idx < 0) return miss()
    const row = { ...demoVoiceFiles[idx], ...b, id } as Record<string, unknown>
    demoVoiceFiles[idx] = row
    commitNow()
    pushOperateLog(
      {
        title: `修改语音文件 ${row.name}`,
        businessType: 'UPDATE',
        url: '/voice',
        method: 'PUT',
        methodName: 'update',
        param: JSON.stringify({ id, name: row.name }),
        recordId: id
      },
      DEMO_VOICE_CONTROLLER
    )
    return ok(true)
  }
  const demoVoiceEnabledMatch = /^\/voice\/([^/]+)\/enabled$/.exec(path)
  if (demoVoiceEnabledMatch && m === 'post') {
    const row = demoVoiceFiles.find((v) => String(v.id) === decodeURIComponent(demoVoiceEnabledMatch[1]))
    if (!row) return miss()
    const enabled = String(query.enabled) === 'true'
    row.enabled = enabled
    commitNow()
    pushOperateLog(
      {
        title: `${enabled ? '启用' : '停用'}语音文件`,
        businessType: 'UPDATE',
        url: `/voice/${row.id}/enabled`,
        method: 'POST',
        methodName: 'changeEnabled',
        param: JSON.stringify({ enabled }),
        recordId: String(row.id)
      },
      DEMO_VOICE_CONTROLLER
    )
    return ok(true)
  }
  const demoVoiceIdMatch = /^\/voice\/([^/]+)$/.exec(path)
  if (demoVoiceIdMatch) {
    const row = demoVoiceFiles.find((v) => String(v.id) === decodeURIComponent(demoVoiceIdMatch[1]))
    if (!row) return miss()
    if (m === 'delete') {
      demoVoiceFiles.splice(demoVoiceFiles.indexOf(row), 1)
      commitNow()
      pushOperateLog(
        {
          title: `删除语音文件 ${row.name}`,
          businessType: 'DELETE',
          url: `/voice/${row.id}`,
          method: 'DELETE',
          methodName: 'remove',
          recordId: String(row.id)
        },
        DEMO_VOICE_CONTROLLER
      )
      return ok(true)
    }
    if (m === 'get') return ok(row)
  }

  // ---------- 音频字节：语音试听 / 话单录音回放 ----------
  // 演示环境没有真实音频文件，统一回一段静音 WAV（install-demo 识别 binary 标记后生成），
  // 让 <audio> 能加载、进度条能走，证明链路通而不假装是真实录音。
  const voiceContentMatch = /^\/voice\/([^/]+)\/content$/.exec(path)
  if (voiceContentMatch && m === 'get') {
    const row = demoVoiceFiles.find((v) => String(v.id) === decodeURIComponent(voiceContentMatch[1]))
    if (!row) return miss()
    return { data: null, persisted: true, binary: 'audio/wav' }
  }
  const cdrRecordingContentMatch = /^\/cdr\/([^/]+)\/recording\/content$/.exec(path)
  if (cdrRecordingContentMatch && m === 'get') {
    const rec = S().cdr.find(
      (c) => String(c.id) === decodeURIComponent(cdrRecordingContentMatch[1]) && !c.isAi && c.talkSeconds > 0
    )
    if (!rec) return miss()
    return { data: null, persisted: true, binary: 'audio/wav' }
  }

  // ---------- TTS 预生成：单条入库 / 批量任务 / 轮询推进 / 失败重试 ----------
  if (path === '/tts/pregen' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    demoVoiceFileSeq += 1
    const id = String(demoVoiceFileSeq)
    const row: Record<string, unknown> = {
      id,
      name: String(b.name ?? `${String(b.text ?? '').slice(0, 12) || '未命名'}（TTS 预生成）`),
      fileId: `v${id}`,
      duration: Number(b.duration ?? Math.max(600, String(b.text ?? '').length * 120)),
      format: String(b.format ?? 'wav'),
      purpose: Number(b.purpose ?? 0),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled),
      createType: 2,
      createTime: now()
    }
    demoVoiceFiles.unshift(row)
    commitNow()
    return ok(row)
  }
  if (path === '/tts/pregen/batch' && m === 'post') {
    const items = Array.isArray(body) ? (body as Array<Record<string, unknown>>) : []
    demoTtsTaskSeq += 1
    const id = `tt${demoTtsTaskSeq}`
    const rows = items.slice(0, 20).map((it, idx) => ({
      seq: idx + 1,
      content: String(it.text ?? ''),
      name: String(it.name ?? ''),
      status: idx === 0 ? 1 : 0,
      voiceName: String(it.voiceName ?? it.voice ?? 'cosyvoice-v2'),
      errorMessage: '',
      retryCount: 0
    }))
    if (rows.length > 2) {
      rows[rows.length - 1].status = 3
      rows[rows.length - 1].errorMessage = '演示环境模拟合成失败（文本含不支持字符）'
    }
    demoTtsTasks.push({ id, status: 0, polls: 0, items: rows })
    commitNow()
    return ok(id)
  }
  const ttsTaskMatch = /^\/tts\/pregen\/task\/([^/]+)$/.exec(path)
  if (ttsTaskMatch && m === 'get') {
    const task = demoTtsTasks.find((t) => String(t.id) === decodeURIComponent(ttsTaskMatch[1]))
    if (!task) return miss()
    task.polls = Number(task.polls ?? 0) + 1
    const items = (task.items as Array<Record<string, unknown>>).map((it) => ({ ...it }))
    if (Number(task.status) === 0) task.status = 1
    if (Number(task.status) === 1 && Number(task.polls) >= 2) {
      items.forEach((it) => {
        if (Number(it.status) === 0) it.status = 1
      })
    }
    if (Number(task.status) === 1 && Number(task.polls) >= 3) {
      items.forEach((it) => {
        if (Number(it.status) === 1) it.status = 2
      })
      task.status = 2
    }
    const successCount = items.filter((it) => Number(it.status) === 2).length
    const failedCount = items.filter((it) => Number(it.status) === 3).length
    return ok({
      id: String(task.id),
      status: Number(task.status),
      totalCount: items.length,
      successCount,
      failedCount,
      items
    })
  }
  const ttsRetryMatch = /^\/tts\/pregen\/task\/([^/]+)\/retry-failed$/.exec(path)
  if (ttsRetryMatch && m === 'post') {
    const task = demoTtsTasks.find((t) => String(t.id) === decodeURIComponent(ttsRetryMatch[1]))
    if (!task) return miss()
    let retried = 0
    ;(task.items as Array<Record<string, unknown>>).forEach((it) => {
      if (Number(it.status) === 3) {
        it.status = 2
        it.errorMessage = ''
        it.retryCount = Number(it.retryCount ?? 0) + 1
        retried += 1
      }
    })
    if (retried > 0) task.status = 2
    const items = (task.items as Array<Record<string, unknown>>).map((it) => ({ ...it }))
    return ok({
      id: String(task.id),
      status: Number(task.status),
      totalCount: items.length,
      successCount: items.filter((it) => Number(it.status) === 2).length,
      failedCount: items.filter((it) => Number(it.status) === 3).length,
      items,
      retried
    })
  }

  // ---------- 资源服务：语音上传与播放地址（演示登记元数据，不落地字节） ----------
  if (path === '/itxinfei-callcenter-resource/file/upload' && m === 'post') {
    const form = body instanceof FormData ? body : undefined
    const file = form?.get('file')
    const fileName = file && typeof file === 'object' && 'name' in file ? String((file as File).name) : 'upload.wav'
    demoVoiceFileSeq += 1
    const fileId = `vf${demoVoiceFileSeq}`
    DEMO_UPLOADED_FILES[fileId] = fileName
    commitNow()
    return ok(fileId)
  }
  const fileUrlMatch = /^\/itxinfei-callcenter-resource\/file\/url\/([^/]+)$/.exec(path)
  if (fileUrlMatch && m === 'get') {
    const fileId = decodeURIComponent(fileUrlMatch[1])
    const known = DEMO_UPLOADED_FILES[fileId] || demoVoiceFiles.find((v) => String(v.fileId) === fileId)
    if (!known) return ok('')
    return ok(`/demo/voice/${fileId}.wav`)
  }
  // ---------- 技能组（/calling/skill：增删改、启停、坐席分配都真改 state） ----------
  if (path === '/skill/page' && m === 'get') {
    const rows = S().skillGroups.filter((row) => skillGroupMatches(row, query))
    return ok(pageOf(rows, query))
  }
  if (path === '/skill/list' && m === 'get') {
    // 真实接口只回启用中的技能组（路由/表单下拉取候选项）
    return ok(S().skillGroups.filter((row) => row.enabled !== false).map((row) => ({ id: row.id, name: row.name })))
  }
  const skillEnabledMatch = /^\/skill\/([^/]+)\/enabled$/.exec(path)
  if (skillEnabledMatch && m === 'post') {
    const row = S().skillGroups.find((g) => String(g.id) === decodeURIComponent(skillEnabledMatch[1]))
    if (!row) return miss()
    row.enabled = String(query.enabled) === 'true'
    commitNow()
    return ok(true)
  }
  const skillSeatMatch = /^\/skill\/([^/]+)\/seats\/([^/]+)$/.exec(path)
  if (skillSeatMatch && m === 'delete') {
    const group = S().skillGroups.find((g) => String(g.id) === decodeURIComponent(skillSeatMatch[1]))
    if (!group) return miss()
    const seat = S().seats.find((s) => String(s.id) === decodeURIComponent(skillSeatMatch[2]))
    if (seat) {
      seat.queues = seat.queues.filter((q) => q !== group.name)
      delete S().skillSeatLevels[`${group.id}:${seat.id}`]
    }
    commitNow()
    return ok(true)
  }
  const skillSeatsMatch = /^\/skill\/([^/]+)\/seats$/.exec(path)
  if (skillSeatsMatch) {
    const group = S().skillGroups.find((g) => String(g.id) === decodeURIComponent(skillSeatsMatch[1]))
    if (!group) return miss()
    if (m === 'get') {
      return ok(
        S().seats
          .filter((s) => s.queues.includes(group.name))
          .map((s) => ({
            seatId: s.id,
            seatNo: s.seatNo,
            name: s.name,
            extension: s.extension,
            level: S().skillSeatLevels[`${group.id}:${s.id}`] ?? 1,
            status: s.status,
            enabled: s.enabled
          }))
      )
    }
    if (m === 'post') {
      // 覆盖式分配：先清掉本组旧关系，再按提交的 seatId 重建；等级随关系一起持久化
      const items = Array.isArray(body) ? (body as Array<Record<string, unknown>>) : []
      const picked = new Map<string, number>()
      items.forEach((it) => {
        const sid = String(it.seatId ?? '')
        if (sid) picked.set(sid, Number(it.level ?? 1) || 1)
      })
      S().seats.forEach((s) => {
        s.queues = s.queues.filter((q) => q !== group.name)
        delete S().skillSeatLevels[`${group.id}:${s.id}`]
        if (picked.has(String(s.id))) {
          s.queues.push(group.name)
          S().skillSeatLevels[`${group.id}:${s.id}`] = picked.get(String(s.id)) ?? 1
        }
      })
      commitNow()
      return ok(true)
    }
  }
  const skillSyncMatch = /^\/skill\/([^/]+)\/sync$/.exec(path)
  if (skillSyncMatch && m === 'post') {
    const group = S().skillGroups.find((g) => String(g.id) === decodeURIComponent(skillSyncMatch[1]))
    if (!group) return miss()
    return ok(true)
  }
  if (path === '/skill' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    S().skillGroups.unshift({
      id: nextId('sk'),
      name: String(b.name ?? '').trim() || '未命名技能组',
      queueName: b.queueName ? String(b.queueName) : undefined,
      strategyType: b.strategyType === undefined ? 0 : Number(b.strategyType),
      fullBusyType: b.fullBusyType === undefined ? 0 : Number(b.fullBusyType),
      overflowType: b.overflowType === undefined ? 0 : Number(b.overflowType),
      overflowValue: b.overflowValue ? String(b.overflowValue) : '',
      timeOut: b.timeOut === undefined ? 60 : Number(b.timeOut),
      queueLength: b.queueLength === undefined ? 50 : Number(b.queueLength),
      musiconhold: b.musiconhold ? String(b.musiconhold) : '',
      queueVoice: b.queueVoice === undefined ? undefined : Number(b.queueVoice),
      agentVoice: b.agentVoice === undefined ? undefined : Number(b.agentVoice),
      description: b.description ? String(b.description) : '',
      enabled: b.enabled === undefined ? true : Boolean(b.enabled)
    })
    commitNow()
    return ok(true)
  }
  if (path === '/skill' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const idx = S().skillGroups.findIndex((g) => String(g.id) === String(b.id ?? ''))
    if (idx < 0) return miss()
    const old = S().skillGroups[idx]
    const merged: DemoSkillGroup = { ...old, ...(b as Partial<DemoSkillGroup>), id: old.id }
    S().skillGroups[idx] = merged
    // 组名改了要把坐席队列里的旧名字一起换掉，否则成员关系凭空丢
    if (merged.name !== old.name) {
      S().seats.forEach((s) => {
        s.queues = s.queues.map((q) => (q === old.name ? merged.name : q))
      })
    }
    commitNow()
    return ok(true)
  }
  const skillGroupDeleteMatch = /^\/skill\/([^/]+)$/.exec(path)
  if (skillGroupDeleteMatch && m === 'delete') {
    const idx = S().skillGroups.findIndex((g) => String(g.id) === decodeURIComponent(skillGroupDeleteMatch[1]))
    if (idx < 0) return miss()
    const [removed] = S().skillGroups.splice(idx, 1)
    // 真实后端会级联清理 queue_members；演示同步把坐席上的队列引用与等级摘掉
    S().seats.forEach((s) => {
      s.queues = s.queues.filter((q) => q !== removed.name)
      delete S().skillSeatLevels[`${removed.id}:${s.id}`]
    })
    commitNow()
    return ok(true)
  }
  if (path === '/trunk/page' && m === 'get') {
    // 返回整行字段（仅去掉认证密码）：编辑抽屉要回填对端/端口/传输/认证等全部表单项
    const rows = S().trunks.filter((row) => trunkMatches(row, query)).map(trunkRowOf)
    return ok(pageOf(rows, query))
  }
  if (path === '/trunk' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = nextId('t')
    const name = String(b.name ?? '')
    const host = String(b.host ?? '')
    S().trunks.push({
      id,
      name,
      trunkType: b.trunkType === undefined ? 3 : Number(b.trunkType),
      connectType: b.connectType === undefined ? 1 : Number(b.connectType),
      host,
      port: b.port === undefined ? 5060 : Number(b.port),
      transport: b.transport ? String(b.transport) : 'udp',
      lineNumber: b.lineNumber ? String(b.lineNumber) : '',
      authUsername: b.authUsername ? String(b.authUsername) : '',
      authPassword: b.authPassword ? String(b.authPassword) : '',
      fromUser: b.fromUser ? String(b.fromUser) : '',
      fromDomain: b.fromDomain ? String(b.fromDomain) : '',
      prefix: b.prefix ? String(b.prefix) : '',
      addZero: b.addZero === true,
      maxContacts: b.maxContacts === undefined ? 1 : Number(b.maxContacts),
      waitAnswerSeconds: b.waitAnswerSeconds === undefined ? 30 : Number(b.waitAnswerSeconds),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled),
      description: b.description ? String(b.description) : '',
      endpoint: `trunk_${id}`,
      status: 1,
      maxChannels: 30,
      currentChannels: 0
    })
    commitNow()
    pushOperateLog(
      {
        title: '新增线路中继',
        businessType: 'INSERT',
        url: '/trunk',
        method: 'POST',
        methodName: 'add',
        param: JSON.stringify({ name, host }),
        recordId: id
      },
      TRUNK_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/trunk' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const row = S().trunks.find((item) => item.id === String(b.id ?? ''))
    if (!row) return miss()
    // 密码只写不读：编辑时留空表示沿用原密码
    row.name = String(b.name ?? row.name)
    row.trunkType = b.trunkType === undefined ? row.trunkType : Number(b.trunkType)
    row.connectType = b.connectType === undefined ? row.connectType : Number(b.connectType)
    row.host = String(b.host ?? row.host)
    row.port = b.port === undefined ? row.port : Number(b.port)
    row.transport = b.transport ? String(b.transport) : row.transport
    row.lineNumber = b.lineNumber ? String(b.lineNumber) : row.lineNumber ?? ''
    row.authUsername = b.authUsername ? String(b.authUsername) : row.authUsername ?? ''
    row.authPassword = b.authPassword ? String(b.authPassword) : row.authPassword
    row.fromUser = b.fromUser ? String(b.fromUser) : row.fromUser ?? ''
    row.fromDomain = b.fromDomain ? String(b.fromDomain) : row.fromDomain ?? ''
    row.prefix = b.prefix ? String(b.prefix) : row.prefix ?? ''
    row.addZero = b.addZero === undefined ? row.addZero : b.addZero === true
    row.maxContacts = b.maxContacts === undefined ? row.maxContacts : Number(b.maxContacts)
    row.waitAnswerSeconds = b.waitAnswerSeconds === undefined ? row.waitAnswerSeconds : Number(b.waitAnswerSeconds)
    row.enabled = b.enabled === undefined ? row.enabled : Boolean(b.enabled)
    row.description = b.description ? String(b.description) : row.description ?? ''
    row.endpoint = row.endpoint ?? `trunk_${row.id}`
    commitNow()
    pushOperateLog(
      {
        title: '修改线路中继',
        businessType: 'UPDATE',
        url: '/trunk',
        method: 'PUT',
        methodName: 'update',
        param: JSON.stringify({ id: row.id, name: row.name, host: row.host }),
        recordId: row.id
      },
      TRUNK_CONTROLLER
    )
    return ok(true)
  }
  const trunkEnabledMatch = /^\/trunk\/([^/]+)\/enabled$/.exec(path)
  if (trunkEnabledMatch && m === 'post') {
    const row = S().trunks.find((item) => item.id === decodeURIComponent(trunkEnabledMatch[1]))
    if (!row) return miss()
    const enabled = String(query.enabled) === 'true'
    row.enabled = enabled
    row.status = enabled ? 1 : 0
    commitNow()
    pushOperateLog(
      {
        title: `${enabled ? '启用' : '停用'}线路中继`,
        businessType: 'UPDATE',
        url: `/trunk/${row.id}/enabled`,
        method: 'POST',
        methodName: 'changeEnabled',
        param: JSON.stringify({ enabled }),
        recordId: row.id
      },
      TRUNK_CONTROLLER
    )
    return ok(true)
  }
  const trunkSyncMatch = /^\/trunk\/([^/]+)\/sync$/.exec(path)
  if (trunkSyncMatch && m === 'post') {
    const row = S().trunks.find((item) => item.id === decodeURIComponent(trunkSyncMatch[1]))
    if (!row) return miss()
    // 重新下发后通道占用回落，表示端点已重建
    row.currentChannels = Math.min(row.currentChannels ?? 0, 1)
    commitNow()
    pushOperateLog(
      {
        title: '重新下发线路中继',
        businessType: 'UPDATE',
        url: `/trunk/${row.id}/sync`,
        method: 'POST',
        methodName: 'sync',
        recordId: row.id
      },
      TRUNK_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/trunk/import' && m === 'post') {
    const raw = body && typeof body === 'object' ? (body as Record<string, unknown>) : {}
    pushOperateLog(
      {
        title: '导入线路中继',
        businessType: 'IMPORT',
        url: '/trunk/import',
        method: 'POST',
        methodName: 'import',
        param: JSON.stringify({ fileName: String(raw.fileName ?? '') })
      },
      TRUNK_CONTROLLER
    )
    return ok(true)
  }
  const trunkIdMatch = /^\/trunk\/([^/]+)$/.exec(path)
  if (trunkIdMatch) {
    const row = S().trunks.find((item) => item.id === decodeURIComponent(trunkIdMatch[1]))
    if (!row) return miss()
    if (m === 'get') return ok(trunkRowOf(row))
    if (m === 'delete') {
      S().trunks = S().trunks.filter((item) => item.id !== row.id)
      commitNow()
      pushOperateLog(
        {
          title: '删除线路中继',
          businessType: 'DELETE',
          url: `/trunk/${row.id}`,
          method: 'DELETE',
          methodName: 'remove',
          recordId: row.id
        },
        TRUNK_CONTROLLER
      )
      return ok(true)
    }
  }
  // ---------- 号码管理（主叫/被叫显号，绑定中继） ----------
  if (path === '/number/page' && m === 'get') {
    const phone = String(query.phone ?? '').trim()
    const type = Number(query.type)
    const enabledRaw = query.enabled
    const wantEnabled = enabledRaw === undefined || enabledRaw === '' ? null : String(enabledRaw) === 'true'
    const list = demoNumbers.filter((v) => {
      if (phone && !String(v.phone).includes(phone)) return false
      if (!Number.isNaN(type) && Number(v.type) !== type) return false
      if (wantEnabled !== null && Boolean(v.enabled) !== wantEnabled) return false
      return true
    })
    return ok(pageOf(list, query))
  }
  if (path === '/number' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = nextId('n')
    demoNumbers.unshift({
      id,
      phone: String(b.phone ?? ''),
      type: Number(b.type ?? 1),
      area: String(b.area ?? ''),
      trunkId: String(b.trunkId ?? ''),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled)
    })
    commitNow()
    pushOperateLog(
      {
        title: `新增号码 ${b.phone ?? ''}`,
        businessType: 'INSERT',
        url: '/number',
        method: 'POST',
        methodName: 'add',
        param: JSON.stringify({ phone: b.phone ?? '', type: b.type ?? 1 }),
        recordId: id
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/number' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const row = demoNumbers.find((item) => item.id === String(b.id ?? ''))
    if (!row) return miss()
    if (b.phone !== undefined) row.phone = String(b.phone)
    if (b.type !== undefined) row.type = Number(b.type)
    if (b.area !== undefined) row.area = String(b.area)
    if (b.trunkId !== undefined) row.trunkId = String(b.trunkId)
    if (b.enabled !== undefined) row.enabled = Boolean(b.enabled)
    commitNow()
    pushOperateLog(
      {
        title: `修改号码 ${row.phone}`,
        businessType: 'UPDATE',
        url: '/number',
        method: 'PUT',
        methodName: 'update',
        param: JSON.stringify({ id: row.id, phone: row.phone }),
        recordId: String(row.id)
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const numberEnabledMatch = /^\/number\/([^/]+)\/enabled$/.exec(path)
  if (numberEnabledMatch && m === 'post') {
    const row = demoNumbers.find((item) => item.id === decodeURIComponent(numberEnabledMatch[1]))
    if (!row) return miss()
    const enabled = String(query.enabled) === 'true'
    row.enabled = enabled
    commitNow()
    pushOperateLog(
      {
        title: `${enabled ? '启用' : '停用'}号码 ${row.phone}`,
        businessType: 'UPDATE',
        url: `/number/${row.id}/enabled`,
        method: 'POST',
        methodName: 'changeEnabled',
        param: JSON.stringify({ enabled }),
        recordId: String(row.id)
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const numberIdMatch = /^\/number\/([^/]+)$/.exec(path)
  if (numberIdMatch) {
    const row = demoNumbers.find((item) => item.id === decodeURIComponent(numberIdMatch[1]))
    if (!row) return miss()
    if (m === 'delete') {
      demoNumbers.splice(demoNumbers.indexOf(row), 1)
      commitNow()
      pushOperateLog(
        {
          title: `删除号码 ${row.phone}`,
          businessType: 'DELETE',
          url: `/number/${row.id}`,
          method: 'DELETE',
          methodName: 'remove',
          recordId: String(row.id)
        },
        DEMO_RESOURCE_CONTROLLER
      )
      return ok(true)
    }
    if (m === 'get') return ok(row)
  }
  // ---------- DID 归属（号码进来后决定走哪条中继、哪个路由） ----------
  if (path === '/did/check' && m === 'get') {
    const digits = normalizePhone(query.phone)
    const tenant = String(query.channelTenant ?? 'ITXINFEI')
    const endpointId = String(query.endpointId ?? '')
    const row = demoDids.find((item) => String(item.phone) === digits)
    if (row && row.enabled) {
      const route = demoRoutes.find((item) => item.id === row.routeId)
      return ok({ allowed: true, reason: '允许接入', tenant, didId: row.id, routeId: row.routeId ?? '', routeName: route?.name ?? '', endpointId })
    }
    if (row && !row.enabled) {
      return ok({ allowed: false, reason: '该 DID 已停用，拒绝接入', tenant, didId: row.id, routeId: row.routeId ?? '', routeName: '', endpointId })
    }
    return ok({ allowed: false, reason: '未分配 DID，按默认规则拒绝接入', tenant, didId: '', routeId: '', routeName: '', endpointId })
  }
  const didRowsOf = (): Array<Record<string, unknown>> => demoDids.map((item) => {
    const trunk = S().trunks.find((t) => t.id === String(item.trunkId))
    const route = demoRoutes.find((r) => r.id === item.routeId)
    return { ...item, trunkName: trunk?.name ?? '', routeName: route?.name ?? '' }
  })
  if (path === '/did/page' && m === 'get') {
    const phone = String(query.phone ?? '').trim()
    const enabledRaw = query.enabled
    const wantEnabled = enabledRaw === undefined || enabledRaw === '' ? null : String(enabledRaw) === 'true'
    const list = didRowsOf().filter((v) => {
      if (phone && !String(v.phone).includes(phone)) return false
      if (query.trunkId && String(v.trunkId) !== String(query.trunkId)) return false
      if (query.routeId && String(v.routeId ?? '') !== String(query.routeId)) return false
      if (wantEnabled !== null && Boolean(v.enabled) !== wantEnabled) return false
      return true
    })
    return ok(pageOf(list, query))
  }
  if (path === '/did' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = nextId('d')
    demoDids.unshift({
      id,
      phone: normalizePhone(b.phone),
      trunkId: String(b.trunkId ?? ''),
      routeId: b.routeId === undefined || b.routeId === null ? null : String(b.routeId),
      description: String(b.description ?? ''),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled)
    })
    commitNow()
    pushOperateLog(
      {
        title: `新增 DID ${b.phone ?? ''}`,
        businessType: 'INSERT',
        url: '/did',
        method: 'POST',
        methodName: 'add',
        param: JSON.stringify({ phone: b.phone ?? '', trunkId: b.trunkId ?? '' }),
        recordId: id
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/did' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const row = demoDids.find((item) => item.id === String(b.id ?? ''))
    if (!row) return miss()
    if (b.phone !== undefined) row.phone = normalizePhone(b.phone)
    if (b.trunkId !== undefined) row.trunkId = String(b.trunkId)
    if (b.routeId !== undefined) row.routeId = b.routeId === null ? null : String(b.routeId)
    if (b.description !== undefined) row.description = String(b.description)
    if (b.enabled !== undefined) row.enabled = Boolean(b.enabled)
    commitNow()
    pushOperateLog(
      {
        title: `修改 DID ${row.phone}`,
        businessType: 'UPDATE',
        url: '/did',
        method: 'PUT',
        methodName: 'update',
        param: JSON.stringify({ id: row.id, phone: row.phone }),
        recordId: String(row.id)
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const didEnabledMatch = /^\/did\/([^/]+)\/enabled$/.exec(path)
  if (didEnabledMatch && m === 'post') {
    const row = demoDids.find((item) => item.id === decodeURIComponent(didEnabledMatch[1]))
    if (!row) return miss()
    const enabled = String(query.enabled) === 'true'
    row.enabled = enabled
    commitNow()
    pushOperateLog(
      {
        title: `${enabled ? '启用' : '停用'} DID ${row.phone}`,
        businessType: 'UPDATE',
        url: `/did/${row.id}/enabled`,
        method: 'POST',
        methodName: 'changeEnabled',
        param: JSON.stringify({ enabled }),
        recordId: String(row.id)
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const didIdMatch = /^\/did\/([^/]+)$/.exec(path)
  if (didIdMatch) {
    const row = demoDids.find((item) => item.id === decodeURIComponent(didIdMatch[1]))
    if (!row) return miss()
    if (m === 'delete') {
      demoDids.splice(demoDids.indexOf(row), 1)
      commitNow()
      pushOperateLog(
        {
          title: `删除 DID ${row.phone}`,
          businessType: 'DELETE',
          url: `/did/${row.id}`,
          method: 'DELETE',
          methodName: 'remove',
          recordId: String(row.id)
        },
        DEMO_RESOURCE_CONTROLLER
      )
      return ok(true)
    }
    if (m === 'get') {
      const trunk = S().trunks.find((t) => t.id === String(row.trunkId))
      const route = demoRoutes.find((r) => r.id === row.routeId)
      return ok({ ...row, trunkName: trunk?.name ?? '', routeName: route?.name ?? '' })
    }
  }
  // ---------- 路由：match 必须排在 /{id} 通配之前 ----------
  if (path === '/route/match' && m === 'get') {
    const digits = normalizePhone(query.number)
    const type = Number(query.type)
    const hasType = !Number.isNaN(type)
    const candidates = demoRoutes.filter((row) => row.enabled && (!hasType || Number(row.type) === type))
    const exact = candidates.find((row) => String(row.routeNum ?? '') !== '' && String(row.routeNum) === digits)
    if (exact) return ok(exact)
    const best = candidates.slice().sort((a, b) => Number(a.level ?? 9) - Number(b.level ?? 9))[0]
    return ok(best ?? null)
  }
  if (path === '/route/page' && m === 'get') {
    const name = String(query.name ?? '').trim()
    const routeNum = String(query.routeNum ?? '').trim()
    const type = Number(query.type)
    const routeType = Number(query.routeType)
    const enabledRaw = query.enabled
    const wantEnabled = enabledRaw === undefined || enabledRaw === '' ? null : String(enabledRaw) === 'true'
    const list = demoRoutes.filter((v) => {
      if (name && !String(v.name).includes(name)) return false
      if (routeNum && !String(v.routeNum ?? '').includes(routeNum)) return false
      if (!Number.isNaN(type) && Number(v.type) !== type) return false
      if (!Number.isNaN(routeType) && Number(v.routeType) !== routeType) return false
      if (wantEnabled !== null && Boolean(v.enabled) !== wantEnabled) return false
      return true
    })
    return ok(pageOf(list, query))
  }
  if (path === '/route' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = nextId('r')
    demoRoutes.push({
      id,
      name: String(b.name ?? ''),
      routeNum: String(b.routeNum ?? ''),
      type: Number(b.type ?? 1),
      level: Number(b.level ?? 9),
      scheduleId: b.scheduleId === undefined ? null : String(b.scheduleId),
      routeType: Number(b.routeType ?? 4),
      routeValue: String(b.routeValue ?? ''),
      description: String(b.description ?? ''),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled)
    })
    commitNow()
    pushOperateLog(
      {
        title: `新增路由 ${b.name ?? ''}`,
        businessType: 'INSERT',
        url: '/route',
        method: 'POST',
        methodName: 'add',
        param: JSON.stringify({ name: b.name ?? '', routeType: b.routeType ?? 4 }),
        recordId: id
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/route' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const row = demoRoutes.find((item) => item.id === String(b.id ?? ''))
    if (!row) return miss()
    if (b.name !== undefined) row.name = String(b.name)
    if (b.routeNum !== undefined) row.routeNum = String(b.routeNum)
    if (b.type !== undefined) row.type = Number(b.type)
    if (b.level !== undefined) row.level = Number(b.level)
    if (b.scheduleId !== undefined) row.scheduleId = b.scheduleId === null ? null : String(b.scheduleId)
    if (b.routeType !== undefined) row.routeType = Number(b.routeType)
    if (b.routeValue !== undefined) row.routeValue = String(b.routeValue)
    if (b.description !== undefined) row.description = String(b.description)
    if (b.enabled !== undefined) row.enabled = Boolean(b.enabled)
    commitNow()
    pushOperateLog(
      {
        title: `修改路由 ${row.name}`,
        businessType: 'UPDATE',
        url: '/route',
        method: 'PUT',
        methodName: 'update',
        param: JSON.stringify({ id: row.id, name: row.name }),
        recordId: String(row.id)
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const routeEnabledMatch = /^\/route\/([^/]+)\/enabled$/.exec(path)
  if (routeEnabledMatch && m === 'post') {
    const row = demoRoutes.find((item) => item.id === decodeURIComponent(routeEnabledMatch[1]))
    if (!row) return miss()
    const enabled = String(query.enabled) === 'true'
    row.enabled = enabled
    commitNow()
    pushOperateLog(
      {
        title: `${enabled ? '启用' : '停用'}路由 ${row.name}`,
        businessType: 'UPDATE',
        url: `/route/${row.id}/enabled`,
        method: 'POST',
        methodName: 'changeEnabled',
        param: JSON.stringify({ enabled }),
        recordId: String(row.id)
      },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const routeIdMatch = /^\/route\/([^/]+)$/.exec(path)
  if (routeIdMatch) {
    const row = demoRoutes.find((item) => item.id === decodeURIComponent(routeIdMatch[1]))
    if (!row) return miss()
    if (m === 'delete') {
      demoRoutes.splice(demoRoutes.indexOf(row), 1)
      commitNow()
      pushOperateLog(
        {
          title: `删除路由 ${row.name}`,
          businessType: 'DELETE',
          url: `/route/${row.id}`,
          method: 'DELETE',
          methodName: 'remove',
          recordId: String(row.id)
        },
        DEMO_RESOURCE_CONTROLLER
      )
      return ok(true)
    }
    if (m === 'get') return ok(row)
  }
  // ---------- IVR 流程编排（status 为 boolean） ----------
  if (path === '/ivr-flow/page' && m === 'get') {
    const routeName = String(query.routeName ?? '').trim()
    const routeCode = String(query.routeCode ?? '').trim()
    const statusRaw = query.status
    const wantStatus = statusRaw === undefined || statusRaw === '' ? null : String(statusRaw) === 'true'
    const type = Number(query.type)
    const list = demoIvrFlows.filter((v) => {
      if (routeName && !String(v.routeName).includes(routeName)) return false
      if (routeCode && !String(v.routeCode).includes(routeCode)) return false
      if (wantStatus !== null && Boolean(v.status) !== wantStatus) return false
      if (!Number.isNaN(type) && Number(v.type) !== type) return false
      return true
    }).map(({ flow, ...rest }) => rest)
    return ok(pageOf(list, query))
  }
  if (path === '/ivr-flow' && m === 'post') {
    const b = (body ?? {}) as Record<string, unknown>
    const id = nextId('f')
    const row: Record<string, unknown> = {
      id,
      routeCode: String(b.routeCode ?? ''),
      routeName: String(b.routeName ?? ''),
      callingReg: String(b.callingReg ?? ''),
      calledReg: String(b.calledReg ?? ''),
      process: Number(b.process ?? 1),
      priority: Number(b.priority ?? 9),
      status: b.status === undefined ? true : Boolean(b.status),
      type: Number(b.type ?? 1),
      createTime: now(),
      updateTime: now(),
      flow: Array.isArray(b.flow) ? b.flow : []
    }
    demoIvrFlows.unshift(row)
    commitNow()
    pushOperateLog(
      {
        title: `新建 IVR 流程 ${row.routeName}`,
        businessType: 'INSERT',
        url: '/ivr-flow',
        method: 'POST',
        methodName: 'create',
        param: JSON.stringify({ routeCode: row.routeCode, routeName: row.routeName }),
        recordId: id
      },
      DEMO_ASTER_CONTROLLER
    )
    return ok(id)
  }
  if (path === '/ivr-flow' && m === 'put') {
    const b = (body ?? {}) as Record<string, unknown>
    const row = demoIvrFlows.find((item) => item.id === String(b.id ?? ''))
    if (!row) return miss()
    const keepCreate = String(row.createTime ?? '')
    const next = { ...row, ...b, id: row.id } as Record<string, unknown>
    next.updateTime = now()
    next.createTime = keepCreate
    if (!Array.isArray(next.flow)) next.flow = row.flow
    demoIvrFlows[demoIvrFlows.indexOf(row)] = next
    commitNow()
    pushOperateLog(
      {
        title: `修改 IVR 流程 ${next.routeName}`,
        businessType: 'UPDATE',
        url: '/ivr-flow',
        method: 'PUT',
        methodName: 'update',
        param: JSON.stringify({ id: next.id, routeName: next.routeName }),
        recordId: String(next.id)
      },
      DEMO_ASTER_CONTROLLER
    )
    return ok(true)
  }  const ivrStatusMatch = /^\/ivr-flow\/([^/]+)\/status$/.exec(path)
  if (ivrStatusMatch && m === 'post') {
    const row = demoIvrFlows.find((item) => item.id === decodeURIComponent(ivrStatusMatch[1]))
    if (!row) return miss()
    row.status = String(query.status) === 'true'
    row.updateTime = now()
    commitNow()
    pushOperateLog(
      {
        title: `${row.status ? '启用' : '停用'} IVR 流程 ${row.routeName}`,
        businessType: 'UPDATE',
        url: `/ivr-flow/${row.id}/status`,
        method: 'POST',
        methodName: 'changeStatus',
        param: JSON.stringify({ status: row.status }),
        recordId: String(row.id)
      },
      DEMO_ASTER_CONTROLLER
    )
    return ok(true)
  }
  const ivrIdMatch = /^\/ivr-flow\/([^/]+)$/.exec(path)
  if (ivrIdMatch) {
    const row = demoIvrFlows.find((item) => item.id === decodeURIComponent(ivrIdMatch[1]))
    if (!row) return miss()
    if (m === 'delete') {
      demoIvrFlows.splice(demoIvrFlows.indexOf(row), 1)
      commitNow()
      pushOperateLog(
        {
          title: `删除 IVR 流程 ${row.routeName}`,
          businessType: 'DELETE',
          url: `/ivr-flow/${row.id}`,
          method: 'DELETE',
          methodName: 'remove',
          recordId: String(row.id)
        },
        DEMO_ASTER_CONTROLLER
      )
      return ok(true)
    }
    if (m === 'get') return ok(row)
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
    if (row) row.status = 'RESERVED'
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
    if (row) row.status = 'RELEASED'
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
  if (path === '/agent/model/list' && m === 'get') {
    return ok(S().models.map((row) => ({ id: row.id, name: row.name, provider: row.provider, type: row.type, model: row.model })))
  }
  if (path === '/agent/voice/list' && m === 'get') {
    const modelId = String(query.modelId ?? '').trim()
    const rows = S().voices
      .filter((row) => !modelId || row.modelId === modelId)
      .map((row) => ({ id: row.id, name: row.name, voiceId: row.voiceId, modelId: row.modelId, createType: row.createType }))
    return ok(rows)
  }
  if (path === '/agent/page' && m === 'get') {
    let list = S().agents.slice()
    const name = String(query.name ?? '').trim()
    if (name) list = list.filter((row) => row.name.includes(name))
    const provider = String(query.provider ?? '').trim()
    if (provider) list = list.filter((row) => String(row.provider).includes(provider))
    if (query.status !== undefined && query.status !== null && String(query.status) !== '') {
      const status = String(query.status) === 'true'
      list = list.filter((row) => row.status === status)
    }
    return ok(pageOf(list.map((row) => {
      const modelRow = S().models.find((item) => item.id === row.modelId)
      const voiceRow = S().voices.find((item) => item.voiceId === row.voice)
      return { ...row, model: modelRow?.model ?? row.model, voice: voiceRow?.name ?? row.voice }
    }), query))
  }
  if (path === '/agent' && m === 'post') {
    const row: DemoAgentRow = {
      id: nextId('ag'),
      name: String(query.name ?? ''),
      provider: String(query.provider ?? ''),
      description: query.description ? String(query.description) : undefined,
      modelId: String(query.modelId ?? ''),
      model: S().models.find((item) => item.id === query.modelId)?.model ?? undefined,
      voice: query.voice ? String(query.voice) : undefined,
      greeting: query.greeting ? String(query.greeting) : undefined,
      instructions: query.instructions ? String(query.instructions) : undefined,
      turnDetectionThreshold: query.turnDetectionThreshold === undefined ? 0.5 : Number(query.turnDetectionThreshold),
      silenceDurationMs: query.silenceDurationMs === undefined ? 800 : Number(query.silenceDurationMs),
      idleTimeoutMs: query.idleTimeoutMs === undefined || query.idleTimeoutMs === null ? null : Number(query.idleTimeoutMs),
      idleHangupCount: query.idleHangupCount === undefined || query.idleHangupCount === null ? null : Number(query.idleHangupCount),
      idleHangupText: query.idleHangupText ? String(query.idleHangupText) : undefined,
      modelParams: query.modelParams && typeof query.modelParams === 'object' ? query.modelParams as Record<string, unknown> : null,
      status: String(query.status) !== 'false',
      createTime: now(),
      createUserName: 'admin'
    }
    S().agents.push(row)
    commitNow()
    return ok(true)
  }
  if (path === '/agent' && m === 'put') {
    const row = S().agents.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    const modelRow = S().models.find((item) => item.id === query.modelId)
    Object.assign(row, {
      name: String(query.name ?? row.name),
      provider: String(query.provider ?? row.provider),
      description: query.description === undefined ? row.description : String(query.description),
      modelId: String(query.modelId ?? row.modelId ?? ''),
      model: modelRow?.model ?? row.model,
      voice: query.voice === undefined ? row.voice : (query.voice ? String(query.voice) : undefined),
      greeting: query.greeting === undefined ? row.greeting : (query.greeting ? String(query.greeting) : undefined),
      instructions: query.instructions === undefined ? row.instructions : (query.instructions ? String(query.instructions) : undefined),
      turnDetectionThreshold: query.turnDetectionThreshold === undefined ? row.turnDetectionThreshold : Number(query.turnDetectionThreshold),
      silenceDurationMs: query.silenceDurationMs === undefined ? row.silenceDurationMs : Number(query.silenceDurationMs),
      idleTimeoutMs: query.idleTimeoutMs === undefined ? row.idleTimeoutMs : (query.idleTimeoutMs === null ? null : Number(query.idleTimeoutMs)),
      idleHangupCount: query.idleHangupCount === undefined ? row.idleHangupCount : (query.idleHangupCount === null ? null : Number(query.idleHangupCount)),
      idleHangupText: query.idleHangupText === undefined ? row.idleHangupText : (query.idleHangupText ? String(query.idleHangupText) : undefined),
      modelParams: query.modelParams === undefined ? row.modelParams : (query.modelParams && typeof query.modelParams === 'object' ? query.modelParams as Record<string, unknown> : null),
      status: query.status === undefined ? row.status : String(query.status) !== 'false'
    })
    commitNow()
    return ok(true)
  }
  const agentIdMatch = /^\/agent\/([^/]+)(\/(status))?$/.exec(path)
  if (agentIdMatch) {
    const row = S().agents.find((item) => item.id === agentIdMatch[1])
    if (!row) return miss()
    if (!agentIdMatch[3] && m === 'get') {
      const modelRow = S().models.find((item) => item.id === row.modelId)
      const voiceRow = S().voices.find((item) => item.voiceId === row.voice)
      return ok({ ...row, model: modelRow?.model ?? row.model, voice: voiceRow?.name ?? row.voice })
    }
    if (agentIdMatch[3] === 'status' && m === 'post') {
      row.status = String(query.status) !== 'false'
      commitNow()
      return ok(true)
    }
    if (!agentIdMatch[3] && m === 'delete') {
      S().agents = S().agents.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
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
  // ---------- 号码池与成员（type=1 按权重随机取号 / type=2 轮询取号；演示可增删改） ----------
  const poolRowsOf = (): Array<Record<string, unknown>> => demoPools.map((p) => ({ ...p, memberCount: (demoPoolMembers[String(p.id)] ?? []).length }))
  if ((path === '/number-pool/page' || path === '/number-pool/list') && m === 'get') {
    const name = String(query.name ?? '').trim()
    const typeRaw = query.type
    const enabledRaw = query.enabled
    const wantEnabled = enabledRaw === undefined || enabledRaw === '' ? null : String(enabledRaw) === 'true'
    const list = poolRowsOf().filter((v) => {
      if (name && !String(v.name).includes(name)) return false
      if (typeRaw !== undefined && typeRaw !== '' && Number(v.type) !== Number(typeRaw)) return false
      if (wantEnabled !== null && Boolean(v.enabled) !== wantEnabled) return false
      return true
    })
    if (path === '/number-pool/list') return ok(list)
    return ok(pageOf(list, query))
  }
  if (path === '/number-pool' && m === 'post') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const row = {
      id: nextId('p'),
      name: String(b.name ?? ''),
      type: b.type === undefined || b.type === null ? 1 : Number(b.type),
      description: String(b.description ?? ''),
      enabled: b.enabled === undefined ? true : Boolean(b.enabled)
    }
    demoPools.push(row)
    commitNow()
    pushOperateLog(
      { title: '新增号码池', businessType: 'INSERT', url: '/number-pool', method: 'POST', methodName: 'createNumberPool', param: JSON.stringify({ name: row.name, type: row.type }), recordId: row.id },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  if (path === '/number-pool' && m === 'put') {
    const b = (body ?? query ?? {}) as Record<string, unknown>
    const row = demoPools.find((item) => String(item.id) === String(b.id ?? ''))
    if (row) {
      if (b.name !== undefined) row.name = String(b.name)
      if (b.type !== undefined) row.type = Number(b.type)
      if (b.description !== undefined) row.description = String(b.description)
      if (b.enabled !== undefined) row.enabled = Boolean(b.enabled)
      commitNow()
      pushOperateLog(
        { title: '修改号码池', businessType: 'UPDATE', url: '/number-pool', method: 'PUT', methodName: 'updateNumberPool', param: JSON.stringify({ id: row.id, name: row.name, type: row.type }), recordId: String(row.id) },
        DEMO_RESOURCE_CONTROLLER
      )
    }
    return ok(true)
  }
  const poolEnabledMatch = /^\/number-pool\/([^/]+)\/enabled$/.exec(path)
  if (poolEnabledMatch && m === 'post') {
    const row = demoPools.find((item) => String(item.id) === decodeURIComponent(poolEnabledMatch[1]))
    if (row) {
      row.enabled = String(query.enabled) === 'true'
      commitNow()
      pushOperateLog(
        { title: '启停号码池', businessType: 'UPDATE', url: path, method: 'POST', methodName: 'changeNumberPoolEnabled', param: JSON.stringify({ id: row.id, enabled: row.enabled }), recordId: String(row.id) },
        DEMO_RESOURCE_CONTROLLER
      )
    }
    return ok(true)
  }
  const poolNextMatch = /^\/number-pool\/([^/]+)\/next$/.exec(path)
  if (poolNextMatch && m === 'get') {
    const poolId = decodeURIComponent(poolNextMatch[1])
    const pool = demoPools.find((item) => String(item.id) === poolId)
    const members = (demoPoolMembers[poolId] ?? []).filter((x) => x.enabled)
    if (!pool || members.length === 0) return ok(null)
    let picked: Record<string, unknown> | undefined
    if (Number(pool.type) === 2) {
      const cursor = poolCursor[poolId] ?? -1
      const next = (cursor + 1) % members.length
      poolCursor[poolId] = next
      picked = members[next]
    } else {
      const totalWeight = members.reduce((sum, x) => sum + Number(x.weight ?? 0), 0)
      let roll = totalWeight > 0 ? Math.floor(Math.random() * totalWeight) : Math.floor(Math.random() * members.length)
      for (const item of members) {
        roll -= Number(item.weight ?? 0)
        if (roll < 0) { picked = item; break }
      }
      picked = picked ?? members[0]
    }
    commitNow()
    return ok({ numberId: picked.numberId, phone: picked.phone, area: picked.area, poolId, poolType: Number(pool.type) })
  }
  const poolNumbersMatch = /^\/number-pool\/([^/]+)\/numbers$/.exec(path)
  if (poolNumbersMatch) {
    const poolId = decodeURIComponent(poolNumbersMatch[1])
    if (m === 'get') return ok(demoPoolMembers[poolId] ?? [])
    if (m === 'post') {
      const assigns: unknown[] = Array.isArray(body) ? body : (Array.isArray(query.assigns) ? query.assigns : [])
      let changed = 0
      const bucket = demoPoolMembers[poolId] ?? (demoPoolMembers[poolId] = [])
      for (const raw of assigns) {
        const item = raw as Record<string, unknown>
        const numberId = String(item.numberId ?? '')
        if (!numberId) continue
        const exist = bucket.find((x) => String(x.numberId) === numberId)
        if (exist) {
          if (item.weight !== undefined) exist.weight = Number(item.weight)
        } else {
          bucket.push({
            numberId,
            phone: String(item.phone ?? ''),
            type: item.type === undefined ? undefined : Number(item.type),
            area: item.area === undefined ? undefined : String(item.area),
            weight: item.weight === undefined ? 0 : Number(item.weight),
            enabled: true
          })
        }
        changed++
      }
      if (changed > 0) commitNow()
      return ok(true)
    }
  }
  const poolNumberItemMatch = /^\/number-pool\/([^/]+)\/numbers\/([^/]+)$/.exec(path)
  if (poolNumberItemMatch && m === 'delete') {
    const poolId = decodeURIComponent(poolNumberItemMatch[1])
    const numberId = decodeURIComponent(poolNumberItemMatch[2])
    demoPoolMembers[poolId] = (demoPoolMembers[poolId] ?? []).filter((x) => String(x.numberId) !== numberId)
    commitNow()
    pushOperateLog(
      { title: '移出号码池号码', businessType: 'DELETE', url: path, method: 'DELETE', methodName: 'removeNumberPoolNumber', param: JSON.stringify({ poolId, numberId }), recordId: numberId },
      DEMO_RESOURCE_CONTROLLER
    )
    return ok(true)
  }
  const poolIdMatch = /^\/number-pool\/([^/]+)$/.exec(path)
  if (poolIdMatch) {
    const poolId = decodeURIComponent(poolIdMatch[1])
    if (m === 'get') return ok(demoPools.find((item) => String(item.id) === poolId) ?? null)
    if (m === 'delete') {
      const idx = demoPools.findIndex((item) => String(item.id) === poolId)
      if (idx >= 0) {
        const [row] = demoPools.splice(idx, 1)
        delete demoPoolMembers[poolId]
        commitNow()
        pushOperateLog(
          { title: '删除号码池', businessType: 'DELETE', url: path, method: 'DELETE', methodName: 'removeNumberPool', param: JSON.stringify({ id: poolId }), recordId: poolId },
          DEMO_RESOURCE_CONTROLLER
        )
      }
      return ok(true)
    }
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

  // ================= 补页：日程 / 服务评价 / 画像 / 变量 / 知识库 / 提示词 =================
  if (path === '/schedule/page' && m === 'get') {
    const rows = S().schedules.filter((row) => {
      if (query.name && !String(row.name).includes(String(query.name))) return false
      if (query.type !== undefined && String(query.type) !== '' && Number(row.type) !== Number(query.type)) return false
      if (query.enabled !== undefined && String(query.enabled) !== '' && Boolean(row.enabled) !== (String(query.enabled) === 'true')) return false
      return true
    })
    return ok(pageOf(rows, query))
  }
  if (path === '/schedule/list' && m === 'get') return ok(S().schedules.slice())
  if (path === '/schedule' && m === 'post') {
    S().schedules.push({
      id: nextId('s'),
      name: String(query.name ?? ''),
      level: query.level === undefined ? 1 : Number(query.level),
      type: query.type === undefined ? 0 : Number(query.type),
      startDay: query.startDay ? String(query.startDay) : undefined,
      endDay: query.endDay ? String(query.endDay) : undefined,
      startTime: query.startTime ? String(query.startTime) : undefined,
      endTime: query.endTime ? String(query.endTime) : undefined,
      workCycle: query.workCycle ? String(query.workCycle) : undefined,
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false'
    })
    commitNow()
    return ok(true)
  }
  if (path === '/schedule' && m === 'put') {
    const row = S().schedules.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      name: String(query.name ?? row.name),
      level: query.level === undefined ? row.level : Number(query.level),
      type: query.type === undefined ? row.type : Number(query.type),
      startDay: query.startDay === undefined ? row.startDay : String(query.startDay),
      endDay: query.endDay === undefined ? row.endDay : String(query.endDay),
      startTime: query.startTime === undefined ? row.startTime : String(query.startTime),
      endTime: query.endTime === undefined ? row.endTime : String(query.endTime),
      workCycle: query.workCycle === undefined ? row.workCycle : String(query.workCycle),
      enabled: query.enabled === undefined ? row.enabled : String(query.enabled) !== 'false'
    })
    commitNow()
    return ok(true)
  }
  const scheduleIdMatch = /^\/schedule\/([^/]+)(\/(enabled))?$/.exec(path)
  if (scheduleIdMatch) {
    const row = S().schedules.find((item) => item.id === scheduleIdMatch[1])
    if (!row) return miss()
    if (scheduleIdMatch[3] === 'enabled' && m === 'post') {
      row.enabled = String(query.enabled) !== 'false'
      commitNow()
      return ok(true)
    }
    if (!scheduleIdMatch[3] && m === 'delete') {
      S().schedules = S().schedules.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }

  if (path === '/service-eval/setting' && m === 'get') return ok({ ...S().evalSetting })
  if (path === '/service-eval/setting' && m === 'put') {
    Object.assign(S().evalSetting, {
      mode: query.mode === undefined ? S().evalSetting.mode : Number(query.mode),
      promptFile: query.promptFile === undefined ? S().evalSetting.promptFile : String(query.promptFile),
      keyTimeoutSeconds: query.keyTimeoutSeconds === undefined ? S().evalSetting.keyTimeoutSeconds : Number(query.keyTimeoutSeconds),
      repeatTimes: query.repeatTimes === undefined ? S().evalSetting.repeatTimes : Number(query.repeatTimes),
      allowComment: query.allowComment === undefined ? S().evalSetting.allowComment : String(query.allowComment) === 'true',
      autoTicketOnLow: query.autoTicketOnLow === undefined ? S().evalSetting.autoTicketOnLow : Number(query.autoTicketOnLow),
      enabled: query.enabled === undefined ? S().evalSetting.enabled : String(query.enabled) !== 'false'
    })
    commitNow()
    return ok(true)
  }
  if (path === '/service-eval/summary' && m === 'get') return ok(evalSummaryOf())
  if (path === '/service-eval/record/page' && m === 'get') {
    const min = query.scoreMin === undefined || query.scoreMin === '' ? undefined : Number(query.scoreMin)
    const max = query.scoreMax === undefined || query.scoreMax === '' ? undefined : Number(query.scoreMax)
    const evaluated = query.evaluated === undefined || String(query.evaluated) === '' ? undefined : String(query.evaluated) === 'true'
    const begin = query.beginTime ? String(query.beginTime) : ''
    const end = query.endTime ? String(query.endTime) : ''
    const rows = S().evalRecords.filter((r) => {
      if (query.phone && !String(r.phone ?? '').includes(String(query.phone))) return false
      if (query.extension && String(r.extension ?? '') !== String(query.extension)) return false
      if (evaluated !== undefined && Boolean(r.evaluated) !== evaluated) return false
      if (min !== undefined && (typeof r.score !== 'number' || r.score < min)) return false
      if (max !== undefined && (typeof r.score !== 'number' || r.score > max)) return false
      const time = String(r.createTime ?? '')
      if (begin && time < begin) return false
      if (end && time > end) return false
      return true
    }).sort((a, b) => String(b.createTime ?? '').localeCompare(String(a.createTime ?? '')))
    return ok(pageOf(rows, query))
  }

  if (path === '/agent-profile/page' && m === 'get') {
    const rows = S().profiles.filter((row) => {
      if (query.title && !String(row.title).includes(String(query.title))) return false
      if (query.enabled !== undefined && String(query.enabled) !== '' && Boolean(row.enabled) !== (String(query.enabled) === 'true')) return false
      return true
    })
    return ok(pageOf(rows, query))
  }
  if (path === '/agent-profile' && m === 'post') {
    S().profiles.push({
      id: nextId('p'),
      title: String(query.title ?? ''),
      template: query.template ? String(query.template) : '',
      name: query.name ? String(query.name) : null,
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false',
      createTime: now(),
      updateTime: now()
    })
    commitNow()
    return ok(true)
  }
  if (path === '/agent-profile' && m === 'put') {
    const row = S().profiles.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      title: String(query.title ?? row.title),
      template: query.template === undefined ? row.template : String(query.template),
      name: query.name === undefined ? row.name : (query.name ? String(query.name) : null),
      enabled: query.enabled === undefined ? row.enabled : String(query.enabled) !== 'false',
      updateTime: now()
    })
    commitNow()
    return ok(true)
  }
  const profileIdMatch = /^\/agent-profile\/([^/]+)(\/(enabled|preview))?$/.exec(path)
  if (profileIdMatch) {
    const row = S().profiles.find((item) => item.id === profileIdMatch[1])
    if (!row) return miss()
    if (profileIdMatch[3] === 'enabled' && m === 'post') {
      row.enabled = String(query.enabled) !== 'false'
      row.updateTime = now()
      commitNow()
      return ok(true)
    }
    if (profileIdMatch[3] === 'preview' && m === 'post') {
      const variables = query.variables && typeof query.variables === 'object' ? query.variables as Record<string, unknown> : {}
      return ok(profilePreview(row, variables))
    }
    if (!profileIdMatch[3] && m === 'get') return ok(row)
    if (!profileIdMatch[3] && m === 'delete') {
      S().profiles = S().profiles.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }

  if (path === '/agent-variable/page' && m === 'get') {
    const rows = S().variables.filter((row) => {
      if (query.name && !String(row.name).includes(String(query.name))) return false
      if (query.status !== undefined && String(query.status) !== '' && Boolean(row.status) !== (String(query.status) === 'true')) return false
      return true
    })
    return ok(pageOf(rows.map(({ headers, forms, variableInfo, ...row }) => ({ ...row, headers, forms, variableInfo })), query))
  }
  if (path === '/agent-variable' && m === 'post') {
    S().variables.push({
      id: nextId('v'),
      name: String(query.name ?? ''),
      url: String(query.url ?? ''),
      method: String(query.method ?? 'GET'),
      status: query.status === undefined ? true : String(query.status) !== 'false',
      createTime: now(),
      createUserName: 'admin',
      headers: query.headers && typeof query.headers === 'object' ? query.headers as Record<string, string> : {},
      forms: query.forms && typeof query.forms === 'object' ? query.forms as Record<string, unknown> : {},
      variableInfo: Array.isArray(query.variableInfo) ? query.variableInfo as DemoVariableField[] : []
    })
    commitNow()
    return ok(true)
  }
  if (path === '/agent-variable' && m === 'put') {
    const row = S().variables.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      name: String(query.name ?? row.name),
      url: String(query.url ?? row.url),
      method: String(query.method ?? row.method),
      status: query.status === undefined ? row.status : String(query.status) !== 'false',
      headers: query.headers === undefined ? row.headers : (query.headers && typeof query.headers === 'object' ? query.headers as Record<string, string> : {}),
      forms: query.forms === undefined ? row.forms : (query.forms && typeof query.forms === 'object' ? query.forms as Record<string, unknown> : {}),
      variableInfo: query.variableInfo === undefined ? row.variableInfo : (Array.isArray(query.variableInfo) ? query.variableInfo as DemoVariableField[] : [])
    })
    commitNow()
    return ok(true)
  }
  const variableIdMatch = /^\/agent-variable\/([^/]+)(\/(status))?$/.exec(path)
  if (variableIdMatch) {
    const row = S().variables.find((item) => item.id === variableIdMatch[1])
    if (!row) return miss()
    if (variableIdMatch[3] === 'status' && m === 'post') {
      row.status = String(query.status) !== 'false'
      commitNow()
      return ok(true)
    }
    if (!variableIdMatch[3] && m === 'get') return ok(row)
    if (!variableIdMatch[3] && m === 'delete') {
      S().variables = S().variables.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }

  if (path === '/knowledge/page' && m === 'get') {
    const rows = S().knowledges.filter((row) => {
      if (query.agentId && String(row.agentId) !== String(query.agentId)) return false
      if (query.name && !String(row.name).includes(String(query.name))) return false
      if (query.source !== undefined && String(query.source) !== '' && Number(row.source) !== Number(query.source)) return false
      if (query.triggerType && String(row.triggerType) !== String(query.triggerType)) return false
      if (query.enabled !== undefined && String(query.enabled) !== '' && Boolean(row.enabled) !== (String(query.enabled) === 'true')) return false
      return true
    })
    return ok(pageOf(rows, query))
  }
  if (path === '/knowledge' && m === 'post') {
    S().knowledges.push({
      id: nextId('k'),
      agentId: String(query.agentId ?? S().agents[0]?.id ?? ''),
      code: query.code ? String(query.code) : undefined,
      name: String(query.name ?? ''),
      description: query.description ? String(query.description) : undefined,
      triggerType: (query.triggerType ? String(query.triggerType) : 'interceptor') as DemoKnowledge['triggerType'],
      source: query.source === undefined ? 0 : Number(query.source),
      searchMode: query.searchMode ? String(query.searchMode) : 'keywords',
      similarity: query.similarity === undefined ? 0.7 : Number(query.similarity),
      topNumber: query.topNumber === undefined ? 3 : Number(query.topNumber),
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false',
      createTime: now(),
      createUserName: 'admin',
      searchConfig: query.searchConfig && typeof query.searchConfig === 'object' ? query.searchConfig as DemoKnowledge['searchConfig'] : null,
      triggerConfig: query.triggerConfig && typeof query.triggerConfig === 'object' ? query.triggerConfig as DemoKnowledge['triggerConfig'] : null
    })
    commitNow()
    return ok(true)
  }
  if (path === '/knowledge' && m === 'put') {
    const row = S().knowledges.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      agentId: query.agentId === undefined ? row.agentId : String(query.agentId),
      code: query.code === undefined ? row.code : String(query.code),
      name: String(query.name ?? row.name),
      description: query.description === undefined ? row.description : String(query.description),
      triggerType: (query.triggerType === undefined ? row.triggerType : String(query.triggerType)) as DemoKnowledge['triggerType'],
      source: query.source === undefined ? row.source : Number(query.source),
      searchMode: query.searchMode === undefined ? row.searchMode : String(query.searchMode),
      similarity: query.similarity === undefined ? row.similarity : Number(query.similarity),
      topNumber: query.topNumber === undefined ? row.topNumber : Number(query.topNumber),
      enabled: query.enabled === undefined ? row.enabled : String(query.enabled) !== 'false',
      searchConfig: query.searchConfig === undefined ? row.searchConfig : (query.searchConfig && typeof query.searchConfig === 'object' ? query.searchConfig as DemoKnowledge['searchConfig'] : null),
      triggerConfig: query.triggerConfig === undefined ? row.triggerConfig : (query.triggerConfig && typeof query.triggerConfig === 'object' ? query.triggerConfig as DemoKnowledge['triggerConfig'] : null)
    })
    commitNow()
    return ok(true)
  }
  const knowledgeIdMatch = /^\/knowledge\/([^/]+)(\/(enabled|retrieve-test))?$/.exec(path)
  if (knowledgeIdMatch) {
    const row = S().knowledges.find((item) => item.id === knowledgeIdMatch[1])
    if (!row) return miss()
    if (knowledgeIdMatch[3] === 'enabled' && m === 'post') {
      row.enabled = String(query.enabled) !== 'false'
      commitNow()
      return ok(true)
    }
    if (knowledgeIdMatch[3] === 'retrieve-test' && m === 'post') {
      return ok(knowledgeRetrieve(row, String(query.query ?? ''), query.topNumber === undefined ? undefined : Number(query.topNumber)))
    }
    if (!knowledgeIdMatch[3] && m === 'get') return ok(row)
    if (!knowledgeIdMatch[3] && m === 'delete') {
      S().knowledges = S().knowledges.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }

  if (path === '/prompt/page' && m === 'get') {
    const rows = S().prompts.filter((row) => {
      if (query.contextKey && !String(row.contextKey).includes(String(query.contextKey))) return false
      if (query.note && !String(row.note ?? '').includes(String(query.note))) return false
      return true
    }).map((row) => ({
      id: row.id,
      contextKey: row.contextKey,
      contentSummary: promptSummary(row.content),
      note: row.note,
      updateUser: row.updateUser,
      updateTime: row.updateTime
    }))
    return ok(pageOf(rows, query))
  }
  if (path === '/prompt' && m === 'post') {
    S().prompts.push({
      id: nextId('pr'),
      contextKey: String(query.contextKey ?? ''),
      content: String(query.content ?? ''),
      note: query.note ? String(query.note) : null,
      updateUser: 'admin',
      updateTime: now()
    })
    commitNow()
    return ok(true)
  }
  if (path === '/prompt' && m === 'put') {
    const row = S().prompts.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      contextKey: String(query.contextKey ?? row.contextKey),
      content: String(query.content ?? row.content),
      note: query.note === undefined ? row.note : (query.note ? String(query.note) : null),
      updateUser: 'admin',
      updateTime: now()
    })
    commitNow()
    return ok(true)
  }
  const promptIdMatch = /^\/prompt\/([^/]+)$/.exec(path)
  if (promptIdMatch) {
    const row = S().prompts.find((item) => item.id === promptIdMatch[1])
    if (!row) return miss()
    if (m === 'get') return ok(row)
    if (m === 'delete') {
      S().prompts = S().prompts.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }

  // ---------- 系统参数（底座） ----------
  if (path === '/core/param/list' && m === 'get') {
    const rows = S().params.filter((row) => {
      if (query.code && String(row.code) !== String(query.code)) return false
      if (query.name && String(row.name) !== String(query.name)) return false
      if (query.value && String(row.value) !== String(query.value)) return false
      return true
    })
    return ok(pageOf(rows, query))
  }
  if (path.startsWith('/core/param/queryById/') && m === 'get') {
    const row = S().params.find((item) => item.id === path.split('/').pop())
    return row ? ok(row) : miss()
  }
  if (path === '/core/param/add' && m === 'post') {
    const id = nextId('sp')
    S().params.push({
      id,
      code: String(query.code ?? ''),
      name: String(query.name ?? ''),
      value: query.value === undefined ? '' : String(query.value),
      note: query.note ? String(query.note) : null,
      createUser: 'admin',
      createTime: now()
    })
    commitNow()
    return ok(id)
  }
  if (path === '/core/param/update' && m === 'put') {
    const row = S().params.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      code: String(query.code ?? row.code),
      name: String(query.name ?? row.name),
      value: query.value === undefined ? row.value : String(query.value),
      note: query.note === undefined ? row.note : (query.note ? String(query.note) : null)
    })
    commitNow()
    return ok(true)
  }
  if (path === '/core/param/delete' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((id) => id.trim()).filter(Boolean)
    S().params = S().params.filter((item) => !ids.includes(String(item.id)))
    commitNow()
    return ok(true)
  }

  // ---------- 操作日志 ----------
  if (path === '/log/operate/list' && m === 'get') {
    const gt = query.createTime_dategt ? String(query.createTime_dategt) : ''
    const lt = query.createTime_datelt ? String(query.createTime_datelt) : ''
    const rows = S().operateLogs.filter((row) => {
      if (query.title && !String(row.title ?? '').includes(String(query.title))) return false
      if (query.businessType_eq && String(row.businessType ?? '') !== String(query.businessType_eq)) return false
      if (query.operName && !String(row.operName ?? '').includes(String(query.operName))) return false
      const time = String(row.createTime ?? '')
      if (gt && time < gt) return false
      if (lt && time > lt) return false
      return true
    }).sort((a, b) => String(b.createTime ?? '').localeCompare(String(a.createTime ?? '')))
    return ok(pageOf(rows, query))
  }

  // ---------- 坐席班次与排班 ----------
  if (path === '/seat-shift/page' && m === 'get') {
    const rows = S().shifts.filter((row) => {
      if (query.name && !String(row.name).includes(String(query.name))) return false
      if (query.enabled !== undefined && String(query.enabled) !== '' && Boolean(row.enabled) !== (String(query.enabled) === 'true')) return false
      return true
    })
    return ok(pageOf(rows, query))
  }
  if (path === '/seat-shift/list' && m === 'get') return ok(S().shifts.filter((row) => row.enabled).slice())
  if (path === '/seat-shift' && m === 'post') {
    S().shifts.push({
      id: nextId('sh'),
      name: String(query.name ?? ''),
      startTime: String(query.startTime ?? ''),
      endTime: String(query.endTime ?? ''),
      remark: query.remark ? String(query.remark) : undefined,
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false'
    })
    commitNow()
    return ok(true)
  }
  if (path === '/seat-shift' && m === 'put') {
    const row = S().shifts.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      name: String(query.name ?? row.name),
      startTime: String(query.startTime ?? row.startTime),
      endTime: String(query.endTime ?? row.endTime),
      remark: query.remark === undefined ? row.remark : String(query.remark),
      enabled: query.enabled === undefined ? row.enabled : String(query.enabled) !== 'false'
    })
    commitNow()
    return ok(true)
  }
  const shiftIdMatch = /^\/seat-shift\/([^/]+)(\/(enabled))?$/.exec(path)
  if (shiftIdMatch) {
    const row = S().shifts.find((item) => item.id === shiftIdMatch[1])
    if (!row) return miss()
    if (shiftIdMatch[3] === 'enabled' && m === 'post') {
      row.enabled = String(query.enabled) !== 'false'
      commitNow()
      return ok(true)
    }
    if (!shiftIdMatch[3] && m === 'delete') {
      S().shifts = S().shifts.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }
  if (path === '/seat-schedule/page' && m === 'get') {
    const rows = S().seatSchedules.filter((row) => {
      if (query.seatId && String(row.seatId) !== String(query.seatId)) return false
      if (query.shiftId && String(row.shiftId) !== String(query.shiftId)) return false
      if (query.workDateStart && String(row.workDate) < String(query.workDateStart)) return false
      if (query.workDateEnd && String(row.workDate) > String(query.workDateEnd)) return false
      return true
    }).sort((a, b) => String(a.workDate).localeCompare(String(b.workDate)) || String(a.seatNo).localeCompare(String(b.seatNo)))
    return ok(pageOf(rows, query))
  }
  if (path === '/seat-schedule' && m === 'post') {
    const seat = S().seats.find((item) => item.id === String(query.seatId ?? ''))
    const shift = S().shifts.find((item) => item.id === String(query.shiftId ?? ''))
    if (!seat || !shift) return miss()
    S().seatSchedules.push({
      id: nextId('sc'),
      workDate: String(query.workDate ?? ''),
      seatId: seat.id,
      seatName: seat.name,
      seatNo: seat.seatNo,
      extension: seat.extension,
      shiftId: shift.id,
      shiftName: shift.name,
      startTime: shift.startTime,
      endTime: shift.endTime,
      remark: query.remark ? String(query.remark) : ''
    })
    commitNow()
    return ok(true)
  }
  if (path === '/seat-schedule' && m === 'put') {
    const row = S().seatSchedules.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    const seat = S().seats.find((item) => item.id === String(query.seatId ?? row.seatId))
    const shift = S().shifts.find((item) => item.id === String(query.shiftId ?? row.shiftId))
    if (!seat || !shift) return miss()
    Object.assign(row, {
      workDate: query.workDate === undefined ? row.workDate : String(query.workDate),
      seatId: seat.id,
      seatName: seat.name,
      seatNo: seat.seatNo,
      extension: seat.extension,
      shiftId: shift.id,
      shiftName: shift.name,
      startTime: shift.startTime,
      endTime: shift.endTime,
      remark: query.remark === undefined ? row.remark : String(query.remark)
    })
    commitNow()
    return ok(true)
  }
  const seatScheduleIdMatch = /^\/seat-schedule\/([^/]+)$/.exec(path)
  if (seatScheduleIdMatch && m === 'delete') {
    const row = S().seatSchedules.find((item) => item.id === seatScheduleIdMatch[1])
    if (!row) return miss()
    S().seatSchedules = S().seatSchedules.filter((item) => item.id !== row.id)
    commitNow()
    return ok(true)
  }

  // ---------- 禁呼时段 / 拦截记录 ----------
  if (path === '/quiet-period/list' && m === 'get') {
    return ok(S().quietPeriods.slice().sort((a, b) => String(a.startTime).localeCompare(String(b.startTime))))
  }
  if (path === '/quiet-period/now' && m === 'get') return ok(quietNowResult())
  if (path === '/quiet-period' && m === 'post') {
    S().quietPeriods.push({
      id: nextId('q'),
      startTime: String(query.startTime ?? ''),
      endTime: String(query.endTime ?? ''),
      enabled: query.enabled === undefined ? true : String(query.enabled) !== 'false',
      createTime: now(),
      updateTime: now()
    })
    commitNow()
    return ok(true)
  }
  if (path === '/quiet-period' && m === 'put') {
    const row = S().quietPeriods.find((item) => item.id === String(query.id ?? ''))
    if (!row) return miss()
    Object.assign(row, {
      startTime: String(query.startTime ?? row.startTime),
      endTime: String(query.endTime ?? row.endTime),
      enabled: query.enabled === undefined ? row.enabled : String(query.enabled) !== 'false',
      updateTime: now()
    })
    commitNow()
    return ok(true)
  }
  const quietIdMatch = /^\/quiet-period\/([^/]+)(\/(enabled))?$/.exec(path)
  if (quietIdMatch) {
    const row = S().quietPeriods.find((item) => item.id === quietIdMatch[1])
    if (!row) return miss()
    if (quietIdMatch[3] === 'enabled' && m === 'post') {
      row.enabled = String(query.enabled) !== 'false'
      row.updateTime = now()
      commitNow()
      return ok(true)
    }
    if (!quietIdMatch[3] && m === 'delete') {
      S().quietPeriods = S().quietPeriods.filter((item) => item.id !== row.id)
      commitNow()
      return ok(true)
    }
  }
  if (path === '/intercept/page' && m === 'get') {
    const begin = query.beginTime ? String(query.beginTime) : ''
    const end = query.endTime ? String(query.endTime) : ''
    const rows = S().interceptLogs.filter((row) => {
      if (query.phone && !String(row.phone ?? '').includes(String(query.phone))) return false
      if (query.scene && String(row.scene ?? '') !== String(query.scene)) return false
      if (query.ruleType && String(row.ruleType ?? '') !== String(query.ruleType)) return false
      if (query.ruleLevel && String(row.ruleLevel ?? '') !== String(query.ruleLevel)) return false
      if (query.taskId && String(row.taskId ?? '') !== String(query.taskId)) return false
      const time = String(row.createTime ?? '')
      if (begin && time < begin) return false
      if (end && time > end) return false
      return true
    }).sort((a, b) => String(b.createTime ?? '').localeCompare(String(a.createTime ?? '')))
    return ok(pageOf(rows, query))
  }

  // ---------- 平台租户后台 ----------
  if (path === '/platform/tenant/audit/page' && m === 'get') {
    const rows = S().audits.filter((row) => {
      if (query.targetTenant && String(row.targetTenant ?? '') !== String(query.targetTenant)) return false
      if (query.action && String(row.action ?? '') !== String(query.action)) return false
      return true
    }).sort((a, b) => String(b.createTime ?? '').localeCompare(String(a.createTime ?? '')))
    return ok(pageOf(rows, query))
  }
  if (path === '/core/tenant/add' && m === 'post') {
    const id = nextId('T')
    const row: DemoTenant = {
      id,
      tenantCode: String(query.tenantCode ?? `T${id.replace(/\D/g, '').padStart(5, '0')}`),
      tenantName: String(query.tenantName ?? ''),
      contactName: query.contactName ? String(query.contactName) : null,
      contactPhone: query.contactPhone ? String(query.contactPhone) : null,
      domain: query.domain ? String(query.domain) : null,
      address: query.address ? String(query.address) : null,
      accountNumber: query.accountNumber === undefined ? 10 : Number(query.accountNumber),
      expireTime: query.expireTime ? String(query.expireTime) : null,
      enabled: 1,
      createTime: now(),
      seatCount: 0,
      skillCount: 0,
      didCount: 0,
      trunkCount: 0,
      platform: null,
      source: 'CORE'
    }
    S().tenants.push(row)
    pushAudit({
      operatorId: 'admin',
      operatorLogin: 'admin',
      sourceTenant: 'DEMO',
      targetTenant: row.tenantCode,
      action: 'ENTER_TENANT',
      reason: '新建租户后进入初始化配置',
      detail: `新建租户「${row.tenantName}」`,
      tokenFingerprint: null,
      expireTime: null
    })
    return ok(id)
  }
  if (path === '/core/tenant/delete' && m === 'delete') {
    const ids = String(query.ids ?? '').split(',').map((id) => id.trim()).filter(Boolean)
    S().tenants = S().tenants.filter((item) => !ids.includes(String(item.id)) && !ids.includes(String(item.tenantCode)))
    commitNow()
    return ok(true)
  }
  const tenantActionMatch = /^\/platform\/tenant\/([^/]+)\/(status|quota|enter)$/.exec(path)
  if (tenantActionMatch) {
    const row = S().tenants.find((item) => item.tenantCode === tenantActionMatch[1] || String(item.id) === tenantActionMatch[1])
    if (!row) return miss()
    const action = tenantActionMatch[2]
    if (action === 'status' && m === 'post') {
      const enabled = String(query.enabled) !== 'false'
      row.enabled = enabled ? 1 : 0
      commitNow()
      pushAudit({
        operatorId: 'admin',
        operatorLogin: 'admin',
        sourceTenant: 'DEMO',
        targetTenant: row.tenantCode,
        action: enabled ? 'ENABLE_TENANT' : 'DISABLE_TENANT',
        reason: query.reason ? String(query.reason) : null,
        detail: `${enabled ? '启用' : '停用'}租户「${row.tenantName}」`,
        tokenFingerprint: null,
        expireTime: null
      })
      return ok(true)
    }
    if (action === 'quota' && m === 'put') {
      if (query.accountNumber !== undefined) row.accountNumber = Number(query.accountNumber)
      if (query.expireTime !== undefined) row.expireTime = String(query.expireTime)
      commitNow()
      pushAudit({
        operatorId: 'admin',
        operatorLogin: 'admin',
        sourceTenant: 'DEMO',
        targetTenant: row.tenantCode,
        action: 'UPDATE_QUOTA',
        reason: query.reason ? String(query.reason) : null,
        detail: `调整配额：账号数 ${row.accountNumber ?? '—'}${query.expireTime ? `，到期时间 ${String(query.expireTime)}` : ''}`,
        tokenFingerprint: null,
        expireTime: null
      })
      return ok(true)
    }
    if (action === 'enter' && m === 'post') {
      const minutes = query.minutes === undefined ? 60 : Number(query.minutes)
      const expireTime = new Date(Date.now() + minutes * 60000).toISOString()
      pushAudit({
        operatorId: 'admin',
        operatorLogin: 'admin',
        sourceTenant: 'DEMO',
        targetTenant: row.tenantCode,
        action: 'ENTER_TENANT',
        reason: query.reason ? String(query.reason) : null,
        detail: `进入租户后台，授权 ${minutes} 分钟`,
        tokenFingerprint: `fp_${Math.random().toString(16).slice(2, 8)}`,
        expireTime
      })
      return ok({
        accessToken: 'demo-enter-token',
        tokenType: 'Bearer',
        expiresIn: minutes * 60,
        tenantCode: row.tenantCode,
        operator: 'admin',
        reason: query.reason ? String(query.reason) : '',
        expireTime
      })
    }
  }
  const tenantCodeMatch = /^\/platform\/tenant\/([^/]+)$/.exec(path)
  if (tenantCodeMatch && m === 'get') {
    const row = S().tenants.find((item) => item.tenantCode === tenantCodeMatch[1] || String(item.id) === tenantCodeMatch[1])
    return row ? ok(row) : miss()
  }

  // ---------- 接口监控设置（日志服务） ----------
  if (path === '/monitor/setting/servers' && m === 'get') return ok(DEMO_MONITOR_SERVERS.slice())
  if (path === '/monitor/setting/monitors' && m === 'get') return ok(DEMO_MONITOR_TREE.slice())
  if (path === '/monitor/setting/setup' && m === 'get') {
    const server = String(query.server ?? '')
    const treePath = String(query.path ?? '')
    const method = String(query.method ?? 'GET')
    const tag = query.tag ? String(query.tag) : ''
    const row = S().monitorSetups.find((item) => item.server === server && item.path === treePath && item.method === method)
    if (row) return ok(row)
    // 没保存过设置的接口按空白表单返回，页面不会报红错
    return ok({ id: null, server, path: treePath, tag: tag || null, method, isMonitor: 1, code: '', execJs: '' })
  }
  if (path === '/monitor/setting/save-setup' && m === 'post') {
    const server = String(query.server ?? '')
    const treePath = String(query.path ?? '')
    const method = String(query.method ?? 'GET')
    const row = S().monitorSetups.find((item) => item.server === server && item.path === treePath && item.method === method)
    const payload = {
      server,
      path: treePath,
      tag: query.tag === undefined ? null : String(query.tag),
      method,
      isMonitor: query.isMonitor === undefined ? 1 : Number(query.isMonitor),
      code: query.code === undefined ? null : String(query.code),
      execJs: query.execJs === undefined ? null : String(query.execJs)
    }
    if (row) Object.assign(row, payload)
    else S().monitorSetups.push({ id: query.id ? String(query.id) : nextId('ms'), ...payload })
    commitNow()
    return ok({ id: query.id ? String(query.id) : S().monitorSetups[S().monitorSetups.length - 1].id, ...payload })
  }
  if (path === '/monitor/setting/delete-setup' && m === 'delete') {
    const id = String(query.id ?? '')
    S().monitorSetups = S().monitorSetups.filter((item) => String(item.id) !== id)
    commitNow()
    return ok(true)
  }
  if (path === '/monitor/setting/param' && m === 'get') {
    const server = String(query.server ?? '')
    const treePath = String(query.path ?? '')
    const method = String(query.method ?? '')
    return ok(S().monitorParams.filter((row) =>
      (!server || row.server === server) &&
      (!treePath || row.path === treePath) &&
      (!method || row.method === method)
    ))
  }
  if (path === '/monitor/setting/save-param' && m === 'post') {
    // 前端把 server/path/method 放在请求头，demo 适配器收不到 headers，只能从 body 首元素推导目标
    const list = Array.isArray(parsedBody) ? parsedBody as DemoMonitorParam[] : []
    const target = list[0]
    if (target?.server && target?.path && target?.method) {
      S().monitorParams = S().monitorParams.filter((row) =>
        !(row.server === target.server && row.path === target.path && row.method === target.method)
      )
      list.forEach((item, index) => {
        S().monitorParams.push({
          id: item.id ? String(item.id) : nextId(`mp${index}`),
          server: item.server ? String(item.server) : undefined,
          path: item.path ? String(item.path) : undefined,
          method: item.method ? String(item.method) : undefined,
          type: String(item.type ?? ''),
          name: String(item.name ?? ''),
          value: item.value === undefined ? null : String(item.value)
        })
      })
      commitNow()
    }
    return ok(true)
  }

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
    sampleReviews: [],
    trunks: SEED_Trunks.map((r) => ({ ...r })),
    schedules: SEED_Schedules.map((r) => ({ ...r })),
    evalSetting: { ...SEED_EvalSetting },
    evalRecords: SEED_EvalRecords.map((r) => ({ ...r })),
    profiles: SEED_Profiles.map((r) => ({ ...r })),
    variables: SEED_Variables.map((r) => ({ ...r })),
    knowledges: SEED_Knowledges.map((r) => ({ ...r })),
    prompts: SEED_Prompts.map((r) => ({ ...r })),
    params: SEED_Params.map((r) => ({ ...r })),
    operateLogs: SEED_OperateLogs.map((r) => ({ ...r })),
    shifts: SEED_Shifts.map((r) => ({ ...r })),
    seatSchedules: SEED_SeatSchedules.map((r) => ({ ...r })),
    quietPeriods: SEED_QuietPeriods.map((r) => ({ ...r })),
    interceptLogs: SEED_InterceptLogs.map((r) => ({ ...r })),
    tenants: SEED_Tenants.map((r) => ({ ...r })),
    audits: SEED_Audits.map((r) => ({ ...r })),
    monitorSetups: SEED_MonitorSetups.map((r) => ({ ...r })),
    monitorParams: SEED_MonitorParams.map((r) => ({ ...r })),
    agents: DEMO_AGENTS.map((r) => ({ ...r })),
    skillGroups: SEED_SkillGroups.map((r) => ({ ...r })),
    skillSeatLevels: {}
  }
}

bootstrap(seedAll)
