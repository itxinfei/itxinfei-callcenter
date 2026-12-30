<script setup lang="ts">
import type { QualityInspect } from '@/apis/quality'
import MobileCardList from '@/components/MobileCardList.vue'
import { formatShortTime, levelLabel, sourceLabel } from './quality-shared'

defineProps<{
  items: QualityInspect[]
  loading: boolean
  emptyDescription: string
}>()

const emit = defineEmits<{
  edit: [row: QualityInspect]
  appeal: [row: QualityInspect]
  remove: [row: QualityInspect]
}>()
</script>

<template>
  <MobileCardList :items="items" :loading="loading" :empty-description="emptyDescription">
    <template #item="{ item }">
      <div class="xf-mcard__head">
        <div class="xf-mcard__title">通话 {{ item.callId }}</div>
        <div class="xf-mcard__sub">
          {{ item.phone || '未知号码' }} · 分机 {{ item.extension || '—' }}
        </div>
      </div>
      <div class="xf-mcard__rows">
        <div class="xf-mcard__row"><span>总分 / 等级</span><b>{{ item.totalScore }} · {{ levelLabel(item.level) }}</b></div>
        <div class="xf-mcard__row"><span>来源</span><b>{{ sourceLabel(item.source) }}</b></div>
        <div class="xf-mcard__row"><span>通话时间</span><b>{{ formatShortTime(item.callTime) }}</b></div>
        <div class="xf-mcard__row"><span>质检人</span><b>{{ item.inspector || '—' }}</b></div>
        <div class="xf-mcard__row"><span>质检时间</span><b>{{ formatShortTime(item.createTime) }}</b></div>
      </div>
      <div class="xf-mcard__actions">
        <a @click="emit('edit', item)">编辑</a>
        <el-dropdown trigger="click" placement="top-end">
          <a @click.prevent>更多</a>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item key="appeal" @click="emit('appeal', item)">申诉</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <a class="danger-link" @click="emit('remove', item)">删除</a>
      </div>
    </template>
  </MobileCardList>
</template>

<style scoped lang="less">
@import './quality-list.less';
</style>
