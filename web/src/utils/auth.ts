const TOKEN_KEY = 'xfhj-token'
const USER_KEY = 'xfhj-user'

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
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
