const base = import.meta.env.BASE_URL || '/'

/** 统一拼接 public/brand 下的品牌资源，兼容部署在子路径的情况 */
export function brandAsset(path: string) {
  return `${base}brand/${path}`.replace(/\/+/g, '/')
}

export type ModuleIconName =
  | 'dashboard'
  | 'tenant'
  | 'seat'
  | 'skill'
  | 'trunk'
  | 'number'
  | 'did'
  | 'voice'
  | 'schedule'
  | 'route'
  | 'cdr'
  | 'outbound'
  | 'agent'
  | 'queue'
  | 'security'
  | 'settings'

/** variant=line 透明线稿；variant=tile 蓝色圆角底板 */
export function moduleIcon(name: ModuleIconName, variant: 'line' | 'tile' = 'line') {
  return brandAsset(`icons/${variant}/icon-${name}.png`)
}
