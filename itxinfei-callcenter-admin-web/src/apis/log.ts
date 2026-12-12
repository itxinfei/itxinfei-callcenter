import { Request } from '@/utils/request'
import type { Pg, Id } from './types'

/** 日志服务独立前缀：/itxinfei-callcenter-log/log/* */
const logRequest = new Request({ baseURL: '/api/itxinfei-callcenter-log' })

/** 业务类型，与底座字典 BUSINESS_TYPE 一致 */
export const BUSINESS_TYPE_OPTIONS = [
  { label: '其它', value: 'OTHER' },
  { label: '新增', value: 'INSERT' },
  { label: '修改', value: 'UPDATE' },
  { label: '删除', value: 'DELETE' },
  { label: '授权', value: 'GRANT' },
  { label: '导出', value: 'EXPORT' },
  { label: '导入', value: 'IMPORT' },
  { label: '强退', value: 'FORCE' },
  { label: '生成代码', value: 'GENCODE' },
  { label: '清空数据', value: 'CLEAN' },
  { label: '审核', value: 'REVIEW' }
]

export const BUSINESS_TYPE_LABELS: Record<string, string> = {
  OTHER: '其它',
  INSERT: '新增',
  UPDATE: '修改',
  DELETE: '删除',
  GRANT: '授权',
  EXPORT: '导出',
  IMPORT: '导入',
  FORCE: '强退',
  GENCODE: '生成代码',
  CLEAN: '清空数据',
  REVIEW: '审核'
}

export interface OperateLog {
  id: Id
  title?: string
  businessType?: string
  status?: number
  errorMsg?: string
  operName?: string
  operIp?: string
  serverName?: string
  clientCode?: string
  url?: string
  method?: string
  methodClass?: string
  methodName?: string
  param?: string
  returnContent?: string
  content?: string
  recordId?: string
  createTime?: string
}

export interface OperateLogQuery {
  pageNum?: number
  pageSize?: number
  title?: string
  businessType_eq?: string
  operName?: string
  createTime_dategt?: string
  createTime_datelt?: string
}

/** 操作日志分页，参数名带 _eq/_dategt 后缀是底座 Wrappers 的约定 */
export function pageOperateLogs(params: OperateLogQuery) {
  return logRequest.get<Pg<OperateLog>>('/log/operate/list', params as Record<string, unknown>)
}
