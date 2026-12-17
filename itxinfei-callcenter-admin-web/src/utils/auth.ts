const TOKEN_KEY = 'itxinfei-callcenter-token'
const USER_KEY = 'itxinfei-callcenter-user'
const PLATFORM_TOKEN_KEY = 'itxinfei-callcenter-platform-token'
const PLATFORM_USER_KEY = 'itxinfei-callcenter-platform-user'

/** 后端 JwtUtil 只认 Authorization 里这个前缀，axios 拦截器与 SSE 的 fetch 都必须复用 */
export const TOKEN_PREFIX = 'itxinfei-callcenter'

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) || ''
}

/** 统一的 Authorization 头；token 为空时返回空串，由调用方决定是否发起请求 */
export function getAuthorization(token: string = getToken()): string {
  return token ? `${TOKEN_PREFIX} ${token}` : ''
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
