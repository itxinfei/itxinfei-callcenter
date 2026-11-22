/**
 * 前后端共用的分页与查询类型。
 * jpower 分页结构固定为 Pg { total, list }，页码参数为 pageNum / pageSize。
 * 单独放一个文件，避免各业务 api 互相 import 类型造成耦合。
 */
export interface Pg<T> {
  total: number
  list: T[]
}

export interface PageQuery {
  pageNum?: number
  pageSize?: number
}
