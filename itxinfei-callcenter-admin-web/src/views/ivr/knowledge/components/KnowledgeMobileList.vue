<script setup lang="ts">
import MobileCardList from '@/components/MobileCardList.vue'
import type { Id } from '@/apis/types'
import type { KnowledgeRow } from '@/apis/knowledge'
import { searchModeLabel, sourceLabel, thresholdText, triggerLabel } from './knowledge-shared'

defineProps<{
  isMobile: boolean
  list: KnowledgeRow[]
  loading: boolean
  emptyText: string
  agentName: (agentId?: Id) => string
  openEdit: (row: KnowledgeRow) => void
  toggleEnabled: (row: KnowledgeRow, checked: boolean) => void
  openRetrieve: (row: KnowledgeRow) => void
  confirmRemove: (row: KnowledgeRow) => void
}>()
</script>

<template>
      <MobileCardList v-if="isMobile" :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ agentName(item.agentId) }} · {{ item.code || '无编码' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>触发 / 来源</span><b>{{ triggerLabel(item.triggerType) }} · {{ sourceLabel(item.source) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>检索方式</span><b>{{ searchModeLabel(item.searchMode) }} · {{ thresholdText(item) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>启用</span>
                <el-switch
                  :model-value="item.enabled"
 size="small"
                  @change="(checked: boolean) => toggleEnabled(item, checked)"
                />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="retrieve" @click="openRetrieve(item)">试搜</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
</template>

<style scoped lang="less">
@import './knowledge-shared.less';
</style>
