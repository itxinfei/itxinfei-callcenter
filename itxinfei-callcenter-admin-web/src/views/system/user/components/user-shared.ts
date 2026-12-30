import dayjs from 'dayjs'
import type { Id } from '@/apis/types'
import type { SystemUser } from '@/apis/systemUser'

/** 用户列表查询条件（与接口 SystemUserQuery 同构，本地补分页默认值） */
export interface UserListQuery {
  loginId: string
  nickName: string
  userName: string
  telephone: string
  pageNum: number
  pageSize: number
}

/** 内置超管角色的主键（后端 RoleConstant.ROOT_ID），系统放行权限靠它识别 */
export const SUPER_ADMIN_ROLE_ID = '1'

/**
 * 内置超级管理员或当前登录账号不允许删除，避免把自己或系统管理员删掉。
 * <br/>
 * 只看角色不看登录名：登录名允许改，身份不会跟着变。
 */
export function deleteBlockedReason(record: SystemUser, currentLoginId: string) {
  if (record.loginId === currentLoginId) return '不能删除当前登录账号'
  const roleIds = String(record.roleIds ?? '')
    .split(/[|,\s，、]+/)
    .map((item) => item.trim())
    .filter(Boolean)
  if (roleIds.includes(SUPER_ADMIN_ROLE_ID)) return '超级管理员账号不可删除'
  return ''
}

export function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}
