import request from '@/utils/request'
import type { Pg } from './skill'

export interface Seat {
  id?: number
  seatNo: string
  name: string
  extension?: string
  seatType?: number
  status?: number
  enabled?: boolean
  maxConcurrent?: number
}

export interface SeatQuery {
  seatNo?: string
  name?: string
  status?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

/** 坐席分页：GET /seat/page */
export function pageSeats(params: SeatQuery) {
  return request.get<Pg<Seat>>('/seat/page', params as Record<string, unknown>)
}
