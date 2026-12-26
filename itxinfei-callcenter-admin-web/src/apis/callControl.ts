import request from '@/utils/request'
import { buildAuthorization, getToken } from '@/utils/auth'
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
  /** ORIGINATING / RINGING / ANSWERED / HOLD / CONSULTING / CONFERENCE / HUNGUP / FAILED / TRANSFERRED */
  status: string
  detail?: string
  held?: boolean
  heldAt?: string
  monitorMode?: string
  /** 咨询转/会议第三方 */
  thirdTarget?: string
  thirdChannel?: string
  /** 第三方是否已真正进入会议房间 */
  thirdJoined?: boolean
  /** 临时会议房间 */
  room?: string
  createdAt?: string
  answeredAt?: string
  endedAt?: string
}

export interface CallControlEvent {
  id: number
  callId: string
  type: string
  status?: string
  seatId?: Id
  agentChannel?: string
  target?: string
  targetChannel?: string
  linkedId?: string
  detail?: string
  timestamp?: string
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

/** 咨询转：客户听保持音乐，坐席先与被咨询方通话 */
export function consultCall(callId: string, target: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/consult`, { target })
}

/** 完成咨询转：客户转给被咨询方，坐席退出 */
export function completeConsultCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/consult/complete`)
}

/** 取消咨询：挂断被咨询方，恢复坐席与客户 */
export function cancelConsultCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/consult/cancel`)
}

/** 三方会议：客户、坐席与第三方进入同一会议 */
export function conferenceCall(callId: string, target: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/conference`, { target })
}

/** 结束会议：挂断第三方，恢复坐席与客户 */
export function endConferenceCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/conference/end`)
}

/**
 * 订阅 AMI 通话事件。EventSource 不能带 Authorization，这里改用 fetch 流；
 * 断线由调用方控制 AbortSignal 并自行重连。
 */
export async function streamCallEvents(
  onEvent: (event: CallControlEvent) => void,
  signal: AbortSignal
) {
  const token = getToken()
  const response = await fetch('/api/itxinfei-callcenter-aster/call-control/stream', {
    method: 'GET',
    headers: { Authorization: buildAuthorization(token), Accept: 'text/event-stream' },
    cache: 'no-store',
    signal
  })
  if (!response.ok) {
    throw new Error(`SSE 连接失败: HTTP ${response.status}`)
  }
  if (!response.body) {
    throw new Error('SSE 连接没有响应体')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) return
    buffer += decoder.decode(value, { stream: true })
    buffer = buffer.replace(/\r\n/g, '\n')
    let boundary = buffer.indexOf('\n\n')
    while (boundary >= 0) {
      const block = buffer.slice(0, boundary)
      buffer = buffer.slice(boundary + 2)
      let eventName = 'message'
      const dataLines: string[] = []
      for (const line of block.split('\n')) {
        if (line.startsWith('event:')) eventName = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
      }
      if (eventName === 'call' && dataLines.length) {
        try {
          onEvent(JSON.parse(dataLines.join('\n')) as CallControlEvent)
        } catch {
          // 单条事件解析失败不能断开整条流，下一条继续
        }
      }
      boundary = buffer.indexOf('\n\n')
    }
  }
}

/** 保持：客户听等待音乐，坐席静默 */
export function holdCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/hold`)
}

/** 恢复：退出保持并重新桥接 */
export function unholdCall(callId: string) {
  return request.post<CallControlCall>(`/call-control/${callId}/unhold`)
}

/** 监听票据：一次一密，5 分钟有效 */
export interface MonitorTicket {
  code: string
  callId: string
  mode: string
  supervisorSeat: Id
  expireTime: string
}

/** 申请监听票据：监听/耳语/强插前必须先取一次性票据，防止接口被拿去无限监听 */
export function applyMonitorTicket(
  callId: string,
  mode: 'listen' | 'whisper' | 'barge',
  supervisorSeat: Id,
  operator?: Id
) {
  return request.post<MonitorTicket>('/call-control/monitor/ticket', {
    callId,
    mode,
    supervisorSeat,
    operator
  })
}

/** 监听：listen 只听 / whisper 耳语 / barge 强插，先振铃主管终端；ticket 为必传的监听票据码 */
export function monitorCall(
  callId: string,
  mode: 'listen' | 'whisper' | 'barge',
  supervisorSeat: Id,
  ticket: string
) {
  return request.post<CallControlCall>(
    `/call-control/${callId}/monitor?mode=${mode}&supervisorSeat=${supervisorSeat}&ticket=${ticket}`
  )
}
