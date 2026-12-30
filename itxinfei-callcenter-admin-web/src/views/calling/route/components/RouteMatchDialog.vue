<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  matchRoute,
  ROUTE_DIRECTION_OPTIONS,
  type CallRoute,
} from '@/apis/route'
import EmptyState from '@/components/EmptyState.vue'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { Id } from '@/apis/types'
import {
  scheduleLabel,
  targetValueLabel,
  targetTypeLabel,
  type RouteOptionSets,
} from './route-shared'

interface MatchProps extends RouteOptionSets {
  open: boolean
}

const props = defineProps<MatchProps>()

const emit = defineEmits<{ (e: 'update:open', value: boolean): void }>()

const {
  fail: failField,
  reset: resetFieldErrors,
  help: fieldHelp,
} = useFieldErrors()

const matchLoading = ref(false)
const matchForm = reactive({ number: '', type: 1 })
const matchResult = ref<CallRoute | null>(null)
const matchDone = ref(false)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    matchForm.number = ''
    matchForm.type = 1
    matchResult.value = null
    matchDone.value = false
  },
)

async function runMatch() {
  if (!matchForm.number.trim()) return failField('number', '请输入号码')
  matchLoading.value = true
  try {
    const res = await matchRoute(matchForm.number.trim(), matchForm.type)
    matchResult.value = res.data ?? null
    matchDone.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    matchLoading.value = false
  }
}

function resultTargetType(value?: number) {
  return targetTypeLabel(value)
}

function resultTargetValue(record: CallRoute) {
  return targetValueLabel(record, props)
}

function resultSchedule(id?: Id | null) {
  return scheduleLabel(id, props.schedules)
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value),
})
</script>

<template>
  <el-dialog v-model="visible" title="匹配试算" width="640px">
    <el-form label-position="top">
      <el-row :gutter="12">
        <el-col :span="14">
          <el-form-item label="号码" :error="fieldHelp('number')">
            <el-input
              v-model="matchForm.number"
              placeholder="输入主叫或被叫号码"
              @keyup.enter="runMatch"
            />
          </el-form-item>
        </el-col>
        <el-col :span="10">
          <el-form-item label="方向">
            <el-select v-model="matchForm.type">
              <el-option
                v-for="(opt, optIdx) in ROUTE_DIRECTION_OPTIONS"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-button
        type="primary"
        :loading="matchLoading"
        class="xf-w-full"
        @click="runMatch"
      >
        开始匹配
      </el-button>

      <el-descriptions
        v-if="matchDone && matchResult"
        border
        size="small"
        :column="1"
        class="xf-mt-md"
      >
        <el-descriptions-item label="命中路由">{{
          matchResult.name
        }}</el-descriptions-item>
        <el-descriptions-item label="路由号码">{{
          matchResult.routeNum
        }}</el-descriptions-item>
        <el-descriptions-item label="目标">
          {{ resultTargetType(matchResult.routeType) }} /
          {{ resultTargetValue(matchResult) }}
        </el-descriptions-item>
        <el-descriptions-item label="日程">{{
          resultSchedule(matchResult.scheduleId)
        }}</el-descriptions-item>
      </el-descriptions>
      <EmptyState
        v-else-if="matchDone"
        compact
        description="没有命中任何生效中的路由"
        class="xf-mt-md"
      />
    </el-form>
  </el-dialog>
</template>
