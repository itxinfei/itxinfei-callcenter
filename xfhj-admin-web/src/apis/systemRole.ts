import { systemRequest } from '@/utils/request'
import type { Id } from './types'

export interface SystemRole {
  id?: Id
  parentId?: Id
  alias?: string
  name: string
  ancestorId?: string
  isSysRole?: boolean | number
  remark?: string
  sort?: number
  tenantCode?: string
  tenantName?: string
  children?: SystemRole[]
  hasChildren?: boolean
}

export function listRoleTree(params?: Record<string, unknown>) {
  return systemRequest.get<SystemRole[]>('/core/role/listTree', params)
}

export function addRole(data: SystemRole) {
  return systemRequest.post<Id>('/core/role/add', data)
}

export function updateRole(data: SystemRole) {
  return systemRequest.put<Id>('/core/role/update', data)
}

export function deleteRoles(ids: string) {
  return systemRequest.delete<boolean>('/core/role/deleteStatus', { ids })
}
