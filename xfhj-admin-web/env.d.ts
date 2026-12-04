/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_PROXY_TARGET?: string
  /** 构建期装配开关：true 时由 vite 插件接管请求并注入站点标识 */
  readonly VITE_DEMO?: string
  /** 静态托管（无 SPA fallback）用 hash 路由 */
  readonly VITE_HASH_ROUTER?: string
  readonly VITE_BASE?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
