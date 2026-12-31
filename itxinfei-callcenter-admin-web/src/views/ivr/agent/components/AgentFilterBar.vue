<script setup lang="ts">
import { ref } from 'vue'
import { Plus, Refresh } from '@element-plus/icons-vue'
import type { AgentQuery } from '@/apis/agent'

/* 手机端筛选默认收起，首屏优先露出智能体列表 */
defineProps<{
  isMobile: boolean
  query: AgentQuery
  providerOptions: Array<{ label: string; value: string }>
  search: () => void
  resetQuery: () => void
  openCreate: () => void
}>()

const filtersOpen = ref(false)
</script>

<template>
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">智能体</span>
            <el-input class="xf-w-180" v-model="query.name" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">厂商</span>
            <el-select class="xf-w-150"
 v-model="query.provider"
 clearable
 placeholder="全部"

            >
<el-option v-for="(opt, optIdx) in providerOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-120"
 v-model="query.status"
 clearable
 placeholder="全部"

            >
<el-option v-for="(opt, optIdx) in [
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button v-if="!isMobile || filtersOpen" type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建智能体' }}
          </el-button>
        </div>
      </div>
</template>
