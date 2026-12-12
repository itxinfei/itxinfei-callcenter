import { ApiError } from './request'

/**
 * 统一把后端业务错误、HTTP 错误、前端异常转成可直接展示的文案。
 * request 拦截器已把业务失败封装成 ApiError，这里只做兜底和兼容。
 */
export function getErrorMessage(error: unknown, fallback = '请求失败，请稍后重试'): string {
  if (error instanceof ApiError) {
    return error.message || fallback
  }
  if (error instanceof Error) {
    return error.message || fallback
  }
  if (error && typeof error === 'object') {
    const body = error as { msg?: unknown; message?: unknown }
    if (typeof body.msg === 'string' && body.msg) return body.msg
    if (typeof body.message === 'string' && body.message) return body.message
  }
  return fallback
}
