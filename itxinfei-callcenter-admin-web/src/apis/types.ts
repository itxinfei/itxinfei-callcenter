/**
 * 前后端共用的分页与查询类型。
 * itxinfei-callcenter 分页结构固定为 Pg { total, list }，页码参数为 pageNum / pageSize。
 * 单独放一个文件，避免各业务 api 互相 import 类型造成耦合。
 */
export interface Pg<T> {
  total: number
  list: T[]
}

/**
 * 主键类型。
 * 后端雪花 ID 一旦超过 2^53（19 位）会被 JS number 静默截断，
 * 之后拿这个 ID 去删除/修改就会命中错误的行，所以统一按字符串承载。
 * 后端 Long 字段接受 JSON 字符串入参，写回时不用转换。
 */
export type Id = string | number

export interface PageQuery {
  pageNum?: number
  pageSize?: number
}
