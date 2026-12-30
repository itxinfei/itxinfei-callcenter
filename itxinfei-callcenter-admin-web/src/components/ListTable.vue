<script setup lang="ts" generic="T">
/**
 * 列配置驱动的表格：页面只声明「有哪些列」，渲染细节用同名插槽覆盖，没写插槽的列按原样输出字段值。
 *
 * 用法：
 *   <ListTable :columns="cols" :data="list" :loading="loading" row-key="id" size="small">
 *     <template #status="{ row }"><el-tag>{{ row.status }}</el-tag></template>
 *     <template #empty>…自定义空态…</template>
 *   </ListTable>
 */
interface ListTableColumn {
  /** 插槽名与取字段共用；写了同名插槽就以插槽为准 */
  key: string
  label: string
  width?: number | string
  align?: 'left' | 'center' | 'right'
  /** 文本超长省略并悬浮显示全文 */
  tooltip?: boolean
}

withDefaults(
  defineProps<{
    columns: ListTableColumn[]
    data: T[]
    loading?: boolean
    /** 传字段名，或传函数做复合行键（如 `${billDate}-${dimension}-${targetId}`） */
    rowKey?: string | ((row: Record<string, unknown>) => string)
    size?: 'small' | 'large' | 'default'
  }>(),
  {
    loading: false,
    rowKey: 'id',
    size: 'small'
  }
)
</script>

<template>
  <el-table :data="data" v-loading="loading" :row-key="rowKey" :size="size">
    <el-table-column
      v-for="col in columns"
      :key="col.key"
      :prop="col.key"
      :label="col.label"
      :width="col.width"
      :align="col.align"
      :show-overflow-tooltip="col.tooltip"
    >
      <template #default="{ row }">
        <slot :name="col.key" :row="row">{{ (row as Record<string, unknown>)[col.key] }}</slot>
      </template>
    </el-table-column>
    <template #empty>
      <slot name="empty"></slot>
    </template>
  </el-table>
</template>
