import request from '@/utils/request'
import type { Id } from './types'

export interface WorkbenchSeat {
  id: Id
  seatNo: string
  name: string
  extension?: string
  /** 绑定的系统用户 ID，用于主管分机自动映射 */
  userId?: Id
  /** 0 离线 1 空闲 2 通话中 3 小休 4 话后处理 */
  status: number
  statusName: string
  /** 分机设备是否已注册，和 status 是两个概念：status 是签入，registered 是话机在线 */
  registered?: boolean
  registerUserAgent?: string
  queues: string[]
  todayCalls: number
  todayAnswered: number
  todayTalkSeconds: number
  todayAnswerRate: number
}

export interface WorkbenchQueue {
  skillId: Id
  queueName: string
  showName: string
  members: number
  paused: number
  available: number
}

export interface WorkbenchSummary {
  total: number
  online: number
  /** 分机设备已注册的坐席数 */
  devicesOnline: number
  idle: number
  busy: number
  rest: number
  afterCall: number
}

export interface WorkbenchBoard {
  summary: WorkbenchSummary
  seats: WorkbenchSeat[]
  queues: WorkbenchQueue[]
}

export function fetchSeatBoard() {
  return request.get<WorkbenchBoard>('/seat/workbench/board')
}

/** 签入。lineId 是线路中继的 Asterisk 端点（trunk_xxx），留空走系统兜底线路。 */
export function checkInSeat(id: Id, lineId?: string) {
  return request.post<boolean>(
    `/seat/workbench/${id}/check-in`,
    undefined,
    lineId ? { params: { lineId } } : undefined
  )
}

export function checkOutSeat(id: Id) {
  return request.post<boolean>(`/seat/workbench/${id}/check-out`)
}

export function resumeSeat(id: Id) {
  return request.post<boolean>(`/seat/workbench/${id}/resume`)
}
