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
  /** 线路中继（线路管理页可增删改启停） */
  trunks: DemoTrunk[]
  /** 日程管理（外呼触达的拨打时段模板） */
  schedules: DemoSchedule[]
  /** 服务评价：设置与按键明细 */
  evalSetting: DemoEvalSetting
  evalRecords: DemoEvalRecord[]
  /** 用户画像模版 */
  profiles: DemoProfile[]
  /** 智能体变量（HTTP 取数） */
  variables: DemoVariable[]
  /** 知识库 */
  knowledges: DemoKnowledge[]
  /** AI 提示词 */
  prompts: DemoPrompt[]
  /** 系统参数 */
  params: DemoParam[]
  /** 操作日志 */
  operateLogs: DemoOperateLog[]
  /** 坐席班次与排班 */
  shifts: DemoShift[]
  seatSchedules: DemoSeatSchedule[]
  /** 禁呼时段 / 拦截记录 */
  quietPeriods: DemoQuietPeriod[]
  interceptLogs: DemoInterceptLog[]
  /** 平台租户 / 审计 / 监控设置 */
  tenants: DemoTenant[]
  audits: DemoAudit[]
  monitorSetups: DemoMonitorSetup[]
  monitorParams: DemoMonitorParam[]
  /** 智能体（详情可编辑，写接口真改 state） */
  agents: DemoAgentRow[]
  /** 技能组（/calling/skill：列表页可增删改、启停、分配坐席） */
  skillGroups: DemoSkillGroup[]
  /** 技能组内坐席等级，key = `${groupId}:${seatId}`（1 最高，仅演示持久化用） */
  skillSeatLevels: Record<string, number>
}

/** 技能组，字段与 apis/skill 的 SkillGroup 对齐 */
export interface DemoSkillGroup {
  id: string
  name: string
  queueName?: string
  strategyType?: number
  fullBusyType?: number
  overflowType?: number
  overflowValue?: string
  timeOut?: number
  queueLength?: number
  musiconhold?: string
  queueVoice?: number
  agentVoice?: number
  description?: string
  enabled?: boolean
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
  /** 以下为详情字段，与 apis/agent 的 AgentDetail 对齐 */
  modelId?: string
  greeting?: string
  instructions?: string
  turnDetectionThreshold?: number | null
  silenceDurationMs?: number | null
  idleTimeoutMs?: number | null
  idleHangupCount?: number | null
  idleHangupText?: string
  modelParams?: Record<string, unknown> | null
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

/** 线路中继，字段与 apis/trunk 的 CallTrunk 对齐 */
export interface DemoTrunk {
  id: string
  name: string
  trunkType?: number
  connectType?: number
  host: string
  port?: number
  transport?: string
  lineNumber?: string
  authUsername?: string
  authPassword?: string
  fromUser?: string
  fromDomain?: string
  prefix?: string
  addZero?: boolean
  maxContacts?: number
  waitAnswerSeconds?: number
  enabled?: boolean
  description?: string
  /** 后端派生的路由目标值 trunk_<id> */
  endpoint?: string
  status?: number
  maxChannels?: number
  currentChannels?: number
}

/** 日程（外呼时段模板），字段与 apis/schedule 的 CallSchedule 对齐 */
export interface DemoSchedule {
  id: string
  name: string
  level?: number
  type?: number
  startDay?: string
  endDay?: string
  startTime?: string
  endTime?: string
  workCycle?: string
  enabled?: boolean
}

/** 服务评价设置，字段与 apis/evaluation 的 EvalSetting 对齐 */
export interface DemoEvalSetting {
  id?: string
  mode: number
  promptFile: string
  keyTimeoutSeconds: number
  repeatTimes: number
  allowComment: boolean
  autoTicketOnLow: number
  enabled: boolean
}

/** 一条按键评价明细 */
export interface DemoEvalRecord {
  id: string
  callId?: string
  phone?: string
  extension?: string
  mode?: number
  rawKey?: string
  score?: number | null
  evaluated?: boolean
  channelType?: number
  comment?: string
  createTime?: string
}

/** 用户画像模版；template 内 ${变量ID.字段} 是占位符 */
export interface DemoProfile {
  id: string
  title: string
  template?: string | null
  name?: string | null
  enabled?: boolean
  createTime?: string
  updateTime?: string
}

/** 智能体变量配置；列表行 + 详情字段合并存一份 */
export interface DemoVariable {
  id: string
  name: string
  url: string
  method: string
  status?: boolean
  createTime?: string
  createUser?: string
  createUserName?: string
  headers?: Record<string, string>
  forms?: Record<string, unknown>
  variableInfo?: DemoVariableField[]
}

export interface DemoVariableField {
  label: string
  value: string
  type: string
}

/** 知识库配置；列表行 + 检索/门控配置合并存一份 */
export interface DemoKnowledge {
  id: string
  agentId: string
  code?: string
  name: string
  description?: string
  triggerType: string
  source: number
  searchMode: string
  similarity?: number
  topNumber?: number
  enabled: boolean
  createTime?: string
  createUserName?: string
  searchConfig?: Record<string, unknown> | null
  triggerConfig?: Record<string, unknown> | null
}

/** AI 提示词；列表只回摘要，详情带全文 */
export interface DemoPrompt {
  id: string
  contextKey: string
  content: string
  note?: string | null
  updateUser?: string
  updateTime?: string
}

/** 系统参数（tb_core_param） */
export interface DemoParam {
  id: string
  code: string
  name: string
  value: string
  note?: string | null
  createUser?: string
  createTime?: string
}

/** 操作日志，字段与 apis/log 的 OperateLog 对齐 */
export interface DemoOperateLog {
  id: string
  title?: string
  businessType?: string
  status?: number
  errorMsg?: string
  operName?: string
  operIp?: string
  serverName?: string
  clientCode?: string
  url?: string
  method?: string
  methodClass?: string
  methodName?: string
  param?: string
  returnContent?: string
  content?: string
  recordId?: string
  createTime?: string
}

/** 坐席班次模板 */
export interface DemoShift {
  id: string
  name: string
  startTime: string
  endTime: string
  remark?: string
  enabled?: boolean
}

/** 排班行：后端已组装坐席与班次的展示字段 */
export interface DemoSeatSchedule {
  id: string
  workDate: string
  seatId: string
  seatName?: string
  seatNo?: string
  extension?: string
  shiftId: string
  shiftName?: string
  startTime?: string
  endTime?: string
  remark?: string
}

/** 禁呼时段（租户级外呼合规开关） */
export interface DemoQuietPeriod {
  id: string
  startTime: string
  endTime: string
  enabled: boolean
  createTime?: string
  updateTime?: string
}

/** 外呼拦截记录，号码入库即掩码 */
export interface DemoInterceptLog {
  id: string
  phone?: string
  scene?: string
  ruleType?: string
  ruleLevel?: string
  allowed?: boolean
  reason?: string
  operator?: string
  taskId?: string
  createTime?: string
}

/** 平台租户，字段与 apis/platform 的 PlatformTenant 对齐 */
export interface DemoTenant {
  id?: string
  tenantCode: string
  tenantName: string
  domain?: string | null
  contactName?: string | null
  contactPhone?: string | null
  address?: string | null
  accountNumber?: number | null
  expireTime?: number | string | null
  enabled?: number | boolean | null
  createTime?: number | string | null
  seatCount?: number
  skillCount?: number
  didCount?: number
  trunkCount?: number
  platform?: boolean | null
  source?: string | null
}

/** 平台审计记录 */
export interface DemoAudit {
  id: string
  operatorId?: string
  operatorLogin?: string
  sourceTenant?: string
  targetTenant?: string
  action?: string
  reason?: string | null
  detail?: string | null
  tokenFingerprint?: string | null
  expireTime?: number | string | null
  createTime?: string
}

/** 接口监控设置（tb_log_monitor_setting） */
export interface DemoMonitorSetup {
  id?: string
  server: string
  path: string
  tag?: string | null
  method: string
  isMonitor?: number | null
  code?: string | null
  execJs?: string | null
}

/** 接口监控参数（tb_log_monitor_param） */
export interface DemoMonitorParam {
  id?: string
  server?: string
  path?: string
  method?: string
  type: string
  name: string
  value?: string | null
}
