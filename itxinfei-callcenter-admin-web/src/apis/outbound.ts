import request from '@/utils/request'
import type { Pg } from './types'

/** 任务状态 0 未开始、1 进行中、2 已结束 */
export const OUTBOUND_STATUS_OPTIONS = [
  { label: '未开始', value: 0 },
  { label: '进行中', value: 1 },
  { label: '已结束', value: 2 }
]

export const OUTBOUND_START_WAY_OPTIONS = [
  { label: '手动启动', value: 1 },
  { label: '定时启动', value: 2 }
]

/** 预测拨号任务级开关：不填=跟随全局配置，true/false=按任务覆盖 */
export const PACING_OPTIONS = [
  { label: '跟随全局', value: null },
  { label: '本任务开启', value: true },
  { label: '本任务关闭', value: false }
]

/** 号码拨打状态 */
export const OUTBOUND_PHONE_STATUS_OPTIONS = [
  { label: '未拨打', value: 0 },
  { label: '已拨打', value: 1 },
  { label: '拨打中', value: 2 }
]

/** 挂断结果，与底座 CALL_STATE 一致 */
export const OUTBOUND_CALL_RESULT_OPTIONS = [
  { label: '正常挂断', value: 1000 },
  { label: '空号', value: 1001 },
  { label: '未接听', value: 1002 },
  { label: '忙', value: 1017 },
  { label: '未应答', value: 1018 },
  { label: '拒接', value: 1021 },
  { label: '坐席已满', value: 9998 },
  { label: '异常挂断', value: 9999 },
  { label: '线路不存在', value: 9990 }
]

/** 触发重呼时通常只选失败类结果，正常挂断不建议重呼 */
export const OUTBOUND_RECALL_OPTIONS = OUTBOUND_CALL_RESULT_OPTIONS.filter(
  (item) => item.value !== 1000 && item.value !== 9998
)

export const WEEK_OPTIONS = [
  { label: '周一', value: 1 },
  { label: '周二', value: 2 },
  { label: '周三', value: 3 },
  { label: '周四', value: 4 },
  { label: '周五', value: 5 },
  { label: '周六', value: 6 },
  { label: '周日', value: 7 }
]

export interface OutboundTask {
  id: string
  name: string
  priorities?: number
  restSeconds?: number
  startWay?: number
  startDate?: string
  times?: string[]
  weeks?: number[]
  isWeekend?: boolean
  weekendTimes?: string[]
  robotNum?: number
  /** 预测拨号任务级开关：null/不填=跟随全局配置 */
  pacingEnabled?: boolean | null
  agentRouteId?: string
  routeName?: string
  lineId?: string
  lineNumber?: string
  isReCall?: boolean
  reCallStatus?: number[]
  reCallNum?: number
  reCallMinutes?: number
  isDuplicates?: boolean
  status?: number
  totalCallNum?: number
  waitCallNum?: number
  playedCallNum?: number
  playingCallNum?: number
  /** 后端 LocalDateTime 序列化成数组，格式化成 yyyy-MM-dd HH:mm 后才能进表格 */
  createTime?: string | number[]
}

export interface OutboundTaskQuery {
  name?: string
  startWay?: number
  lineId?: string
  status?: number
  agentRouteId?: string
  pageNum?: number
  pageSize?: number
}

export interface OutboundTaskSave {
  id?: string
  name: string
  priorities: number
  restSeconds: number
  startWay: number
  startDate?: string
  times: string[]
  weeks: number[]
  isWeekend: boolean
  weekendTimes: string[]
  robotNum: number
  /** 预测拨号任务级开关：不填=跟随全局配置 */
  pacingEnabled?: boolean | null
  agentRouteId: string
  lineId: string
  isReCall: boolean
  reCallStatus: number[]
  reCallNum?: number
  reCallMinutes?: number
  isDuplicates: boolean
}

export interface OutboundRouteOption {
  id: string
  routeCode?: string
  routeName: string
}

export interface OutboundTrunkOption {
  id: string | number
  name: string
  lineNumber?: string
  trunkType?: number
  enabled?: boolean
}

export interface OutboundPhone {
  id: string
  taskId: string
  phone: string
  callParams?: string
  callTime?: string
  status?: number
  callResult?: number
  count?: number
  linkedId?: string
}

export interface OutboundPhoneQuery {
  phone?: string
  status?: number
  callResult?: number
  pageNum?: number
  pageSize?: number
}

/** 已拨打号码按结果码的分布项；各 count 之和等于 played */
export interface OutboundResultCount {
  /** 结果码；-1=未出结果 */
  callResult: number | null
  callResultName: string
  count: number
}

export interface OutboundStats {
  taskId: string
  total: number
  wait: number
  played: number
  playing: number
  /** 预测拨号全局开关（itxinfei-callcenter.outbound.pacing.enabled）；未开启时展示层只给说明 */
  pacingEnabled?: boolean
  /** 任务级开关：null=跟随全局，true/false=按任务覆盖 */
  taskPacingEnabled?: boolean | null
  /** 预测样本量：有挂断结果且能关联通话记录的最近外呼数 */
  sampleSize?: number
  /** 最近一段接通率 0~1 */
  answerRate?: number | null
  /** 最近一段平均通话时长（秒） */
  avgTalkSeconds?: number | null
  /** 本轮建议并发（PacingPlanner 公式，范围 [minConcurrency, robotNum]） */
  plannedConcurrency?: number
  /** 任务配置的并发上限 */
  robotNum?: number
  /** 已拨打号码按结果码的分布；各 count 之和等于 played */
  resultDist?: OutboundResultCount[]
}

/** 样本量低于该值时调度器不动并发，界面同步提示积累中 */
export const PACING_MIN_SAMPLE = 5

export function pageOutboundTasks(params: OutboundTaskQuery) {
  return request.get<Pg<OutboundTask>>('/outbound/page', params as Record<string, unknown>)
}

export function getOutboundTask(id: string) {
  return request.get<OutboundTask & { startWay?: number }>(`/outbound/${id}`)
}

export function createOutboundTask(data: OutboundTaskSave) {
  return request.post<boolean>('/outbound', data)
}

export function updateOutboundTask(data: OutboundTaskSave) {
  return request.put<boolean>('/outbound', data)
}

export function removeOutboundTask(id: string) {
  return request.delete<boolean>(`/outbound/${id}`)
}

export function startOutboundTask(id: string) {
  return request.post<boolean>(`/outbound/${id}/start`)
}

export function pauseOutboundTask(id: string) {
  return request.post<boolean>(`/outbound/${id}/pause`)
}

export function finishOutboundTask(id: string) {
  return request.post<boolean>(`/outbound/${id}/finish`)
}

export function getOutboundStats(id: string) {
  return request.get<OutboundStats>(`/outbound/${id}/stats`)
}

export function listOutboundRoutes() {
  return request.get<OutboundRouteOption[]>('/outbound/route/list')
}

export function listOutboundTrunks() {
  return request.get<OutboundTrunkOption[]>('/outbound/trunk/list')
}

export function pageOutboundPhones(taskId: string, params: OutboundPhoneQuery) {
  return request.get<Pg<OutboundPhone>>(`/outbound/${taskId}/phones`, params as Record<string, unknown>)
}

/** 号码导入结果：除入库数外，把禁呼剔除与重复跳过回给页面，避免「导了 100 个只进去 92 个」说不清 */
export interface OutboundImportResult {
  /** 实际入库号码数 */
  imported: number
  /** 命中启用禁呼名单被剔除的号码数 */
  dncBlocked: number
  /** 任务开启去重时跳过的重复号码数（含与库内已有号码重复） */
  duplicateSkipped: number
}

export function importOutboundPhones(taskId: string, phones: string, params: Record<string, unknown> | null) {
  return request.post<OutboundImportResult>(`/outbound/${taskId}/phones`, { phones, params })
}

export function removeOutboundPhone(taskId: string, phoneId: string) {
  return request.delete<boolean>(`/outbound/${taskId}/phones/${phoneId}`)
}

/** 预约回拨：客户说「下午再打给我」时，把号码连同约定时间丢回任务，到点自动呼出 */
export interface OutboundCallbackPayload {
  /** 客户号码，5-11 位数字，可带 +86 */
  phone: string
  /** 预约拨打时间 yyyy-MM-dd HH:mm，必须晚于当前时间 */
  nextCallTime: string
  /** 机器人参数（可选） */
  params?: Record<string, unknown>
}

export function addOutboundCallback(taskId: string, data: OutboundCallbackPayload) {
  return request.post<boolean>(`/outbound/${taskId}/phones/callback`, data)
}
