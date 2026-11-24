import { systemRequest } from '@/utils/request'
import type { Id } from './types'

export interface SystemOrg {
  id?: Id
  parentId?: Id
  code: string
  name: string
  ancestorId?: string
  icon?: string
  sort?: number
  headName?: string
  headPhone?: string
  headEmail?: string
  contactName?: string
  contactPhone?: string
  contactEmail?: string
  address?: string
  type?: number
  remark?: string
  hasChildren?: boolean
  children?: SystemOrg[]
}

export function listTopOrg(params?: Record<string, unknown>) {
  return systemRequest.get<SystemOrg[]>('/core/org/listLazy', params)
}

export function listChildOrg(parentId: Id) {
  return systemRequest.get<SystemOrg[]>('/core/org/listLazyByParent', { parentId_eq: parentId })
}

export function addOrg(data: SystemOrg) {
  return systemRequest.post<Id>('/core/org/add', data)
}

export function updateOrg(data: SystemOrg) {
  return systemRequest.put<boolean>('/core/org/update', data)
}

export function deleteOrgs(ids: string) {
  return systemRequest.delete<boolean>('/core/org/delete', { ids })
}
