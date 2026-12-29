<script setup lang="ts">
import MobileCardList from '@/components/MobileCardList.vue'
import { xfTagType } from '@/consts/status'
import { amdLabel, amdTag, type CdrRecord } from '@/apis/cdr'
import {
  callDuration,
  formatTime,
  hangupLabel,
  isRepeated,
  stateColor,
  stateLabel,
  typeLabel
} from './cdr-format'

defineProps<{
  items: CdrRecord[]
  loading: boolean
  emptyDescription: string
  loadError: boolean
  hasFilter: boolean
}>()

const emit = defineEmits<{
  detail: [row: CdrRecord]
  reload: []
  reset: []
}>()

function viewItemDetail(row: CdrRecord) {
  emit('detail', row)
}

function refreshItems() {
  emit('reload')
}

function clearItemFilters() {
  emit('reset')
}
</script>

<template>
  <MobileCardList :items="items" :loading="loading" :empty-description="emptyDescription">
    <template #empty-action>
      <el-button v-if="loadError" type="link" @click="refreshItems">重新加载</el-button>
      <el-button v-else-if="hasFilter" type="link" @click="clearItemFilters">清空筛选</el-button>
    </template>
    <template #item="{ item }">
      <div class="xf-mcard__head">
        <div>
          <div class="xf-mcard__title">{{ item.phone || '—' }}</div>
          <div class="xf-mcard__sub">{{ formatTime(item.callTime) }}</div>
        </div>
        <el-space direction="vertical" align="end" :size="4">
          <el-tag :type="xfTagType(stateColor(item.state))">{{ stateLabel(item.state) }}</el-tag>
          <el-tag>{{ typeLabel(item.type) }}</el-tag>
          <el-tag v-if="isRepeated(item)" :type="xfTagType('volcano')">念稿×{{ item.repeatCount }}</el-tag>
          <el-tag v-if="amdTag(item.amdStatus)" :type="xfTagType(amdTag(item.amdStatus)!.color)">
            {{ amdTag(item.amdStatus)!.label }}
          </el-tag>
        </el-space>
      </div>
      <div class="xf-mcard__rows">
        <div class="xf-mcard__row">
          <label>坐席/分机</label>
          <span>{{ item.extension || '—' }}</span>
        </div>
        <div class="xf-mcard__row">
          <label>时长</label>
          <span>{{ callDuration(item) }}</span>
        </div>
        <div class="xf-mcard__row">
          <label>线路</label>
          <span>{{ item.channelLine || '—' }}</span>
        </div>
        <div class="xf-mcard__row">
          <label>转人工</label>
          <span>{{ item.isTransfer ? '是' : '否' }}</span>
        </div>
        <div class="xf-mcard__row xf-mcard__row--full">
          <label>挂断</label>
          <span>{{ hangupLabel(item.hangupState) }}{{ item.hangupCause ? ' / ' + item.hangupCause : '' }}</span>
        </div>
        <div class="xf-mcard__row xf-mcard__row--full">
          <label>应答方</label>
          <span :class="{ 'cdr-amd-warn': amdTag(item.amdStatus) }">{{ amdLabel(item.amdStatus) }}</span>
        </div>
      </div>
      <div class="xf-mcard__actions">
        <a @click="viewItemDetail(item)">详情</a>
      </div>
    </template>
  </MobileCardList>
</template>

<style scoped lang="less">
.cdr-amd-warn {
  color: var(--xf-danger);
}
</style>
