import request from '@/utils/request'
import type { Id } from './types'

export interface CallControlCall {
  callId: string
  seatId?: Id
  seatNo?: string
  seatName?: string
  extension?: string
  agentEndpoint?: string
  /** 坐席终端类型 web/udp */
  device?: string
  agentChannel?: string
  target?: string
  targetChannel?: string
  linkedId?: string
  /** ORIGINATING / RINGING / ANSWERED / HOLD / HUNGUP / FAILED / TRANSFERRED */
  status: string
  detail?: string
  held?: boolean
  heldAt?: string
  monitorMode?: string
  createdAt?: string
  answeredAt?: string
  endedAt?: string
}

/** 坐席在途通话：呼入通话没有点击外呼会话，按坐席从 Asterisk 通道反查 */
export function fetchLiveCalls(seatId?: Id) {
  const query = seatId ? `?seatId=${seatId}` : ''
  return request.get<CallControlCall[]>(`/call-control/live${query}`)
}

/** 点击外呼：先振铃坐席终端，接听后拨叫 target */
export function originateCall(payload: { seatId: Id; target: string; device?: string; callerId?: string }) {
  return request.post<CallControlCall>('/call-control/originate', payload)
}

/** 挂断：按 callId 同时挂断坐席腿与被叫腿 */
export function hangupCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/hangup`)
}

/** 盲转：被叫腿重定向到 target，坐席腿挂断 */
export function transferCall(callId: string, target: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/transfer`, { target })
}

/** 保持：客户听等待音乐，坐席静默 */
export function holdCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/hold`)
}

/** 恢复：退出保持并重新桥接 */
export function unholdCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/unhold`)
}

/** 监听：listen 只听 / whisper 耳语 / barge 强插，先振铃主管终端 */
export function monitorCall(callId: string, mode: 'listen' | 'whisper' | 'barge', supervisorSeat: Id) {
  return request.post<CallControlCall>(
    `/call-control/${callId}/monitor?mode=${mode}&supervisorSeat=${supervisorSeat}`
  )
}
