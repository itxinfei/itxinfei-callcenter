<script setup lang="ts">
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'
import { amdTag, type CdrRecord } from '@/apis/cdr'
import EmptyState from '@/components/EmptyState.vue'
import {
  callDuration,
  formatListTime,
  formatTime,
  hangupColor,
  hangupLabel,
  hasHangupExtra,
  isRepeated,
  outTypeLabel,
  showHangupTag,
  stateColor,
  stateLabel,
  typeLabel
} from './cdr-format'

defineProps<{
  list: CdrRecord[]
  loading: boolean
  emptyText: string
  loadError: boolean
  hasFilter: boolean
}>()

const emit = defineEmits<{
  detail: [row: CdrRecord]
  reload: []
  reset: []
}>()

/** 1200 以下内容区只剩 950 出头，十列固定宽塞不下，收掉「线路/挂断原因/转人工」三列 —— 它们详情里有 */
const { isMobile: isNarrowTable } = useViewport(1200)

function viewDetail(row: CdrRecord) {
  emit('detail', row)
}

function refreshList() {
  emit('reload')
}

function clearFilters() {
  emit('reset')
}
</script>

<template>
  <el-table :data="list" v-loading="loading" row-key="id" size="small">
    <el-table-column v-if="isNarrowTable" label="通话时间" width="110">
      <template #default="{ row }">
        <el-tooltip :content="formatTime(row.callTime)">{{ formatListTime(row.callTime) }}</el-tooltip>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="类型" width="80">
      <template #default="{ row }">
        <el-tag>{{ typeLabel(row.type) }}</el-tag>
        <el-tag v-if="row.outType" :type="xfTagType('blue')">{{ outTypeLabel(row.outType) }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" prop="phone" label="号码" width="150">
      <template #default="{ row }">
        {{ row.phone || '—' }}
        <el-tag v-if="isRepeated(row)" :type="xfTagType('volcano')">念稿×{{ row.repeatCount }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" prop="extension" label="坐席/分机" width="100">
      <template #default="{ row }">
        {{ row.extension || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="状态" width="96">
      <template #default="{ row }">
        <el-tag :type="xfTagType(stateColor(row.state))">{{ stateLabel(row.state) }}</el-tag>
        <div v-if="hasHangupExtra(row)" class="state-extra">
          <el-tag v-if="showHangupTag(row)" :type="xfTagType(hangupColor(row.hangupState))">
            {{ hangupLabel(row.hangupState) }}
          </el-tag>
          <el-tooltip v-if="row.hangupCause" :content="row.hangupCause">
            <span class="cause">{{ row.hangupCause }}</span>
          </el-tooltip>
          <el-tag v-if="amdTag(row.amdStatus)" :type="xfTagType(amdTag(row.amdStatus)!.color)">
            {{ amdTag(row.amdStatus)!.label }}
          </el-tag>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="通话时长" width="90" align="right">
      <template #default="{ row }">
        {{ callDuration(row) }}
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="80">
      <template #default="{ row }">
        <a @click="viewDetail(row)">详情</a>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="通话时间" width="116">
      <template #default="{ row }">
        <el-tooltip :content="formatTime(row.callTime)">{{ formatListTime(row.callTime) }}</el-tooltip>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="类型" width="140">
      <template #default="{ row }">
        <div class="type-cell">
          <el-tag>{{ typeLabel(row.type) }}</el-tag>
          <el-tag v-if="row.outType" :type="xfTagType('blue')">{{ outTypeLabel(row.outType) }}</el-tag>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="phone" label="号码" width="160">
      <template #default="{ row }">
        {{ row.phone || '—' }}
        <el-tag v-if="isRepeated(row)" :type="xfTagType('volcano')">念稿×{{ row.repeatCount }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="extension" label="坐席/分机" width="104">
      <template #default="{ row }">
        {{ row.extension || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="线路" width="140" show-overflow-tooltip>
      <template #default="{ row }">
        <span :class="{ muted: !row.channelLine }">{{ row.channelLine || '—' }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="状态" width="200">
      <template #default="{ row }">
        <el-tag :type="xfTagType(stateColor(row.state))">{{ stateLabel(row.state) }}</el-tag>
        <div v-if="hasHangupExtra(row)" class="state-extra">
          <el-tag v-if="showHangupTag(row)" :type="xfTagType(hangupColor(row.hangupState))">
            {{ hangupLabel(row.hangupState) }}
          </el-tag>
          <el-tooltip v-if="row.hangupCause" :content="row.hangupCause">
            <span class="cause">{{ row.hangupCause }}</span>
          </el-tooltip>
          <el-tag v-if="amdTag(row.amdStatus)" :type="xfTagType(amdTag(row.amdStatus)!.color)">
            {{ amdTag(row.amdStatus)!.label }}
          </el-tag>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="通话时长" width="92" align="right">
      <template #default="{ row }">
        {{ callDuration(row) }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="操作" width="88">
      <template #default="{ row }">
        <a @click="viewDetail(row)">详情</a>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="emptyText">
        <template #action>
          <el-button v-if="loadError" link @click="refreshList">重新加载</el-button>
          <el-button v-else-if="hasFilter" link @click="clearFilters">清空筛选</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>
</template>

<style scoped lang="less">
.state-extra {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);
}

/* 类型列两个标签横排，别上下叠成一坨 */
.type-cell {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: var(--xf-gap-xs);
}

/* 挂断原因只留一行：原来 190px 塞进 150px 列会折成三行，整行被撑到 97px */
.cause {
  display: inline-block;
  max-width: 88px;
  overflow: hidden;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}
</style>
