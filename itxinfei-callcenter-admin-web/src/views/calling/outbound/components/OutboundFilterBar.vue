<script setup lang="ts">
import { computed, ref } from 'vue'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import { OUTBOUND_START_WAY_OPTIONS, OUTBOUND_STATUS_OPTIONS } from '@/apis/outbound'

const props = defineProps<{
  isMobile: boolean
  name: string
  startWay?: number
  status?: number
}>()

const emit = defineEmits<{
  'update:name': [value: string]
  'update:startWay': [value: number | undefined]
  'update:status': [value: number | undefined]
  search: []
  reset: []
  create: []
}>()

/* 手机端筛选默认收起，首屏优先露出任务列表 */
const filtersOpen = ref(false)

const name = computed({
  get: () => props.name,
  set: (value: string) => emit('update:name', value)
})

const startWay = computed({
  get: () => props.startWay,
  set: (value: number | undefined) => emit('update:startWay', value)
})

const status = computed({
  get: () => props.status,
  set: (value: number | undefined) => emit('update:status', value)
})
</script>

<template>
  <div class="toolbar">
    <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
      <Filter />
      {{ filtersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || filtersOpen">
      <div class="xf-field">
        <span class="xf-field__label">任务名称</span>
        <el-input class="xf-w-160" v-model="name" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">启动方式</span>
        <el-select class="xf-w-120" v-model="startWay" clearable placeholder="全部">
          <el-option v-for="(opt, optIdx) in OUTBOUND_START_WAY_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">状态</span>
        <el-select class="xf-w-120" v-model="status" clearable placeholder="全部">
          <el-option v-for="(opt, optIdx) in OUTBOUND_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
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
        新建外呼任务
      </el-button>
    </div>
  </div>
</template>
