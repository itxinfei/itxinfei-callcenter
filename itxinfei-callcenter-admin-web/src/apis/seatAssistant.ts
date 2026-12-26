/**
 * 坐席实时助手 SSE 通道。
 *
 * 不用 EventSource：它不能自定义请求头，只能把令牌拼进 URL（会落浏览器历史、
 * nginx access log、Referer）。这里改用 fetch 流式读取 + Authorization 头，
 * 与 callControl.streamCallEvents 同口径；内部做有限次退避重连，close() 可终止。
 */
import request from '@/utils/request'
import { buildAuthorization, getToken } from '@/utils/auth'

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

/** 流句柄：onopen 可赋值；close() 终止连接与重连 */
export interface AssistantStreamHandle {
  onopen: (() => void) | null
  close: () => void
}

const MAX_RETRIES = 5
const RETRY_BASE_MS = 1000

/** 按客户这句话召回推荐话术，最多 3 条；无命中返回空数组 */
export function fetchSuggestions(linkedId: string, text: string) {
  return request.get<Suggestion[]>(`/seat-assistant/suggest?linkedId=${encodeURIComponent(linkedId)}&text=${encodeURIComponent(text)}`)
}

/** 建立 SSE 连接；断线自动退避重连，重连耗尽后回调 onError */
export function openAssistantStream(
  linkedId: string,
  onEvent: (event: SeatAssistantEvent) => void,
  onError: (message: string) => void
): AssistantStreamHandle {
  let closed = false
  let retries = 0
  let controller: AbortController | null = null
  let retryTimer: ReturnType<typeof setTimeout> | undefined

  const handle: AssistantStreamHandle = {
    onopen: null,
    close() {
      closed = true
      if (controller) controller.abort()
      if (retryTimer) window.clearTimeout(retryTimer)
    }
  }

  async function start() {
    if (closed) return
    // 每次（重）连都取最新令牌，避免长连接期间令牌刷新后仍用旧值
    const token = getToken()
    if (!token) {
      onError('未登录，无法建立实时助手连接')
      return
    }
    controller = new AbortController()
    try {
      const response = await fetch(
        `/api/itxinfei-callcenter-aster/seat-assistant/stream?linkedId=${encodeURIComponent(linkedId)}`,
        {
          method: 'GET',
          // 前缀口径统一由 utils/auth 的 buildAuthorization 生成（DEC-18）
          headers: { Authorization: buildAuthorization(token), Accept: 'text/event-stream' },
          cache: 'no-store',
          signal: controller.signal
        }
      )
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
      }
      if (!response.body) {
        throw new Error('SSE 连接没有响应体')
      }
      if (handle.onopen) handle.onopen()
      retries = 0

      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      while (!closed) {
        const { done, value } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        buffer = buffer.replace(/\r\n/g, '\n')
        let boundary = buffer.indexOf('\n\n')
        while (boundary >= 0) {
          const block = buffer.slice(0, boundary)
          buffer = buffer.slice(boundary + 2)
          let dataLines: string[] = []
          for (const line of block.split('\n')) {
            if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
          }
          if (dataLines.length) {
            try {
              onEvent(JSON.parse(dataLines.join('\n')) as SeatAssistantEvent)
            } catch {
              // 单条坏消息不影响后续事件
            }
          }
          boundary = buffer.indexOf('\n\n')
        }
      }
    } catch (e) {
      if (closed || (e instanceof DOMException && e.name === 'AbortError')) return
    }
    if (closed) return
    if (retries >= MAX_RETRIES) {
      onError('实时助手连接已断开，请手动重连')
      return
    }
    retries += 1
    const delay = RETRY_BASE_MS * Math.pow(2, retries - 1)
    onError('实时助手连接已断开，正在重连…')
    retryTimer = window.setTimeout(start, delay)
  }

  void start()
  return handle
}
