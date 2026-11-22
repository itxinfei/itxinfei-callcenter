import request from '@/utils/request'
import type { Pg } from './types'

/** 语音用途：0 通用、1 排队音、2 转坐席音、3 IVR 放音 */
export const VOICE_PURPOSE_OPTIONS = [
  { label: '通用', value: 0 },
  { label: '排队音', value: 1 },
  { label: '转坐席音', value: 2 },
  { label: 'IVR 放音', value: 3 }
]

/** 入库格式白名单，与后端 ALLOWED_FORMATS 保持一致 */
export const VOICE_FORMAT_OPTIONS = [
  { label: 'wav', value: 'wav' },
  { label: 'mp3', value: 'mp3' },
  { label: 'gsm', value: 'gsm' },
  { label: 'sln', value: 'sln' }
]

export interface VoiceFile {
  id?: number
  name: string
  fileId?: number
  duration?: number
  format?: string
  purpose?: number
  enabled?: boolean
}

export interface VoiceFileQuery {
  name?: string
  purpose?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageVoiceFiles(params: VoiceFileQuery) {
  return request.get<Pg<VoiceFile>>('/voice/page', params as Record<string, unknown>)
}

export function listVoiceFiles(purpose?: number) {
  return request.get<VoiceFile[]>('/voice/list', purpose === undefined ? undefined : { purpose })
}

export function createVoiceFile(data: VoiceFile) {
  return request.post<boolean>('/voice', data)
}

export function updateVoiceFile(data: VoiceFile) {
  return request.put<boolean>('/voice', data)
}

export function removeVoiceFile(id: number) {
  return request.delete<boolean>(`/voice/${id}`)
}

export function changeVoiceFileEnabled(id: number, enabled: boolean) {
  return request.post<boolean>(`/voice/${id}/enabled`, undefined, { params: { enabled } })
}
