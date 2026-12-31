<script setup lang="ts">
import { computed } from 'vue'
import { Download, Filter, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import {
  CALL_STATE_OPTIONS,
  CALL_TYPE_OPTIONS,
  HANGUP_STATE_OPTIONS
} from '@/apis/cdr'

const props = defineProps<{
  isMobile: boolean
  filtersOpen: boolean
  phone: string
  type?: number
  state?: number
  hangupState?: number
  isTransfer?: boolean
  hasRepeat?: boolean
  range: [string, string]
  showMore: boolean
  exportPlain: boolean
  exporting: boolean
}>()

const emit = defineEmits<{
  'update:filtersOpen': [value: boolean]
  'update:phone': [value: string]
  'update:type': [value: number | undefined]
  'update:state': [value: number | undefined]
  'update:hangupState': [value: number | undefined]
  'update:isTransfer': [value: boolean | undefined]
  'update:hasRepeat': [value: boolean | undefined]
  'update:range': [value: [string, string]]
  'update:showMore': [value: boolean]
  'update:exportPlain': [value: boolean]
  search: []
  reset: []
  export: []
}>()

/* 手机端筛选默认收起，只留「筛选 / 查询」，避免首屏被表单占满 */
const filtersOpen = computed({
  get: () => props.filtersOpen,
  set: (value: boolean) => emit('update:filtersOpen', value)
})

const phone = computed({
  get: () => props.phone,
  set: (value: string) => emit('update:phone', value)
})

const type = computed({
  get: () => props.type,
  set: (value: number | undefined) => emit('update:type', value)
})

const state = computed({
  get: () => props.state,
  set: (value: number | undefined) => emit('update:state', value)
})

const hangupState = computed({
  get: () => props.hangupState,
  set: (value: number | undefined) => emit('update:hangupState', value)
})

const isTransfer = computed({
  get: () => props.isTransfer,
  set: (value: boolean | undefined) => emit('update:isTransfer', value)
})

const hasRepeat = computed({
  get: () => props.hasRepeat,
  set: (value: boolean | undefined) => emit('update:hasRepeat', value)
})

const range = computed({
  get: () => props.range,
  set: (value: [string, string]) => emit('update:range', value)
})

const showMore = computed({
  get: () => props.showMore,
  set: (value: boolean) => emit('update:showMore', value)
})

const exportPlain = computed({
  get: () => props.exportPlain,
  set: (value: boolean) => emit('update:exportPlain', value)
})

function doSearch() {
  emit('search')
}

function doReset() {
  emit('reset')
}

function doExport() {
  emit('export')
}
</script>

<template>
  <div class="toolbar">
    <span v-if="!isMobile" class="xf-help">
      <el-tooltip content="通话记录由 Asterisk 呼叫链路自动写入，这里只读查询。录音数字标识对应文件服务记录，路径标识为 Asterisk 本地录音路径。">
        <el-button link circle aria-label="通话记录说明">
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
        <span class="xf-field__label">号码</span>
        <el-input class="xf-w-150" v-model="phone" clearable placeholder="支持模糊" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">类型</span>
        <el-select
          class="xf-w-120"
          v-model="type"
          clearable
          placeholder="全部"
        >
          <el-option v-for="(opt, optIdx) in CALL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">时间</span>
        <el-date-picker
          v-model="range"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          :format="isMobile ? 'MM-DD HH:mm' : 'YYYY-MM-DD HH:mm'"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          class="xf-w-range"
          :clearable="false"
        />
      </div>
    </template>
    <el-button v-if="!isMobile || filtersOpen" type="primary" @click="doSearch">
      <Search />
      查询
    </el-button>
    <el-button v-if="!isMobile || filtersOpen" @click="doReset">
      <Refresh />
      重置
    </el-button>
    <el-button v-if="!isMobile || filtersOpen" link @click="showMore = !showMore">
      {{ showMore ? '收起筛选' : '更多筛选' }}
    </el-button>
    <div class="toolbar__actions">
      <el-checkbox v-permission="'cdr:phone:plain'" v-model:checked="exportPlain">
        完整号码
        <el-tooltip content="勾选后导出未脱敏的完整手机号，点击导出需二次确认；无「号码明文」权限时后端仍会按脱敏导出">
          <QuestionFilled />
        </el-tooltip>
      </el-checkbox>
      <el-button v-permission="'cdr:export'" :loading="exporting" :aria-label="isMobile ? '导出' : undefined" @click="doExport">
        <Download />
        <span v-if="!isMobile">导出</span>
      </el-button>
    </div>
  </div>

  <div v-if="showMore" class="toolbar toolbar--more">
    <div class="xf-field">
      <span class="xf-field__label">状态</span>
      <el-select
        class="xf-w-130"
        v-model="state"
        clearable
        placeholder="全部"
      >
        <el-option v-for="(opt, optIdx) in CALL_STATE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>
    <div class="xf-field">
      <span class="xf-field__label">挂断</span>
      <el-select
        class="xf-w-140"
        v-model="hangupState"
        clearable
        placeholder="全部"
      >
        <el-option v-for="(opt, optIdx) in HANGUP_STATE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>
    <div class="xf-field">
      <span class="xf-field__label">转人工</span>
      <el-select
        class="xf-w-120"
        v-model="isTransfer"
        clearable
        placeholder="全部"
      >
        <el-option
          v-for="(opt, optIdx) in [
            { label: '已转人工', value: true },
            { label: '未转人工', value: false }
          ]"
          :key="optIdx"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
    </div>
    <div class="xf-field">
      <span class="xf-field__label">话术重复</span>
      <el-select
        class="xf-w-120"
        v-model="hasRepeat"
        clearable
        placeholder="全部"
      >
        <el-option
          v-for="(opt, optIdx) in [
            { label: '有重复（念稿）', value: true },
            { label: '无重复', value: false }
          ]"
          :key="optIdx"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
    </div>
  </div>
</template>

<style scoped lang="less">
/* 桌面与筛选框同行；手机独占一行，避免「查询」挤在两个日期中间 */
.toolbar__actions {
  display: flex;
  gap: var(--xf-gap-xs);
}

.toolbar__right {
  display: inline-flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}
</style>
