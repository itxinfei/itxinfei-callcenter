import { systemRequest } from '@/utils/request'
import type { Id } from './types'

/** 菜单/按钮/接口资源类型，与底座 FunctionTypeEnum 一致 */
export type FunctionType = 0 | 1 | 2

export interface MenuClient {
  id: Id
  name: string
  children?: Array<{ id: Id; name: string; clientId?: Id }>
  hasChildren?: boolean
}

export interface SystemFunction {
  id?: Id
  clientId?: Id
  functionName: string
  alias?: string
  code: string
  parentId?: Id
  ancestorId?: string
  route?: string | null
  url?: string | null
  functionType: FunctionType
  target?: string | null
  isHide?: boolean
  icon?: string | null
  sort?: number
  remark?: string | null
  hasChildren?: boolean
  children?: SystemFunction[]
}

/** 菜单树节点，与底座 /core/function/listMenuTree 返回结构一致 */
export interface MenuTreeNode {
  id: Id
  parentId?: Id | number
  functionName?: string
  code?: string
  route?: string | null
  url?: string | null
  functionType?: FunctionType
  isHide?: boolean
  sort?: number
  children?: MenuTreeNode[]
}

export interface RoleFunctions {
  roleId: Id
  functionIds: Array<string | number>
  topMenuIds: Array<string | number>
  isAutoSaveInterface?: boolean
}

export const FUNCTION_TYPE_OPTIONS = [
  { label: '菜单', value: 1 as FunctionType, color: 'blue' },
  { label: '按钮', value: 0 as FunctionType, color: 'green' },
  { label: '接口', value: 2 as FunctionType, color: 'orange' }
]

const MENU_PATH = '/core/function'

/** 当前登录用户可用的按钮/接口编码，用于前端按钮级权限 */
export function listButtonCodes() {
  return systemRequest.get<string[]>(`${MENU_PATH}/but/code`)
}

/** 当前登录用户已授权的菜单树（type=1），用于菜单可见性收敛 */
export function listMenuTree() {
  return systemRequest.get<MenuTreeNode[]>(`${MENU_PATH}/listMenuTree`)
}

/** 客户端与顶部菜单，listName 返回 client -> 顶部菜单 */
export function listMenuClients() {
  return systemRequest.get<MenuClient[]>('/core/menu/listName')
}

/** 按父级懒加载功能节点，parentId 不传时取根节点 */
export function listFunctions(clientId: Id, parentId?: Id) {
  return systemRequest.get<SystemFunction[]>(`${MENU_PATH}/listByParent/${clientId}`, parentId === undefined ? undefined : { parentId_eq: parentId })
}

export function addFunction(data: SystemFunction) {
  return systemRequest.post<Id>(`${MENU_PATH}/add`, data)
}

export function updateFunction(data: SystemFunction) {
  return systemRequest.put<boolean>(`${MENU_PATH}/update`, data)
}

export function deleteFunctions(ids: string) {
  return systemRequest.delete<boolean>(`${MENU_PATH}/delete`, { ids })
}

/** 菜单显示/隐藏。底座 @RequestSingleBody 要求请求体按参数名包一层 */
export function hideFunction(id: Id, hide: boolean) {
  return systemRequest.post<boolean>(`${MENU_PATH}/hide/${id}`, { hide })
}

/** 扫描后端 @Function 注解同步功能点 */
export function generateFunctions() {
  return systemRequest.post<boolean>(`${MENU_PATH}/generate`)
}

/** 角色已分配的功能 ID */
export function listRoleFunctions(roleId: Id) {
  return systemRequest.get<Array<string | number>>(`${MENU_PATH}/queryUrlIdByRole`, { roleIds: roleId })
}

export function listRoleTopMenus(roleId: Id) {
  return systemRequest.get<Array<string | number>>(`/core/role/topMenuId/${roleId}`)
}

export function saveRoleFunctions(data: RoleFunctions) {
  return systemRequest.post<boolean>('/core/role/addFunction', data)
}
