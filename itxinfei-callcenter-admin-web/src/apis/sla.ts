import request from '@/utils/request'

/** SLA 半小时趋势槽，固定 0—47（slot = 小时 × 2 + 半点），按进队时间归属 */
export interface SlaSlot {
  slot: number
  /** 进队量 */
  total: number
  /** 接通量 */
  answered: number
  /** 放弃量 */
  abandoned: number
  /** 20 秒内接通量；服务水平 = slaAnswered / total */
  slaAnswered: number
}

/** SLA 队列维度明细行 */
export interface SlaQueueRow {
  /** Asterisk 物理队列名 */
  queueName?: string
  total: number
  answered: number
  abandoned: number
  /** 接听率，百分比，保留两位 */
  answerRate: number
  /** 放弃率，百分比，保留两位 */
  abandonRate: number
  /** 接通平均等待秒数 */
  avgWaitSeconds: number
  /** 服务水平：20 秒内接通的占比，百分比，保留两位 */
  serviceLevel: number
}

/**
 * SLA 报表总览。
 * 数据源 call_queue_event，按「一次进队」统计：同一通电话在同一队列的多次事件合并成一行，
 * 一通电话转接多个队列时按队列分别计一行，所以总量是「进队次数」而不是通话数。
 * 没有事件时后端返回全 0。
 */
export interface SlaReport {
  begin?: string
  end?: string
  total: number
  answered: number
  abandoned: number
  answerRate: number
  abandonRate: number
  /** 接通平均等待秒数，从进队到离开队列的时长 */
  avgWaitSeconds: number
  /** 放弃平均等待秒数，来自 Asterisk abandon 事件的 holdtime */
  avgAbandonSeconds: number
  /** 服务水平：20 秒内接通的占比，百分比，保留两位 */
  serviceLevel: number
  /** 半小时趋势，固定 48 条；跨天查询时同一槽位为多日合并值 */
  slots: SlaSlot[]
  /** 队列维度明细 */
  queues: SlaQueueRow[]
}

/**
 * 拉取 SLA 报表。begin/end 为 yyyy-MM-dd，都不传取今天；区间为闭区间。
 */
export function getSlaReport(params: { begin?: string; end?: string; queueName?: string; limit?: number }) {
  return request.get<SlaReport>('/sla/report', params as Record<string, unknown>)
}
