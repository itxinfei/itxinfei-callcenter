import request from '@/utils/request'
import type { Pg } from './types'

export type LongId = string | number

/** 平台租户详情 + 用量，字段与后端 PlatformTenantVO 对齐 */
export interface PlatformTenant {
  id?: LongId
  tenantCode: string
  tenantName: string
  domain?: string | null
  contactName?: string | null
  contactPhone?: string | null
  address?: string | null
  accountNumber?: number | null
  expireTime?: number | string | null
  enabled?: number | boolean | null
  createTime?: number | string | null
  seatCount?: number
  skillCount?: number
  didCount?: number
  trunkCount?: number
  platform?: boolean | null
  source?: string | null
}

export interface PlatformTenantQuery {
  tenantCode?: string
  tenantName?: string
  enabled?: number
  pageNum?: number
  pageSize?: number
}

export interface PlatformAudit {
  id?: LongId
  operatorId?: LongId
  operatorLogin?: string
  sourceTenant?: string
  targetTenant?: string
  action?: string
  reason?: string | null
  detail?: string | null
  tokenFingerprint?: string | null
  expireTime?: number | string | null
  createTime?: number | string | null
}

export interface PlatformAuditQuery {
  targetTenant?: string
  action?: string
  pageNum?: number
  pageSize?: number
}

export interface EnterTenantResult {
  accessToken: string
  tokenType: string
  expiresIn: number
  tenantCode: string
  operator: string
  reason: string
  expireTime: number | string
}

export function pageTenants(params: PlatformTenantQuery) {
  return request.get<Pg<PlatformTenant>>('/platform/tenant/page', params as Record<string, unknown>)
}

export function getTenant(tenantCode: string) {
  return request.get<PlatformTenant>(`/platform/tenant/${tenantCode}`)
}

export function changeTenantStatus(tenantCode: string, enabled: boolean, reason?: string) {
  return request.post<boolean>(
    `/platform/tenant/${tenantCode}/status`,
    undefined,
    { params: { enabled, reason } }
  )
}

export function updateTenantQuota(
  tenantCode: string,
  data: { accountNumber?: number; expireTime?: string; reason?: string }
) {
  return request.put<boolean>(`/platform/tenant/${tenantCode}/quota`, data)
}

export function enterTenant(tenantCode: string, data: { reason: string; minutes?: number }) {
  return request.post<EnterTenantResult>(`/platform/tenant/${tenantCode}/enter`, data)
}

export function pagePlatformAudits(params: PlatformAuditQuery) {
  return request.get<Pg<PlatformAudit>>('/platform/tenant/audit/page', params as Record<string, unknown>)
}

/** 顶栏租户标识；停用租户也可读取自身状态 */
export function getCurrentTenant() {
  return request.get<PlatformTenant>('/tenant/current')
}

export function getCurrentQuota() {
  return request.get<PlatformTenant>('/tenant/quota')
}
