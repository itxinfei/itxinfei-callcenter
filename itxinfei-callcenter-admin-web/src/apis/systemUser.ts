import { Request, systemRequest } from '@/utils/request'
import type { Id, Pg } from './types'

/** 用户服务独立前缀：/itxinfei-callcenter-user/core/user/* */
const userRequest = new Request({ baseURL: '/api/itxinfei-callcenter-user' })

export interface SystemUser {
  id?: Id
  loginId: string
  nickName?: string
  userName?: string
  sex?: string
  telephone?: string
  email?: string
  orgId?: Id
  postId?: Id
  userType?: number | string
  activationStatus?: boolean
  roleIds?: string
  orgName?: string
  postName?: string
  roleName?: string
  onLine?: number
  loginCount?: number
  lastLoginTime?: string
  createTime?: string
}

export interface SystemUserQuery {
  pageNum?: number
  pageSize?: number
  loginId?: string
  nickName?: string
  userName?: string
  telephone?: string
  orgId?: Id
}

export function pageUsers(params: SystemUserQuery) {
  return userRequest.get<Pg<SystemUser>>('/core/user/list', params as Record<string, unknown>)
}

export function createUser(data: SystemUser) {
  return userRequest.post<boolean>('/core/user/add', data)
}

export function updateUser(data: SystemUser) {
  return userRequest.put<boolean>('/core/user/update', data)
}

export function deleteUsers(ids: string) {
  return userRequest.delete<boolean>('/core/user/delete', { ids })
}

export function enableUser(id: Id, status: boolean) {
  return userRequest.post<boolean>(`/core/user/enable/${id}`, { status })
}

export function resetUserPassword(ids: Id[]) {
  return userRequest.put<boolean>('/core/user/resetPassword', { ids })
}

export function getUserRoleIds(userId: Id) {
  return userRequest.get<Id[]>('/core/user/userRole', { userId })
}

export function setUserRoles(userIds: Id[], roleIds: Id[]) {
  return userRequest.post<boolean>('/core/user/addRole', { userIds, roleIds })
}

/** 按角色查成员：roleIdEq=已在该角色，roleIdNe=尚未加入该角色 */
export function pageUsersByRole(params: SystemUserQuery & { roleIdEq?: Id; roleIdNe?: Id }) {
  return userRequest.get<Pg<SystemUser>>('/core/user/listByRole', params as Record<string, unknown>)
}

export function addRoleUsers(roleId: Id, userIds: Id[]) {
  return userRequest.post<boolean>('/core/user/addRoleUser', { roleId, userIds })
}

export function removeRoleUsers(roleId: Id, userIds: Id[]) {
  return userRequest.post<boolean>('/core/user/deleteRoleUser', { roleId, userIds })
}

export interface TreeOption {
  id: Id
  parentId?: Id
  name: string
  children?: TreeOption[]
  hasChildren?: boolean
}

export function getRoleTree() {
  return systemRequest.get<TreeOption[]>('/core/role/tree')
}

export function getOrgTree() {
  return systemRequest.get<TreeOption[]>('/core/org/tree')
}

/** 把底座树拍平成带缩进的下拉选项 */
export function flattenTree(nodes: TreeOption[] = [], depth = 0): Array<{ label: string; value: Id }> {
  const options: Array<{ label: string; value: Id }> = []
  for (const node of nodes) {
    options.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    if (node.children?.length) {
      options.push(...flattenTree(node.children, depth + 1))
    }
  }
  return options
}
