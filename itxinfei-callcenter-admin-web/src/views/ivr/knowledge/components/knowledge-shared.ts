/**
 * 知识库各子组件共用展示口径：标签文案、阈值片段文案。
 * 纯函数，状态仍在各自页面/弹层内，避免同一份格式化逻辑在多个文件里重复定义。
 */
import {
  KB_SEARCH_MODE_LABELS,
  KB_SOURCE_LABELS,
  KB_TRIGGER_TYPE_LABELS,
  type KnowledgeRow
} from '@/apis/knowledge'

/** 来源：0 系统 / 1 MaxKB / 99 自定义，未知值原样带前缀回显 */
export function sourceLabel(source?: number | string) {
  if (source === undefined || source === '') return '—'
  return KB_SOURCE_LABELS[Number(source)] ?? `来源 ${source}`
}

/** 触发通道：拦截器门控 / 模型工具调用 */
export function triggerLabel(value?: string) {
  if (!value) return '—'
  return KB_TRIGGER_TYPE_LABELS[value] ?? value
}

/** 检索方式：向量 / 关键词 / 混合 */
export function searchModeLabel(value?: string) {
  if (!value) return '—'
  return KB_SEARCH_MODE_LABELS[value] ?? value
}

/** 列表「阈值 / 片段」列：相似度保留两位，片段数缺省给短横 */
export function thresholdText(row: KnowledgeRow) {
  const similarity = row.similarity === undefined || row.similarity === null ? '—' : Number(row.similarity).toFixed(2)
  const top = row.topNumber ?? '—'
  return `${similarity} / ${top}`
}
