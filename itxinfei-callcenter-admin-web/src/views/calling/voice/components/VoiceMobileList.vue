<script setup lang="ts">
import type { VoiceFile } from '@/apis/voice'
import MobileCardList from '@/components/MobileCardList.vue'
import { formatDuration, purposeLabel } from './voice-shared'

defineProps<{
  items: VoiceFile[]
  loading: boolean
  emptyDescription: string
}>()

const emit = defineEmits<{
  (e: 'edit', row: VoiceFile): void
  (e: 'toggle', row: VoiceFile, enabled: boolean): void
  (e: 'preview', row: VoiceFile): void
  (e: 'remove', row: VoiceFile): void
}>()
</script>

<template>
  <MobileCardList :items="items" :loading="loading" :empty-description="emptyDescription">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ purposeLabel(item.purpose) }} · {{ item.format ? item.format.toUpperCase() : '—' }}</div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
                active-text="启用"
                inactive-text="停用"
                size="small"
                inline-prompt
                @change="(checked: boolean) => emit('toggle', item, checked)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>时长</label>
                <span>{{ formatDuration(item.duration) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>文件ID</label>
                <span>{{ item.fileId || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="emit('edit', item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item v-if="item.fileId" key="preview" @click="emit('preview', item)">试听</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="emit('remove', item)">删除</a>
            </div>
          </template>
        </MobileCardList>
</template>

<style scoped lang="less">
@import './voice-shared.less';
</style>
