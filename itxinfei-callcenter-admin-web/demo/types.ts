/**
 * 作者：心飞为你飞
 * 主页：https://gitee.com/itxinfei
 * 仓库：https://gitee.com/itxinfei/callcenter
 * 描述：演示站数据类型——mock 的种子与各域表结构、store 的持久化结构共用这一份
 */

/** 演示站全部可变数据（即 store 的持久化结构，去掉 version/savedAt） */
export interface DemoSeed {
  seats: SeedSeat[]
  cdr: SeedCdr[]
  outbound: SeedOutbound[]
  /** 线路号码资源（线路供应商页可预留/释放，刷新不丢） */
  lineNumbers: DemoLineNumber[]
  /** 大模型配置与音色 */
  models: DemoModel[]
  voices: DemoVoice[]
  /** 智能体技能规则（智能体详情页可增改启停） */
  skills: DemoSkillRow[]
  /** 在途通话（拨号产生、挂断出列；刷新后仍保留） */
  liveCalls: DemoLiveCall[]
  /** 客户档案 / 工单 / 站内通知 */
  customers: DemoCustomer[]
  tickets: DemoTicket[]
  ticketLogs: DemoTicketLog[]
  notifies: DemoNotify[]
  /** 质检：草稿任务、设置、申诉、摘要、抽样 */
  inspects: DemoInspect[]
  qualitySetting: DemoQualitySetting
  appeals: DemoAppeal[]
  summaries: DemoSummary[]
  samples: DemoSample[]
  /** 禁呼名单 / Webhook 与日志 / 外呼号码明细 */
  dncs: DemoDnc[]
  webhooks: DemoWebhook[]
  webhookLogs: DemoWebhookLog[]
  outboundPhones: DemoOutboundPhone[]
  /** 抽检明细的人工复核覆盖记录（key = `${sampleId}-${callId}`） */
  sampleReviews: DemoSampleReview[]
}

/** 在途通话：字段口径与 apis/callControl 的 CallControlCall 对齐 */
export interface DemoLiveCall {
  callId: string
  seatId: string
  seatNo: string
  seatName: string
  extension: string
  agentEndpoint: string
  device: string
  agentChannel: string
  target: string
  status: string
  linkedId: string
  held: boolean
  createdAt: string
  answeredAt: string
}

export interface DemoLineNumber {
  provider: string
  number: string
  providerRef: string
  status: string
  numberType: string
  region: string
  monthlyFeeFen: number
}
export interface DemoModel {
  id: string
  name: string
  provider: string
  protocol: string
  type: number
  model: string
  url: string
  maxCallSeconds: number | null
  maxDailySeconds: number | null
  promptPricePer1k: number | null
  completionPricePer1k: number | null
  createTime: string
}
export interface DemoVoice {
  id: string
  name: string
  description?: string
  modelId: string
  voiceFile: string
  voiceId: string
  createType: number
  createTime: string
}
export interface DemoAgentRow {
  id: string
  name: string
  provider: string
  description?: string
  model?: string
  voice?: string
  status: boolean
  createTime?: string
  createUserName?: string
}
export interface DemoSkillRow {
  id: string
  agentId: string
  skillName: string
  skillCode?: string
  description?: string
  skillType: 'INTERCEPTOR' | 'FUNCTION'
  hookPoint?: string
  actionType?: string
  orderNo?: number
  enabled: boolean
  createTime?: string
  conditionJson?: unknown
  actionJson?: unknown
}
export interface DemoCustomer {
  id: string
  phone: string
  maskedPhone: string
  name?: string
  company?: string
  tags?: string
  level?: number
  remark?: string
  totalCalls?: number
  connectedCalls?: number
  lastCallTime?: string
  source?: number
}
export interface DemoTicket {
  id: number
  ticketNo: string
  title: string
  content?: string
  phone?: string
  callId?: string
  source?: number
  category?: string
  priority?: number
  status?: number
  assignee?: number
  assigneeGroup?: number
  creator?: number
  customerId?: string
  deadline?: string
  closeTime?: string
  closeRemark?: string
  createTime?: string
}
export interface DemoTicketLog {
  id: string
  ticketId: number
  action: string
  fromStatus?: number
  toStatus?: number
  operator?: number
  remark?: string
  createTime?: string
}
export interface DemoNotify {
  id: string
  userId?: number
  /** 1派单 2待认领 3已被认领 4关闭 5SLA催办 */
  type?: number
  title?: string
  content?: string
  bizType?: string
  bizId?: string | number
  readStatus?: number
  readTime?: string
  createTime?: string
}
export interface DemoInspect {
  id: string
  callId: string
  phone: string
  extension: string
  callTime: string
  fileId?: string
  scoreService: number
  scoreBusiness: number
  scoreStandard: number
  scoreEmotion: number
  scoreRecord: number
  totalScore: number
  level: number
  /** 1 人工 2 AI */
  source: number
  inspector: string
  comment: string
  createTime: string
}
export type InspectDraft = Omit<DemoInspect, 'totalScore' | 'level'>
export interface DemoQualitySetting {
  enabled: number
  modelId: string | null
  source: string
  inspector: string
  prompt: string
  rules: string
  minSeconds: number
  autoSampleEnabled: number
  autoSampleRatio: number
}
export interface DemoAppeal {
  id: string
  inspectId: string
  phone?: string
  extension?: string
  originalScore?: number
  /** 1 待处理 2 已通过 3 已驳回 */
  status?: number
  reason?: string
  reply?: string | null
  revisedScore?: number | null
  reviewTime?: string
  reviewer?: string
  createTime?: string
}
export interface DemoSummary {
  id: string
  callId: string
  intentLevel?: string
  intentLabel?: string
  summary?: string
  reason?: string
  modelName?: string
  createTime?: string
}
export interface DemoSample {
  id: string
  name: string
  ratio: number
  beginTime: string
  endTime: string
  status: number
  totalCount: number
  successCount: number
  remark: string
}
/** 抽检明细人工复核后的覆盖记录；scores 缺省表示只登记复核人、不改分 */
export interface DemoSampleReview {
  key: string
  reviewer: string
  reviewTime: string
  reviewComment: string
  scores?: number[]
}
export interface DemoDnc { id: string; phone: string; source: number; remark: string; enabled: boolean; createTime: string }
export interface DemoWebhook { id: string; name: string; url: string; secret: string; events: string; enabled: number; remark: string }
export interface DemoWebhookLog {
  id: string; webhookId: string; eventType: string; deliveryId: string; payload: string
  statusCode: number | null; success: boolean; responseText: string; costMs: number
}
export interface DemoOutboundPhone { id: string; taskId: string; phone: string; status: number; callResult: number | null; callTime: string; count: number; nextCallTime?: string }

export interface SeedSeat {
  id: string
  seatNo: string
  name: string
  extension: string
  seatType: number
  status: number
  registered: boolean
  enabled: boolean
  queues: string[]
  todayCalls: number
  todayAnswered: number
  todayTalkSeconds: number
}

export interface SeedCdr {
  id: string
  phone: string
  type: number
  outType?: number
  extension: string
  channelLine: string
  state: number
  hangupState: number
  /** AMD 检测结果：HUMAN/MACHINE/FAX，未检测为空 */
  amdStatus?: string
  hangupUser: string
  callTime: string
  answerTime: string
  hangupTime: string
  talkSeconds: number
  isAi: boolean
  hasTransfer: boolean
  /** 转人工目标队列，仅 hasTransfer 行有；对应后端 call_transfer_info.queue */
  targetQueue?: string
  repeatCount: number
}

export interface SeedOutbound {
  id: string
  name: string
  status: number
  totalCallNum: number
  waitCallNum: number
  playedCallNum: number
  playingCallNum: number
  createTime: string
}
