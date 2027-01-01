import request from '@/utils/request'
import type { Pg } from './types'

/** 呼叫类型 */
export const CALL_TYPE_OPTIONS = [
  { label: '呼入', value: 1 },
  { label: '呼出', value: 2 },
  { label: '内部通话', value: 3 }
]

/** 呼出类型 */
export const CALL_OUT_TYPE_OPTIONS = [
  { label: '机器人呼出', value: 10 },
  { label: '分机直拨', value: 21 },
  { label: '网页拨号', value: 22 }
]

/** 通话状态，与后端 CallStateEnum 一致 */
export const CALL_STATE_OPTIONS = [
  { label: '开始', value: 0 },
  { label: '响铃', value: 1 },
  { label: '接听', value: 2 },
  { label: '保持', value: 3 },
  { label: '挂断', value: 10 },
  { label: '分机响铃', value: 101 },
  { label: '分机接听', value: 102 }
]

/** 挂断状态，与后端 CallHangStateEnum 一致 */
export const HANGUP_STATE_OPTIONS = [
  { label: '正常挂断', value: 1000 },
  /** AMD 识别出留言信箱/传真：接通了但没跟真人说上话，业务口径按未触达处理 */
  { label: '机器应答', value: 1003 },
  { label: '空号', value: 1001 },
  { label: '拒接/未接听', value: 1002 },
  { label: '忙', value: 1017 },
  { label: '未应答', value: 1018 },
  { label: '拒接', value: 1021 },
  { label: '坐席已满', value: 9998 },
  { label: '异常挂断', value: 9999 },
  { label: '线路不存在', value: 9990 }
]

/** 对话消息类型 */
export const MESSAGE_TYPE_OPTIONS = [
  { label: '用户', value: 0 },
  { label: '客服', value: 1 },
  { label: '转接客服', value: 2 }
]

export interface CdrRecord {
  id: string
  phone?: string
  type?: number
  outType?: number
  extension?: string
  ivrId?: string
  isTransfer?: boolean
  linkedId?: string
  channelLine?: string
  channelName?: string
  context?: string
  state?: number
  hangupState?: number
  hangupCause?: string
  hangupUser?: string
  /** AMD 检测结果：HUMAN/MACHINE/FAX，未检测为空；由 Asterisk AMD() 在接通后得出 */
  amdStatus?: string | null
  /** AI 重复同一句话的最高次数（≤1 视为正常） */
  repeatCount?: number
  callTime?: string | number
  ringTime?: string | number
  answerTime?: string | number
  hangupTime?: string | number
  fileId?: string
}

/**
 * AMD 应答方展示辅助（与后端 AmdDetector 同口径：认含 MACHINE/FAX/HUMAN 字样）。
 * 列表只在留言信箱/传真时挂提示标签，真人不挂——避免整列都是绿标签的噪音。
 */
export function amdLabel(amd?: string | null): string {
  if (!amd) return '未检测'
  const v = String(amd).toUpperCase()
  if (v.includes('MACHINE')) return '留言信箱'
  if (v.includes('FAX')) return '传真'
  if (v.includes('HUMAN')) return '真人'
  return String(amd)
}

/** 列表标签：仅机器应答需要额外提示；返回 null 表示该通话不展示标签 */
export function amdTag(amd?: string | null): { label: string; color: string } | null {
  if (!amd) return null
  const v = String(amd).toUpperCase()
  if (v.includes('MACHINE')) return { label: '留言信箱', color: 'red' }
  if (v.includes('FAX')) return { label: '传真', color: 'volcano' }
  return null
}

export interface CdrMessage {
  id: string
  callId?: string
  transferId?: string
  type?: number
  fileId?: string
  message?: string
  createTime?: string
}

/** AI 实时会话轮次留档 */
export interface CdrTurn {
  id: string
  agentId?: string
  linkedId?: string
  channelName?: string
  /** 轮次序号，从 1 开始 */
  seq?: number
  userText?: string
  botText?: string
  /** true 表示本轮被客户打断，botText 为截断前已生成部分 */
  interrupted?: boolean
  createTime?: string | number
}

export interface CdrTransfer {
  id: string
  callInfoId?: string
  extension?: string
  queue?: string
  state?: number
  hangupState?: number
  hangupCause?: string
  hangupExt?: boolean
  readyTime?: string | number
  ringTime?: string | number
  answerTime?: string | number
  hangupTime?: string | number
  fileId?: string
}

export interface CdrDetail extends CdrRecord {
  messages?: CdrMessage[]
  transfers?: CdrTransfer[]
  /** 以下为 AI 通话技术指标，非智能体通话为空 */
  agentName?: string
  modelName?: string
  modelProtocol?: string
  voice?: string
  messageCount?: number
  userMessageCount?: number
  botMessageCount?: number
  usageDate?: string
  usageSecondsToday?: number
  usageCallCountToday?: number
  /** 模型侧上报的 token，0 表示该协议未采到 */
  promptTokens?: number
  completionTokens?: number
  /** 客户打断机器人次数 */
  interruptCount?: number
  /** 本通 token 成本（元），单价未配时为 0 */
  tokenCost?: number
  /** 该智能体当日累计 token 成本（元） */
  usageCostToday?: number
  /** 机器人重复话术次数（连续两轮几乎同话才计） */
  repeatCount?: number
}

/** 今日 24 小时分布，固定 24 条，0—23 顺序 */
export interface CdrHourlyStat {
  hour: number
  total: number
  answered: number
  missed: number
}

export interface CdrStats {
  date: string
  totalCalls: number
  answeredCalls: number
  inboundCalls: number
  outboundCalls: number
  innerCalls: number
  aiCalls: number
  transferCalls: number
  answerRate: number
  aiRate: number
  avgDurationSeconds: number
  hourly?: CdrHourlyStat[]
}

/** AI 与人工服务占比，以已接听通话为分母 */
export interface CdrAiShare {
  begin: string
  end: string
  totalCalls: number
  answeredCalls: number
  /** AI 独立完成（呼入、未转人工且已接听） */
  aiCalls: number
  transferCalls: number
  /** 其他人工处理（已接听 - AI 独立完成 - 转人工，下限 0） */
  otherCalls: number
  aiRate: number
  transferRate: number
  otherRate: number
}

export function getCdrAiShare(params: { begin?: string; end?: string } = {}) {
  return request.get<CdrAiShare>('/cdr/ai-share', params as Record<string, unknown>)
}

/**
 * 坐席工时行：实际来自坐席状态流水，计划来自排班（call_seat_schedule + call_shift）。
 * 占用率 =(通话+示忙)/在线；达成率 =在线/计划。有排班未出勤的坐席也会返回（缺勤行）。
 */
export interface CdrSeatWorktime {
  seatId: number
  seatNo: string
  name: string
  extension: string
  /** 在线时长（秒），离线段不计入 */
  onlineSeconds: number
  talkSeconds: number
  /** 示忙时长（秒）：小休 + 话后处理 */
  busySeconds: number
  idleSeconds: number
  occupancyRate: number
  /** 计划时长（秒）：排班班次按统计区间裁剪后的应在线时长，未排班为 0 */
  planSeconds: number
  /** 偏差时长（秒）：在线 - 计划，负数表示在线不足 */
  diffSeconds: number
  /** 达成率（%）：在线 / 计划，未排班或计划为 0 时为 0 */
  completionRate: number
}

export function getCdrSeatWorktime(params: { begin?: string; end?: string } = {}) {
  return request.get<CdrSeatWorktime[]>('/cdr/seat-worktime', params as Record<string, unknown>)
}

export interface CdrRecording {
  fileId?: string
  url?: string
}

/** 坐席/线路/队列维度报表行 */
export interface CdrDimensionStat {
  key: string
  total: number
  answered: number
  missed: number
  inbound: number
  outbound: number
  transferred: number
  /** 接通率，后端已算成 0-100 的百分数 */
  answerRate: number
  talkSeconds: number
  avgSeconds: number
}

export interface CdrQuery {
  phone?: string
  type?: number
  outType?: number
  extension?: string
  channelLine?: string
  state?: number
  hangupState?: number
  isTransfer?: boolean
  /** 话术重复：true 只看有重复的，false 只看没重复的，不传不过滤 */
  hasRepeat?: boolean
  linkedId?: string
  beginTime?: string
  endTime?: string
  pageNum?: number
  pageSize?: number
  /** 导出专用：号码是否脱敏，默认 true；仅显式传 false 才导出完整手机号 */
  mask?: boolean
}

export function pageCdrRecords(params: CdrQuery) {
  return request.get<Pg<CdrRecord>>('/cdr/page', params as Record<string, unknown>)
}

export function getCdrDetail(id: string) {
  return request.get<CdrDetail>(`/cdr/${id}`)
}

export function getCdrStats(date?: string) {
  return request.get<CdrStats>('/cdr/stats', date ? { date } : undefined)
}

export function getCdrRecording(id: string) {
  return request.get<CdrRecording>(`/cdr/${id}/recording`)
}

/** 录音内容：返回原始响应（Blob），归属校验在服务端；播放用 objectURL，别再直连文件服务 */
export function downloadCdrRecording(id: string) {
  return request.download(`/cdr/${id}/recording/content`)
}

/** AI 通话的轮次级留档：第几句、模型整段应答、是否被打断；按轮次序号升序 */
export function getCdrTurns(id: string) {
  return request.get<CdrTurn[]>(`/cdr/${id}/turns`)
}

/** 录音转写状态，与后端 RecordTranscriptServiceImpl 常量一致 */
export const TRANSCRIPT_STATUS_OPTIONS = [
  { label: '待转写', value: 0 },
  { label: '成功', value: 1 },
  { label: '失败', value: 2 }
]

export interface CdrTranscript {
  id: string
  callId?: string
  fileId?: string
  engine?: string
  status?: number
  textContent?: string
  sentenceCount?: number
  durationSeconds?: number
  costMs?: number
  errorMsg?: string
  retryCount?: number
  createTime?: string | number
  updateTime?: string | number
}

/** 录音转写文本：一段录音一条（主录音 + 各转接段）；未触发或无录音为空列表 */
export function getCdrTranscripts(id: string) {
  return request.get<CdrTranscript[]>(`/cdr/${id}/transcript`)
}

/** 手动补一次转写：后端对未成功的段执行 ASR；无记录返回 false，全部成功返回 true */
export function retryCdrTranscript(id: string) {
  return request.post<boolean>(`/cdr/${id}/transcript/retry`)
}

/** 坐席、线路或队列维度报表 */
export function reportCdr(dimension: 'seat' | 'line' | 'queue', params: CdrQuery = {}) {
  return request.get<CdrDimensionStat[]>('/cdr/report', { dimension, ...params } as Record<string, unknown>)
}

/** 按当前筛选条件导出 CSV，浏览器直接落盘；后端业务失败会以 JSON 回包，这里负责提示 */
export async function exportCdrCsv(params: CdrQuery = {}) {
  const response = await request.download('/cdr/export', params as Record<string, unknown>)
  const blob = response.data
  if (blob.type && blob.type.indexOf('application/json') >= 0) {
    const text = await blob.text()
    let message = '导出失败'
    try {
      const body = JSON.parse(text) as { msg?: string; message?: string }
      message = body.msg || body.message || message
    } catch {
      // 解析不出来就用默认提示
    }
    throw new Error(message)
  }
  const disposition = String(response.headers['content-disposition'] || '')
  const matched = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
  const fileName = matched ? decodeURIComponent(matched[1]) : '通话记录.csv'
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}
