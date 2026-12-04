/**
 * 坐席实时助手 SSE 通道。
 * EventSource 不能自定义请求头，JwtUtil 支持从查询参数 Authorization 读取令牌。
 */
import request from '@/utils/request'
import { getToken } from '@/utils/auth'

export type SeatAssistantEventType = 'USER_TEXT' | 'BOT_TEXT' | 'TURN_DONE' | 'ALERT'
export type SeatAssistantAlertType = 'BARGE_IN' | 'SILENCE' | 'SILENCE_HANGUP'

export interface SeatAssistantEvent {
  type: SeatAssistantEventType
  linkedId?: string
  channel?: string
  seq: number
  text?: string
  interrupted?: boolean
  alertType?: SeatAssistantAlertType
  message?: string
  timestamp: number
}

/** 知识库召回的话术片段 */
export interface Suggestion {
  kbName?: string
  title?: string
  content?: string
  score?: number
}

/** 按客户这句话召回推荐话术，最多 3 条；无命中返回空数组 */
export function fetchSuggestions(linkedId: string, text: string) {
  return request.get<Suggestion[]>(`/seat-assistant/suggest?linkedId=${encodeURIComponent(linkedId)}&text=${encodeURIComponent(text)}`)
}

/** 建立 SSE 连接；认证失败或网络异常时抛错，由调用方决定重试 */
export function openAssistantStream(
  linkedId: string,
  onEvent: (event: SeatAssistantEvent) => void,
  onError: (message: string) => void
): EventSource {
  const token = getToken()
  const params = new URLSearchParams({ linkedId, Authorization: `jpower ${token}` })
  const source = new EventSource(`/api/xfhj-aster/seat-assistant/stream?${params.toString()}`)
  source.addEventListener('assistant', (raw) => {
    try {
      onEvent(JSON.parse(String(raw.data)) as SeatAssistantEvent)
    } catch {
      // 单条坏消息不影响后续事件
    }
  })
  source.onerror = () => {
    onError('实时助手连接已断开')
  }
  return source
}
