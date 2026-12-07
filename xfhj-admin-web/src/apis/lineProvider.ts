import request from '@/utils/request'

/**
 * 线路供应商接入（LineProviderController）。
 * 默认干跑（dryRun=true），mock 供应商返回模拟结果；真实 SIP 线路需配置齐全。
 */

export interface ProviderCapability {
  provision?: boolean
  deprovision?: boolean
  test?: boolean
  listNumbers?: boolean
  reserveNumber?: boolean
  releaseNumber?: boolean
  usage?: boolean
}

export interface LineProviderDescriptor {
  code: string
  name: string
  description?: string
  testMode?: boolean
  implemented?: boolean
  capabilities?: ProviderCapability
}

export interface LineProviderCatalog {
  activeProvider: string
  testMode: boolean
  providers: LineProviderDescriptor[]
}

export interface LineProviderStatus {
  provider: string
  providerName?: string
  configured?: boolean
  healthy?: boolean
  message?: string
  checkedAt?: string
  latencyMs?: number
  details?: Record<string, unknown>
}

export interface LineProviderTestResult {
  provider: string
  mode: string
  success: boolean
  simulated?: boolean
  latencyMs?: number
  message?: string
  details?: Record<string, unknown>
}

export interface LineProvisionResult {
  provider: string
  success: boolean
  simulated?: boolean
  providerRef?: string
  endpoint?: string
  dids?: string[]
  message?: string
  details?: Record<string, unknown>
}

export interface LineNumberInfo {
  provider: string
  number: string
  providerRef?: string
  status?: string
  numberType?: string
  region?: string
  monthlyFeeFen?: number
  simulated?: boolean
  attributes?: Record<string, unknown>
}

export interface LineNumberResult {
  provider: string
  number?: string
  success?: boolean
  simulated?: boolean
  providerRef?: string
  message?: string
  details?: Record<string, unknown>
}

export interface LineUsageResult {
  provider: string
  success?: boolean
  simulated?: boolean
  totalCalls?: number
  connectedCalls?: number
  totalDurationSeconds?: number
  totalFeeFen?: number
  currency?: string
  message?: string
  details?: Record<string, unknown>
}

/** 测试模式：连接性 / 注册 / 呼叫 */
export const LINE_TEST_MODE_OPTIONS = [
  { label: '连接性', value: 'connectivity' },
  { label: '注册', value: 'registry' },
  { label: '呼叫', value: 'call' }
]

export function getLineProviderCatalog() {
  return request.get<LineProviderCatalog>('/line-provider/catalog')
}

export function getLineProviderStatus(provider?: string, trunkId?: number) {
  return request.get<LineProviderStatus>('/line-provider/status', {
    params: { provider, trunkId }
  })
}

export function testLineProvider(data: {
  provider?: string
  trunkId?: number
  phone?: string
  did?: string
  mode?: string
  dryRun?: boolean
}) {
  return request.post<LineProviderTestResult>('/line-provider/test', data)
}

export function provisionLine(data: {
  provider?: string
  trunkId?: number
  trunkName?: string
  lineNumber?: string
  connectType?: string
  host?: string
  port?: number
  authUsername?: string
  authPassword?: string
  dryRun?: boolean
}) {
  return request.post<LineProvisionResult>('/line-provider/provision', data)
}

export function deprovisionLine(data: {
  provider?: string
  trunkId?: number
  providerRef?: string
  dryRun?: boolean
}) {
  return request.post<LineProvisionResult>('/line-provider/deprovision', data)
}

export function listLineNumbers(provider?: string) {
  return request.get<LineNumberInfo[]>('/line-provider/numbers', {
    params: { provider }
  })
}

export function reserveLineNumber(data: {
  provider?: string
  number?: string
  region?: string
  numberType?: string
  dryRun?: boolean
}) {
  return request.post<LineNumberResult>('/line-provider/numbers/reserve', data)
}

export function releaseLineNumber(data: {
  provider?: string
  number?: string
  providerRef?: string
  dryRun?: boolean
}) {
  return request.post<LineNumberResult>('/line-provider/numbers/release', data)
}

export function queryLineUsage(data: {
  provider?: string
  trunkId?: number
  beginTime?: string
  endTime?: string
  dryRun?: boolean
}) {
  return request.post<LineUsageResult>('/line-provider/usage', data)
}
