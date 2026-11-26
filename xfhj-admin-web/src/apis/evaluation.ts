import request from '@/utils/request'

/** 评价模式：1 五分制 2 两键制 3 关闭 */
export type EvalMode = number

export interface EvalSetting {
  id?: number
  mode: number
  promptFile: string
  keyTimeoutSeconds: number
  repeatTimes: number
  allowComment: boolean
  /** 低分自动建单：1 开 0 关，默认关 */
  autoTicketOnLow?: number
  enabled: boolean
}

export interface EvalSummary {
  total: number
  evaluated: number
  joinRate: number
  satisfyRate: number
  avgScore: number
}

export function getEvalSetting() {
  return request.get<EvalSetting>('/service-eval/setting')
}

export function saveEvalSetting(data: EvalSetting) {
  return request.put<boolean>('/service-eval/setting', data)
}

export function getEvalSummary() {
  return request.get<EvalSummary>('/service-eval/summary')
}
