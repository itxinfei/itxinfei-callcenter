<script setup lang="ts">
import MobileCardList from '@/components/MobileCardList.vue'
import { xfTagType } from '@/consts/status'
import type { AgentRow } from '@/apis/agent'

defineProps<{
  isMobile: boolean
  list: AgentRow[]
  loading: boolean
  emptyText: string
  openEdit: (row: AgentRow) => void
  openDetail: (row: AgentRow) => void
  confirmToggleStatus: (row: AgentRow) => void
  confirmRemove: (row: AgentRow) => void
}>()
</script>

<template>
      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ item.provider || '—' }}</div>
              </div>
              <el-tag :type="xfTagType(item.status ? 'green' : 'default')">
                {{ item.status ? '启用' : '停用' }}
              </el-tag>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>模型</label>
                <span>{{ item.model || '—' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>音色</label>
                <span>{{ item.voice || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a @click="openDetail(item)">配置</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="status" @click="confirmToggleStatus(item)">
                      {{ item.status ? '停用' : '启用' }}
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
      </template>
</template>

<style scoped lang="less">
@import './agent-shared.less';
</style>
