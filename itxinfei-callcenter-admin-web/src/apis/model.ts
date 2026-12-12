import request, { Request } from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * 字典服务挂在 itxinfei-callcenter-system。
 * <br/>
 * 后端按 Accept-Language 全等匹配 locale，而浏览器默认发的是 `zh-CN,zh;q=0.9`，
 * 这里显式固定成 zh-CN，否则字典接口会稳定返回空数组。
 */
const dictRequest = new Request({
  baseURL: '/api/itxinfei-callcenter-system',
  headers: { 'Accept-Language': 'zh-CN' }
})

/** 后台字典管理页维护的下拉选项，改字典刷新页面即生效，下面两份常量只作兜底 */
export interface DictOption {
  label: string
  value: string
}

export async function listDictOptions(dictTypeCode: string): Promise<DictOption[]> {
  try {
    const res = await dictRequest.get<Array<{ code?: string; name?: string }>>(
      '/core/dict/getDictListByType',
      { dictTypeCode_eq: dictTypeCode }
    )
    return (res.data ?? [])
      .filter((item) => item.code && item.name)
      .map((item) => ({ label: item.name as string, value: item.code as string }))
  } catch {
    return []
  }
}

/** 厂商选项，与底座字典 MODEL_PROVIDER 保持一致，未知厂商可在表单里手填 */
export const MODEL_PROVIDER_OPTIONS = [
  { label: '阿里云百炼（dashscope）', value: 'dashscope' },
  { label: '火山引擎（volcengine）', value: 'volcengine' },
  { label: '深度求索 DeepSeek', value: 'deepseek' },
  { label: '智谱 GLM（zhipu）', value: 'zhipu' },
  { label: '月之暗面 Kimi（moonshot）', value: 'moonshot' },
  { label: 'MiniMax', value: 'minimax' },
  { label: '科大讯飞（iflytek）', value: 'iflytek' },
  { label: '百度千帆（qianfan）', value: 'qianfan' },
  { label: '腾讯混元（hunyuan）', value: 'hunyuan' },
  { label: '百川智能（baichuan）', value: 'baichuan' },
  { label: '阶跃星辰（stepfun）', value: 'stepfun' },
  { label: '零一万物（lingyiwanwu）', value: 'lingyiwanwu' },
  { label: 'OpenAI', value: 'openai' }
]

/**
 * 已核实的 OpenAI 兼容地址预置（截至 2026-12，均取自厂商官方文档或实测）：
 * 在模型表单里点一下即填入，地址仍可改。
 * <br/>
 * 未列出的厂商同样支持：级联协议对任何 OpenAI 兼容端点通用，
 * 填该厂商控制台给出的兼容地址（通常形如 https://域名/v1），再点「检测」验证即可。
 */
export interface ProviderPreset {
  /** OpenAI 兼容基地址，填到版本号即可（自动补 /chat/completions） */
  url: string
  /** 该厂商当前可用的代表模型标识，点选即填入模型标识 */
  models: string[]
}

export const MODEL_PROVIDER_PRESETS: Record<string, ProviderPreset> = {
  dashscope: {
    url: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    models: ['qwen3.8-flash']
  },
  deepseek: {
    url: 'https://api.deepseek.com',
    models: ['deepseek-flash']
  },
  moonshot: {
    url: 'https://api.moonshot.cn/v1',
    models: ['kimi-k3.1-pro']
  },
  baichuan: {
    url: 'https://api.baichuan-ai.com/v1',
    models: ['Baichuan4-Turbo', 'Baichuan4-Air']
  }
}

/**
 * 接入协议，与底座字典 MODEL_PROTOCOL 保持一致。
 * <br/>
 * 决定运行期用哪个适配器连模型：同协议的厂商换一家只改本页数据，跨协议族才需要新增适配器实现。
 */
export const MODEL_PROTOCOL_OPTIONS = [
  { label: 'OpenAI Realtime', value: 'openai-realtime' },
  { label: 'OpenAI Chat 兼容', value: 'openai-chat' },
  { label: '豆包实时语音', value: 'volc-realtime' },
  { label: '讯飞星火 WebSocket', value: 'iflytek-ws' },
  { label: '级联（ASR+LLM+TTS）', value: 'cascaded' }
]

export const MODEL_PROTOCOL_LABELS: Record<string, string> = {
  'openai-realtime': 'OpenAI Realtime',
  'openai-chat': 'OpenAI Chat',
  'volc-realtime': '豆包实时语音',
  'iflytek-ws': '讯飞星火',
  cascaded: '级联组合'
}

/** 模型类型，底座字典 MODEL_TYPE 目前只有 4=多模态模型 */
export const MODEL_TYPE_OPTIONS = [{ label: '多模态模型', value: 4 }]

export const MODEL_TYPE_LABELS: Record<number, string> = {
  4: '多模态模型'
}

export interface CallModel {
  id?: Id
  name: string
  provider: string
  /** 接入协议，字典 MODEL_PROTOCOL；为空按 openai-realtime 处理 */
  protocol?: string
  /** 后端列表接口经全局序列化会把数字写成字符串，这里两种都接受 */
  type?: number | string
  /** 传给模型的实际模型标识，如 qwen3.8-omni-flash-realtime */
  model: string
  url: string
  /** 单通电话时长上限（秒）；不填=继承智能体配置或默认 300，0=不限 */
  maxCallSeconds?: number | null
  /** 单日累计时长上限（秒）；不填=继承或默认 1800，0=不限 */
  maxDailySeconds?: number | null
  /** 输入 token 单价（元/千 token），按厂商报价填，留空或 0 表示未配置、成本记 0 */
  promptPricePer1k?: number | null
  /** 输出 token 单价（元/千 token），同上 */
  completionPricePer1k?: number | null
  /** 列表接口不返回，详情接口才带 */
  apiKey?: string
  createUser?: Id
  createUserName?: string
  createTime?: string
}

export interface CallModelQuery {
  name?: string
  provider?: string
  protocol?: string
  type?: number
  pageNum?: number
  pageSize?: number
}

export function pageModels(params: CallModelQuery) {
  return request.get<Pg<CallModel>>('/model/page', params as Record<string, unknown>)
}

export function getModel(id: Id) {
  return request.get<CallModel>(`/model/${id}`)
}

export function createModel(data: CallModel) {
  return request.post<boolean>('/model', data)
}

export function updateModel(data: CallModel) {
  return request.put<boolean>('/model', data)
}

export function removeModel(id: Id) {
  return request.delete<boolean>(`/model/${id}`)
}

export interface ModelProbeResult {
  id: Id
  name: string
  url: string
  host?: string
  port?: number
  reachable: boolean
  dnsMillis: number
  connectMillis: number
  message: string
  checkedAt: string
}

/** 连通性探测：仅做域名解析 + TCP 建连，不校验 Key 与模型名 */
export function probeModel(id: Id) {
  return request.post<ModelProbeResult>(`/model/${id}/probe`)
}

/** 检测单段结果；ok=null 表示该协议下无法校验，页面显示"跳过" */
export interface ModelVerifyStep {
  code: string
  title: string
  ok: boolean | null
  millis?: number
  detail?: string
}

export interface ModelVerifyResult {
  id: Id
  name: string
  provider?: string
  protocol?: string
  model?: string
  url?: string
  host?: string
  port?: number
  steps: ModelVerifyStep[]
  conclusion?: string
  healthy?: boolean
  advice?: string
  checkedAt?: string
}

/**
 * 接入检测：DNS → TCP → Key 鉴权 → 模型名。
 * <br/>
 * 和 probe 的区别是真的拿 Key 发一次请求，能区分"网络不通 / Key 无效 / 模型名不被认可"。
 */
export function verifyModel(id: Id) {
  return request.post<ModelVerifyResult>(`/model/${id}/verify`)
}

export interface ModelOption {
  id: Id
  name: string
  code?: string
}

export function listModelOptions() {
  return request.get<ModelOption[]>('/model/dropdown')
}

/** 后端是否已装载大模型客户端；false 表示这套部署没配 API Key，AI 只做降级不影响话务 */
export function getAiStatus() {
  return request.get<{ configured: boolean }>('/model/ai-status')
}

/** 音色创建类型，与底座字典 VOICE_CREATE_TYPE 一致 */
export const VOICE_CREATE_TYPE_OPTIONS = [
  { label: '模型内置', value: 0 },
  { label: '音色克隆', value: 1 },
  { label: '音色设计', value: 2 }
]

export const VOICE_CREATE_TYPE_LABELS: Record<number, string> = {
  0: '模型内置',
  1: '音色克隆',
  2: '音色设计'
}

export interface CallModelVoice {
  id?: Id
  name: string
  description?: string
  modelId: Id
  /** 资源文件ID或可直接访问的音频地址 */
  voiceFile: string
  /** 真正传给模型的音色值，如 Raymond */
  voiceId: string
  createType?: number | string
  createTime?: string
}

export interface CallModelVoiceQuery {
  modelId?: Id
  name?: string
  createType?: number
  pageNum?: number
  pageSize?: number
}

export function pageModelVoices(params: CallModelVoiceQuery) {
  return request.get<Pg<CallModelVoice>>('/model/voice/page', params as Record<string, unknown>)
}

export function getModelVoice(id: Id) {
  return request.get<CallModelVoice>(`/model/voice/${id}`)
}

export function createModelVoice(data: CallModelVoice) {
  return request.post<boolean>('/model/voice', data)
}

export function updateModelVoice(data: CallModelVoice) {
  return request.put<boolean>('/model/voice', data)
}

export function removeModelVoice(id: Id) {
  return request.delete<boolean>(`/model/voice/${id}`)
}
