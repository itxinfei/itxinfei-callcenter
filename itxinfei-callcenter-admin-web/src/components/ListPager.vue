<script setup lang="ts">
import { useViewport } from '@/composables/useViewport'
import MobilePager from './MobilePager.vue'

/**
 * 列表分页统一出口：桌面用 el-pagination（含每页条数切换），移动端用 MobilePager。
 * 对外只暴露 change(current, pageSize)，页面无需关心当前是哪种形态。
 */
const props = withDefaults(
  defineProps<{
    pageNum: number
    pageSize: number
    total: number
    pageSizes?: number[]
  }>(),
  {
    pageNum: 1,
    pageSize: 20,
    total: 0,
    pageSizes: () => [10, 20, 50, 100]
  }
)

const emit = defineEmits<{
  (e: 'change', current: number, pageSize: number): void
}>()

const { isMobile } = useViewport()
</script>

<template>
  <!-- element-plus 2.x：layout 含 sizes 时必须同时监听 current-change 与 size-change，
       否则组件判定用法非法直接渲染空节点（也不报 Vue 错误，只给 EP 废弃告警） -->
  <el-pagination
    v-if="!isMobile"
    class="list-pager"
    :current-page="props.pageNum"
    :page-size="props.pageSize"
    :total="props.total"
    :page-sizes="props.pageSizes"
    layout="total, sizes, prev, pager, next"
    @current-change="(current: number) => emit('change', current, props.pageSize)"
    @size-change="(size: number) => emit('change', props.pageNum, size)"
  />
  <MobilePager
    v-else
    class="list-pager"
    :page-num="props.pageNum"
    :page-size="props.pageSize"
    :total="props.total"
    @change="(page: number) => emit('change', page, props.pageSize)"
  />
</template>
