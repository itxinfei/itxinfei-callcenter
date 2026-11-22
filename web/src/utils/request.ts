import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { getToken, clearToken } from './auth'

/**
 * 后端统一响应结构（jpower R）。
 * jpower 的成功码在 0/200 两种实现里都出现过，这里两者都视为成功，
 * 接入实际服务后按真实返回收敛即可。
 */
export interface ApiResult<T = unknown> {
  code: number
  msg?: string
  message?: string
  data: T
}

const SUCCESS_CODES = [0, 200]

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
      if (token) {
        config.headers.Authorization = `Bearer ${token}`
      }
      return config
    })

    this.instance.interceptors.response.use(
      (response) => {
        const body = response.data as ApiResult
        if (body && typeof body.code === 'number') {
          if (body.code === 401) {
            clearToken()
            window.location.href = '/login'
            return Promise.reject(body)
          }
          if (!SUCCESS_CODES.includes(body.code)) {
            return Promise.reject(body)
          }
        }
        // 拦截器直接把业务体透出给调用方，axios 的类型声明需要绕开
        return body as unknown as typeof response
      },
      (error) => {
        const status = error?.response?.status
        if (status === 401) {
          clearToken()
          window.location.href = '/login'
        }
        return Promise.reject(error)
      }
    )
  }

  get<T = unknown>(url: string, params?: Record<string, unknown>) {
    return this.instance.get(url, { params }) as unknown as Promise<ApiResult<T>>
  }

  post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig) {
    return this.instance.post(url, data, config) as unknown as Promise<ApiResult<T>>
  }

  put<T = unknown>(url: string, data?: unknown) {
    return this.instance.put(url, data) as unknown as Promise<ApiResult<T>>
  }

  delete<T = unknown>(url: string, params?: Record<string, unknown>) {
    return this.instance.delete(url, { params }) as unknown as Promise<ApiResult<T>>
  }
}

export default new Request()
