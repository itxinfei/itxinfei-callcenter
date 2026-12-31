<script setup lang="ts">
import { ref } from 'vue'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import { SEAT_STATUS_OPTIONS } from '@/apis/seat'
import { useViewport } from '@/composables/useViewport'

const props = defineProps<{
  query: {
    seatNo: string
    name: string
    status: number | undefined
    enabled: boolean | undefined
    pageNum: number
    pageSize: number
  }
}>()

const emit = defineEmits<{
  (e: 'update:query', query: typeof props.query): void
  (e: 'search'): void
  (e: 'reset'): void
  (e: 'create'): void
}>()

/* 手机端筛选默认收起，首屏优先露出列表 */
const filtersOpen = ref(false)
const { isMobile } = useViewport()

function update(patch: Partial<typeof props.query>) {
  emit('update:query', { ...props.query, ...patch })
}
</script>

<template>
  <div class="toolbar">
    <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
      <Filter />
      {{ filtersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || filtersOpen">
      <div class="xf-field">
        <span class="xf-field__label">工号</span>
        <el-input
          class="xf-w-130"
          :model-value="query.seatNo"
          clearable
          placeholder="全部"
          @update:model-value="(value: string) => update({ seatNo: value })"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">姓名</span>
        <el-input
          class="xf-w-130"
          :model-value="query.name"
          clearable
          placeholder="全部"
          @update:model-value="(value: string) => update({ name: value })"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">状态</span>
        <el-select
          class="xf-w-120"
          :model-value="query.status"
          clearable
          placeholder="全部"
          @update:model-value="(value: number | undefined) => update({ status: value })"
        >
          <el-option
            v-for="(opt, optIdx) in SEAT_STATUS_OPTIONS"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">启用</span>
        <el-select
          class="xf-w-110"
          :model-value="query.enabled"
          clearable
          placeholder="全部"
          @update:model-value="(value: boolean | undefined) => update({ enabled: value })"
        >
          <el-option
            v-for="(opt, optIdx) in [
              { label: '启用', value: true },
              { label: '停用', value: false }
            ]"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
    </template>
    <el-button v-if="!isMobile || filtersOpen" type="primary" @click="emit('search')">查询</el-button>
    <el-button v-if="!isMobile || filtersOpen" @click="emit('reset')">
      <Refresh />
      重置
    </el-button>
    <div class="toolbar__right">
      <el-button type="primary" @click="emit('create')">
        <Plus />
        新建坐席
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
  }
}
</style>
