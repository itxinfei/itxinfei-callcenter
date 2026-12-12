import { authRequest } from '@/utils/request'

export interface LoginParams {
  loginId: string
  passWord: string
  grantType?: string
  tenantCode?: string
}

export interface AuthInfo {
  accessToken: string
  tokenType: string
  refreshToken: string
  expiresIn: number
}

/**
 * 登录：POST /auth/login，对应 SmartCall AuthController。
 * 客户端识别码来自 tb_core_client，协议要求放在 itxinfei-callcenter-auth 头，
 * 值是 Basic + base64(clientCode:clientSecret)。
 * 生产环境必须用环境变量覆盖，默认值只用于本地联调。
 */
const CLIENT_CODE = import.meta.env.VITE_ITXINFEI_CALLCENTER_CLIENT_CODE || 'admin'
const CLIENT_SECRET = import.meta.env.VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET || 'SCewmm'
const CLIENT_AUTH = `Basic ${btoa(`${CLIENT_CODE}:${CLIENT_SECRET}`)}`

export function login(data: LoginParams) {
  return authRequest.post<AuthInfo>(
    '/auth/login',
    {
      grantType: 'password',
      ...data
    },
    { headers: { 'itxinfei-callcenter-auth': CLIENT_AUTH } }
  )
}

/** 退出：GET /auth/logout?userId= */
export function logout(userId: number) {
  return authRequest.get<boolean>('/auth/logout', { userId })
}

/** 图形验证码：GET /auth/captcha */
export function getCaptcha() {
  return authRequest.get<{ key: string; image: string }>('/auth/captcha')
}
