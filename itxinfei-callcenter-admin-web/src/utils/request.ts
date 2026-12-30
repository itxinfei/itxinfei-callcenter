import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { buildAuthorization, clearToken, exitTenantScope, getToken, isTenantScope } from './auth'

/** 401 时：作用域令牌失效就恢复平台身份，普通令牌失效才退出登录 */
function handleUnauthorized() {
  if (isTenantScope()) {
    exitTenantScope()
    redirect('/dashboard')
    return
  }
  clearToken()
  redirect('/login')
}

/** hash 部署下 location.href='/login' 不带 # 会 404，这里按路由模式拼地址 */
function redirect(path: string) {
  if (import.meta.env.VITE_HASH_ROUTER === 'true') {
    const base = import.meta.env.BASE_URL || '/'
    window.location.assign(base + '#' + path)
    return
  }
  window.location.assign(path)
}

/**
 * 后端统一响应结构（itxinfei-callcenter R）。
 * itxinfei-callcenter 的成功码在 0/200 两种实现里都出现过，这里两者都视为成功，
 * 接入实际服务后按真实返回收敛即可。
 */
export interface ApiResult<T = unknown> {
  code: number
  msg?: string
  message?: string
  data: T
}

const SUCCESS_CODES = [0, 200]

/**
 * 业务失败错误。拦截器统一抛这个类型，调用方拿到的一定是 Error 实例，
 * 不用再各自去猜 reject 出来的裸对象长什么样。
 */
export class ApiError extends Error {
  code?: number
  status?: number

  constructor(message: string, options: { code?: number; status?: number } = {}) {
    super(message)
    this.name = 'ApiError'
    this.code = options.code
    this.status = options.status
  }
}

function pickMessage(body: unknown): string {
  if (body && typeof body === 'object') {
    const data = body as { msg?: unknown; message?: unknown }
    if (typeof data.msg === 'string' && data.msg) return data.msg
    if (typeof data.message === 'string' && data.message) return data.message
  }
  return ''
}

export class Request {
  instance: AxiosInstance

  constructor(config: AxiosRequestConfig = {}) {
    this.instance = axios.create({
      // 走 vite 代理，避免本地跨域；生产由 nginx 转发
      baseURL: '/api',
      timeout: 15000,
      ...config
    })

    this.instance.interceptors.request.use((config) => {
      const token = getToken()
      if (token && !config.headers.Authorization) {
        // DEC-18（2026-12-26）：前缀口径统一由 utils/auth 的 buildAuthorization 生成
        config.headers.Authorization = buildAuthorization(token)
      }
      return config
    })

    this.instance.interceptors.response.use(
      (response) => {
        // 下载类请求（responseType=blob）要保留 headers 解析文件名，原样返回整个响应
        if (response.config?.responseType === 'blob') {
          return response as unknown as typeof response
        }
        const body = response.data as ApiResult
        if (body && typeof body.code === 'number') {
          if (body.code === 401) {
            handleUnauthorized()
            return Promise.reject(new ApiError(pickMessage(body) || '登录已失效，请重新登录', { code: body.code }))
          }
          if (!SUCCESS_CODES.includes(body.code)) {
            return Promise.reject(new ApiError(pickMessage(body) || '请求失败', { code: body.code }))
          }
        }
        // 拦截器直接把业务体透出给调用方，axios 的类型声明需要绕开
        return body as unknown as typeof response
      },
      (error) => {
        const status = error?.response?.status as number | undefined
        const body = error?.response?.data
        if (status === 401) {
          handleUnauthorized()
          return Promise.reject(new ApiError(pickMessage(body) || '登录已失效，请重新登录', { status }))
        }
        if (error?.code === 'ECONNABORTED') {
          return Promise.reject(new ApiError('请求超时，请检查网络或后端服务', { status }))
        }
        const text = pickMessage(body) || (status ? `请求失败（HTTP ${status}）` : '网络异常，请确认后端服务已启动')
        return Promise.reject(new ApiError(text, { status }))
      }
    )
  }

  get<T = unknown>(url: string, params?: Record<string, unknown>) {
    return this.instance.get(url, { params }) as unknown as Promise<ApiResult<T>>
  }

  post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig) {
    return this.instance.post(url, data, config) as unknown as Promise<ApiResult<T>>
  }

  put<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig) {
    return this.instance.put(url, data, config) as unknown as Promise<ApiResult<T>>
  }

  delete<T = unknown>(url: string, params?: Record<string, unknown>) {
    return this.instance.delete(url, { params }) as unknown as Promise<ApiResult<T>>
  }

  /** 文件下载：返回原始响应，headers 里带 Content-Disposition 文件名 */
  download(url: string, params?: Record<string, unknown>) {
    return this.instance.get<Blob>(url, { params, responseType: 'blob' })
  }
}

export default new Request({ baseURL: '/api/itxinfei-callcenter-aster' })

/** 认证服务独立前缀：/itxinfei-callcenter-auth/auth/* */
export const authRequest = new Request({ baseURL: '/api/itxinfei-callcenter-auth' })

/** 资源服务：录音等文件地址是 /itxinfei-callcenter-resource/...，不能拼到 itxinfei-callcenter-aster 前缀下 */
export const resourceRequest = new Request({ baseURL: '/api' })

/** 系统服务：租户生命周期仍走底座 /core/tenant/*，不复制一套 */
export const systemRequest = new Request({ baseURL: '/api/itxinfei-callcenter-system' })
