<script setup lang="ts">
import { ref } from 'vue'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import type { Id } from '@/apis/types'
import {
  KB_SOURCE_OPTIONS,
  KB_TRIGGER_TYPE_OPTIONS,
  type KnowledgeQuery
} from '@/apis/knowledge'

/* 手机端筛选默认收起，首屏优先露出知识库列表 */
defineProps<{
  isMobile: boolean
  query: KnowledgeQuery
  agentOptions: Array<{ label: string; value: Id }>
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
            <span class="xf-field__label">所属智能体</span>
            <el-select class="xf-w-130"
 v-model="query.agentId"
 clearable
 filterable
 placeholder="全部"

            >
<el-option v-for="(opt, optIdx) in agentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">知识库</span>
            <el-input class="xf-w-120" v-model="query.name" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">来源</span>
            <el-select class="xf-w-90"
 v-model="query.source"
 clearable
 placeholder="全部"

            >
<el-option v-for="(opt, optIdx) in KB_SOURCE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">触发通道</span>
            <el-select class="xf-w-100"
 v-model="query.triggerType"
 clearable
 placeholder="全部"

            >
<el-option v-for="(opt, optIdx) in KB_TRIGGER_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-90"
 v-model="query.enabled"
 clearable
 placeholder="全部"

            >
<el-option v-for="(opt, optIdx) in [
                { label: '已启用', value: true },
                { label: '已停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建库' }}
          </el-button>
        </div>
      </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}
</style>
