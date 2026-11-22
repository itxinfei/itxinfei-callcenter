import request from '@/utils/request'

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

/** 登录：POST /auth/login，对应 SmartCall AuthController */
export function login(data: LoginParams) {
  return request.post<AuthInfo>('/auth/login', {
    grantType: 'password',
    ...data
  })
}

/** 退出：GET /auth/logout?userId= */
export function logout(userId: number) {
  return request.get<boolean>('/auth/logout', { userId })
}

/** 图形验证码：GET /auth/captcha */
export function getCaptcha() {
  return request.get<{ key: string; image: string }>('/auth/captcha')
}
