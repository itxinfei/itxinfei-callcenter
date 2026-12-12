import { Request } from '@/utils/request'
import type { Id } from './types'

/**
 * 日志服务独立前缀：/itxinfei-callcenter-log/monitor/setting/*
 * <br/>
 * 监控设置归属日志服务，与操作日志页共用前缀。
 */
const logRequest = new Request({ baseURL: '/api/itxinfei-callcenter-log' })

/** 可监控的服务（配置在 itxinfei-callcenter.log.monitor.restful.routes） */
export interface MonitorServer {
  name: string
  location: string
}

/** 接口树节点：name 是分组名或接口路径，children 为子级 */
export interface MonitorTreeNode {
  name: string
  children?: MonitorTreeNode[]
}

/** 接口监控设置，对应 tb_log_monitor_setting */
export interface MonitorSetup {
  id?: Id
  server: string
  /** 监控地址（接口路径） */
  path: string
  /** 所属分组 */
  tag?: string | null
  method: string
  /** 是否监控，字典 YN01：1 是 0 否 */
  isMonitor?: number | null
  /** response 正确 status，多个逗号分割 */
  code?: string | null
  /** JS 代码 */
  execJs?: string | null
}

/** 接口参数，对应 tb_log_monitor_param */
export interface MonitorParam {
  id?: Id
  server?: string
  path?: string
  method?: string
  /** 参数类型，字典 PARAM_TYPE：path/header/query/body */
  type: string
  name: string
  value?: string | null
}

export const MONITOR_METHOD_OPTIONS = ['GET', 'POST', 'PUT', 'DELETE', 'PATCH']

/**
 * 参数类型选项，与底座字典 PARAM_TYPE 一致。
 * <br/>
 * 后端 param 接口返回的 type 就是这四个小写值。
 */
export const MONITOR_PARAM_TYPES = [
  { label: '路径参数', value: 'path' },
  { label: '请求头', value: 'header' },
  { label: '查询参数', value: 'query' },
  { label: '请求体', value: 'body' }
]

export function listMonitorServers() {
  return logRequest.get<MonitorServer[]>('/monitor/setting/servers')
}

export function listMonitorTree() {
  return logRequest.get<MonitorTreeNode[]>('/monitor/setting/monitors')
}

export function getMonitorSetup(params: { server: string; tag?: string; path?: string; method?: string }) {
  return logRequest.get<MonitorSetup>('/monitor/setting/setup', params as Record<string, unknown>)
}

/**
 * 保存接口设置。
 * <br/>
 * 后端 SettingController.saveSetup 收的是对象绑定（query 参数），不是 JSON body。
 */
export function saveMonitorSetup(data: MonitorSetup) {
  // saveOrUpdate 按主键判断新增还是更新，id 必须一起带回去；空值不传，交给后端落 null
  const params = Object.fromEntries(
    Object.entries(data).filter(([, value]) => value !== undefined && value !== null)
  ) as Record<string, unknown>
  return logRequest.post<MonitorSetup>('/monitor/setting/save-setup', undefined, { params })
}

export function deleteMonitorSetup(id: Id) {
  return logRequest.delete<boolean>('/monitor/setting/delete-setup', { id })
}

export function listMonitorParams(params: { server: string; path: string; method: string }) {
  return logRequest.get<MonitorParam[]>('/monitor/setting/param', params as Record<string, unknown>)
}

/**
 * 保存接口参数。
 * <br/>
 * 后端把 server/path/method 放在请求头，参数集合放 body。
 */
export function saveMonitorParams(
  target: { server: string; path: string; method: string },
  params: MonitorParam[]
) {
  return logRequest.post<boolean>('/monitor/setting/save-param', params, {
    headers: { server: target.server, path: target.path, method: target.method }
  })
}
