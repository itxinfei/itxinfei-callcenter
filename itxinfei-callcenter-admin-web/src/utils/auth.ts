/**
 * Authorization 前缀：后端 JwtUtil 只认这个前缀，所有请求头统一由
 * {@link buildAuthorization} 生成，不要在调用点各自拼字符串。
 */
export const AUTHORIZATION_PREFIX = 'itxinfei-callcenter '

/** 由令牌生成 Authorization 头值；已带前缀的原样返回，避免拼出两段前缀 */
export function buildAuthorization(token: string): string {
  const raw = token.trim()
  if (!raw) return ''
  if (raw.startsWith(AUTHORIZATION_PREFIX)) return raw
  return `${AUTHORIZATION_PREFIX}${raw}`
}

const TOKEN_KEY = 'itxinfei-callcenter-token'
const USER_KEY = 'itxinfei-callcenter-user'
const PLATFORM_TOKEN_KEY = 'itxinfei-callcenter-platform-token'
const PLATFORM_USER_KEY = 'itxinfei-callcenter-platform-user'

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  localStorage.removeItem(PLATFORM_TOKEN_KEY)
  localStorage.removeItem(PLATFORM_USER_KEY)
}

export interface LoginUser {
  userId?: number
  userName?: string
  loginId?: string
  tenantCode?: string
}

export function getUser(): LoginUser | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as LoginUser
  } catch {
    return null
  }
}

export function setUser(user: LoginUser) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

/** 是否处于平台签发的短期租户作用域令牌下 */
export function isTenantScope(): boolean {
  return !!localStorage.getItem(PLATFORM_TOKEN_KEY)
}

/** 进入租户：保留平台原令牌，当前会话改用作用域令牌 */
export function enterTenantScope(token: string, tenantCode: string) {
  const platformToken = getToken()
  const platformUser = localStorage.getItem(USER_KEY)
  if (platformToken && !isTenantScope()) {
    localStorage.setItem(PLATFORM_TOKEN_KEY, platformToken)
    if (platformUser) localStorage.setItem(PLATFORM_USER_KEY, platformUser)
  }
  setToken(token)
  setUser({ ...(getUser() || {}), tenantCode })
}

/** 退出作用域令牌，恢复平台原登录态 */
export function exitTenantScope() {
  const platformToken = localStorage.getItem(PLATFORM_TOKEN_KEY)
  const platformUser = localStorage.getItem(PLATFORM_USER_KEY)
  if (platformToken) setToken(platformToken)
  if (platformUser) localStorage.setItem(USER_KEY, platformUser)
  localStorage.removeItem(PLATFORM_TOKEN_KEY)
  localStorage.removeItem(PLATFORM_USER_KEY)
}
