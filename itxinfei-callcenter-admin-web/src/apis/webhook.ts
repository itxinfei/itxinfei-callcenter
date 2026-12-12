import request from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * Webhook 事件订阅：把呼叫事件（通话开始/结束、进出队列、队列放弃）与
 * 挂机后异步产物（摘要生成、录音转写）推给业务系统。
 * 后端口径见 WebhookEventEnum；events 留空表示订阅全部事件。
 */

/** 可订阅事件，与后端 WebhookEventEnum 一一对应 */
export const WEBHOOK_EVENT_OPTIONS = [
  { label: '通话开始', value: 'call.begin' },
  { label: '通话结束', value: 'call.hangup' },
  { label: '摘要生成', value: 'call.summary.ready' },
  { label: '转写完成', value: 'call.transcript.ready' },
  { label: '进入队列', value: 'queue.join' },
  { label: '离开队列', value: 'queue.leave' },
  { label: '队列放弃', value: 'queue.abandon' }
]

export function webhookEventLabel(code?: string) {
  return WEBHOOK_EVENT_OPTIONS.find((item) => item.value === code)?.label ?? code ?? ''
}

/**
 * 表单占位示例地址。
 * 抽成常量而不是写在模板属性字面量里：vue-tsc 对模板中形如 https:// 的字面量
 * 会生成错误的虚拟代码，导致同区块后续绑定误报 TS2339。
 */
export const WEBHOOK_CALLBACK_URL_HINT = 'https://crm.example.com/itxinfei-callcenter/callback'

export interface WebhookRecord {
  id: Id
  /** 订阅名称 */
  name: string
  /** 推送地址，http/https */
  url: string
  /** 签名密钥，留空则不签名；不回显明文，编辑时按留空处理 */
  secret?: string
  /** 订阅事件编码，逗号分隔；留空为全部事件 */
  events?: string
  /** 1 启用 / 0 停用 */
  enabled: number
  remark?: string
}

export interface WebhookQuery {
  /** 名称模糊 */
  name?: string
  /** 地址模糊 */
  url?: string
  /** 1 启用 / 0 停用 */
  enabled?: number
  pageNum?: number
  pageSize?: number
}

export function pageWebhook(params: WebhookQuery) {
  return request.get<Pg<WebhookRecord>>('/webhook/page', params as Record<string, unknown>)
}

export interface WebhookPayload {
  /** 修改时必填 */
  id?: Id
  name: string
  url: string
  /** 留空表示不签名；编辑时留空表示不改原密钥 */
  secret?: string
  /** 留空为订阅全部事件 */
  events?: string[]
  enabled?: number
  remark?: string
}

export function saveWebhook(data: WebhookPayload) {
  return request.post<boolean>('/webhook/save', data)
}

export function updateWebhook(data: WebhookPayload) {
  return request.put<boolean>('/webhook/update', data)
}

export function removeWebhook(id: Id) {
  return request.delete<boolean>(`/webhook/${id}`)
}

/** 配置自检：向指定地址推一条测试报文，返回对端结果，不依赖已保存的订阅 */
export interface WebhookTestResult {
  success: boolean
  statusCode?: number | null
  message?: string
  costMs: number
}

export function testWebhook(data: { url: string; secret?: string; event?: string }) {
  return request.post<WebhookTestResult>('/webhook/test', data)
}

/** 重投历史投递记录：按原报文再推一次 */
export function retryWebhookLog(logId: Id) {
  return request.post<boolean>(`/webhook/retry/${logId}`)
}

export interface WebhookLog {
  id: Id
  webhookId: Id
  /** 事件类型，如 call.hangup */
  eventType?: string
  /** 本次投递唯一标识，对应请求头 X-ITXINFEI-Delivery */
  deliveryId?: string
  /** 推送报文 JSON */
  payload?: string
  /** HTTP 状态码，未发出或网络异常时为空 */
  statusCode?: number | null
  success?: boolean
  /** 对端响应摘要或错误信息 */
  responseText?: string
  /** 耗时毫秒 */
  costMs?: number
}

export function pageWebhookLog(params: {
  webhookId?: Id
  eventType?: string
  success?: boolean
  pageNum?: number
  pageSize?: number
}) {
  return request.get<Pg<WebhookLog>>('/webhook/log/page', params as Record<string, unknown>)
}
