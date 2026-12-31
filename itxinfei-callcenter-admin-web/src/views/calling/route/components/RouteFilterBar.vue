<script setup lang="ts">
import { ref } from 'vue'
import {
  Filter,
  Lightning,
  Plus,
  QuestionFilled,
  Refresh,
} from '@element-plus/icons-vue'
import { ROUTE_DIRECTION_OPTIONS, ROUTE_TARGET_OPTIONS } from '@/apis/route'
import type { RouteListQuery } from './route-shared'

defineProps<{ isMobile: boolean; query: RouteListQuery }>()

const emit = defineEmits<{
  (e: 'search'): void
  (e: 'reset'): void
  (e: 'openMatch'): void
  (e: 'openCreate'): void
}>()

/* 手机端筛选默认收起，首屏优先露出路由列表 */
const filtersOpen = ref(false)

const ENABLED_OPTIONS = [
  { label: '启用', value: true },
  { label: '停用', value: false },
]
</script>

<template>
  <div class="toolbar">
    <span v-if="!isMobile" class="xf-help">
      <el-tooltip
        content="路由号码支持正则（如 010.*、138[0-9]{8}），整个号码匹配才算命中；同一方向下按优先级从高到低取第一条，日程不在生效时段会跳过。坐席、技能组、放音的目标值填对应对象 ID，保存时会校验存在且已启用。"
      >
        <el-button link circle aria-label="路由说明">
          <QuestionFilled />
        </el-button>
      </el-tooltip>
    </span>
    <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
      <Filter />
      {{ filtersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || filtersOpen">
      <div class="xf-field">
        <span class="xf-field__label">路由名称</span>
        <el-input
          v-model="query.name"
          class="xf-w-170"
          clearable
          placeholder="全部"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">路由号码</span>
        <el-input
          v-model="query.routeNum"
          class="xf-w-170"
          clearable
          placeholder="全部"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">方向</span>
        <el-select
          v-model="query.type"
          class="xf-w-120"
          clearable
          placeholder="全部"
        >
          <el-option
            v-for="(opt, optIdx) in ROUTE_DIRECTION_OPTIONS"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">目标类型</span>
        <el-select
          v-model="query.routeType"
          class="xf-w-140"
          clearable
          placeholder="全部"
        >
          <el-option
            v-for="(opt, optIdx) in ROUTE_TARGET_OPTIONS"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">启用</span>
        <el-select
          v-model="query.enabled"
          class="xf-w-120"
          clearable
          placeholder="全部"
        >
          <el-option
            v-for="(opt, optIdx) in ENABLED_OPTIONS"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
    </template>
    <div class="toolbar__right">
      <el-button v-if="!isMobile || filtersOpen" type="primary" @click="emit('search')">查询</el-button>
      <el-button v-if="!isMobile || filtersOpen" @click="emit('reset')">
        <Refresh />
        重置
      </el-button>
      <el-button @click="emit('openMatch')">
        <Lightning />
        {{ isMobile ? '试算' : '匹配试算' }}
      </el-button>
      <el-button type="primary" @click="emit('openCreate')">
        <Plus />
        {{ isMobile ? '新建' : '新建路由' }}
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
@import './route-shared.less';
</style>
