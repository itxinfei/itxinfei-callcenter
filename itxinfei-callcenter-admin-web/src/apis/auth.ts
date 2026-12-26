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
 *
 * DEC-01（2026-12-26）：不再写死默认密钥——SPA 产物本就不可保密，源码里留明文只会
 * 让人误以为它是"可公开的安全值"。两个变量一律由构建期注入（.env / CI secrets），
 * 缺失时登录直接给出明确报错，而不是拿默认值去请求。
 */
const CLIENT_CODE = import.meta.env.VITE_ITXINFEI_CALLCENTER_CLIENT_CODE || ''
const CLIENT_SECRET = import.meta.env.VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET || ''

export function login(data: LoginParams) {
  if (!CLIENT_CODE || !CLIENT_SECRET) {
    return Promise.reject(new Error(
      '登录凭据未配置：请设置 VITE_ITXINFEI_CALLCENTER_CLIENT_CODE / VITE_ITXINFEI_CALLCENTER_CLIENT_SECRET 后重新构建'
    ))
  }
  const clientAuth = `Basic ${btoa(`${CLIENT_CODE}:${CLIENT_SECRET}`)}`
  return authRequest.post<AuthInfo>(
    '/auth/login',
    {
      grantType: 'password',
      ...data
    },
    { headers: { 'itxinfei-callcenter-auth': clientAuth } }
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
