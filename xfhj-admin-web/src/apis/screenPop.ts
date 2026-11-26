import request from '@/utils/request'

export interface ScreenPopRecent {
  callTime?: string
  extension?: string
  state?: string
  durationSeconds?: number
}

export interface ScreenPop {
  seatId: number
  seatName: string
  extension: string
  maskedPhone: string
  callTime?: string
  callState?: string
  totalCalls: number
  connectedCalls: number
  connectRate: number
  lastCallTime?: string
  recent: ScreenPopRecent[]
}

/** 号码一律脱敏返回，全号只在通话详情里出现 */
export function fetchScreenPop(seatId: number | string) {
  return request.get<ScreenPop>('/screen-pop/call', { params: { seatId } })
}
