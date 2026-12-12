import request from '@/utils/request'
import { resourceRequest } from '@/utils/request'
import type { Id, Pg } from './types'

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
  id?: Id
  name: string
  /** 雪花 ID 长度 ≥16 时后端输出字符串，这里不能声明成 number */
  fileId?: Id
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

/**
 * 语音清单兜底：接口字段缺失、类型变化或演示模式未命中时 data 可能不是数组，
 * 直接交给页面 .map/.filter 会整个页面崩掉，统一在这里收敛成空数组。
 */
export function voiceList(data: unknown): VoiceFile[] {
  return Array.isArray(data) ? (data as VoiceFile[]) : []
}

export function createVoiceFile(data: VoiceFile) {
  return request.post<boolean>('/voice', data)
}

export function updateVoiceFile(data: VoiceFile) {
  return request.put<boolean>('/voice', data)
}

export function removeVoiceFile(id: Id) {
  return request.delete<boolean>(`/voice/${id}`)
}

export function changeVoiceFileEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/voice/${id}/enabled`, undefined, { params: { enabled } })
}

/** TTS 预生成入参：文本提前合成音频入库，返回语音库记录 */
export interface TtsPregenInput {
  text: string
  name?: string
  purpose?: number
  /** 离线合成模型名，留空走后端缺省 cosyvoice-v2 */
  model?: string
  voice?: string
  /** 采样率 Hz，留空走 8000 */
  sampleRate?: number
}

export function pregenerateVoice(data: TtsPregenInput) {
  return request.post<VoiceFile>('/tts/pregen', data)
}

/** 批量预生成明细的一条：状态 0待处理 1执行中 2成功 3失败 */
export interface TtsPregenTaskItem {
  seq: number
  content: string
  name?: string
  status: number
  voiceName?: string
  errorMessage?: string
  retryCount: number
}

/** 批量预生成批次进度：批次头计数 + 明细列表 */
export interface TtsPregenTask {
  /** 雪花 ID ≥16 位，后端按全局 Long2StringJacksonConverter 输出字符串，必须按 string 承载 */
  id: string
  /** 批次状态：0待处理 1执行中 2已完成（有失败也算完成，看 failedCount） */
  status: number
  totalCount: number
  successCount: number
  failedCount: number
  items: TtsPregenTaskItem[]
}

/** 批量预生成：提交后立即返回批次ID（雪花 ID 字符串），合成在后台跑；一次最多 20 条 */
export function pregenerateVoiceBatch(items: TtsPregenInput[]) {
  return request.post<string>('/tts/pregen/batch', items)
}

/** 查询批次进度与失败明细 */
export function fetchTtsPregenTask(id: string) {
  return request.get<TtsPregenTask>(`/tts/pregen/task/${id}`)
}

/** 重试批次内全部失败条目（已成功的不动） */
export function retryTtsPregenFailed(id: string) {
  return request.post<boolean>(`/tts/pregen/task/${id}/retry-failed`, undefined)
}

/** 语音上传：走底座资源服务 /file/upload，返回文件记录 ID */
export async function uploadVoiceAudio(file: File) {
  const data = new FormData()
  data.append('file', file)
  const res = await resourceRequest.post<number | string>('/itxinfei-callcenter-resource/file/upload', data, {
    timeout: 60000
  })
  return res.data
}

/** 取文件外链，用于试听；返回的是可直接访问的地址 */
export function getVoiceFileUrl(fileId: number | string) {
  return resourceRequest.get<string>(`/itxinfei-callcenter-resource/file/url/${fileId}`)
}
