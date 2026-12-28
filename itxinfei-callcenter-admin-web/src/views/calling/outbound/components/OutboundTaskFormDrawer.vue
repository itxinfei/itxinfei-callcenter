<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  OUTBOUND_RECALL_OPTIONS,
  OUTBOUND_START_WAY_OPTIONS,
  PACING_OPTIONS,
  WEEK_OPTIONS,
  createOutboundTask,
  updateOutboundTask,
  type OutboundRouteOption,
  type OutboundTask,
  type OutboundTaskSave
} from '@/apis/outbound'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  /** null 表示新建；有值表示编辑该条任务 */
  editingId?: string | null
  /** 父页已拉取的任务详情，打开时灌进表单 */
  detail?: OutboundTask | null
  routes: OutboundRouteOption[]
  lineOptions: { label: string; value: string }[]
  isMobile: boolean
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  saved: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const formLoading = ref(false)
const timesText = ref('09:00-12:00,13:00-18:00')
const weekendTimesText = ref('')

const form = reactive({
  name: '',
  priorities: 1,
  restSeconds: 0,
  startWay: 1,
  startDate: '',
  weeks: [1, 2, 3, 4, 5] as number[],
  isWeekend: false,
  robotNum: 1,
  pacingEnabled: null as boolean | null,
  agentRouteId: '',
  lineId: '',
  isReCall: false,
  reCallStatus: [1001, 1002, 1017, 1018, 1021, 9999] as number[],
  reCallNum: 3,
  reCallMinutes: 5,
  isDuplicates: true
})

function resetForm() {
  Object.assign(form, {
    name: '',
    priorities: 1,
    restSeconds: 0,
    startWay: 1,
    startDate: '',
    weeks: [1, 2, 3, 4, 5],
    isWeekend: false,
    robotNum: 1,
    pacingEnabled: null as boolean | null,
    agentRouteId: '',
    lineId: '',
    isReCall: false,
    reCallStatus: [1001, 1002, 1017, 1018, 1021, 9999],
    reCallNum: 3,
    reCallMinutes: 5,
    isDuplicates: true
  })
  timesText.value = '09:00-12:00,13:00-18:00'
  weekendTimesText.value = ''
}

watch(
  () => props.open,
  (value) => {
    if (!value) return
    const detail = props.detail
    if (detail) {
      Object.assign(form, {
        name: detail.name ?? '',
        priorities: detail.priorities ?? 1,
        restSeconds: detail.restSeconds ?? 0,
        startWay: detail.startWay ?? 1,
        startDate: detail.startDate ?? '',
        weeks: detail.weeks ?? [1, 2, 3, 4, 5],
        isWeekend: detail.isWeekend === true,
        robotNum: detail.robotNum ?? 1,
        pacingEnabled: detail.pacingEnabled ?? null,
        agentRouteId: detail.agentRouteId ?? '',
        lineId: detail.lineId ?? '',
        isReCall: detail.isReCall === true,
        reCallStatus: detail.reCallStatus ?? [1001, 1002, 1017, 1018, 1021, 9999],
        reCallNum: detail.reCallNum ?? 3,
        reCallMinutes: detail.reCallMinutes ?? 5,
        isDuplicates: detail.isDuplicates === true
      })
      timesText.value = (detail.times ?? []).map(normalizeRange).join(',')
      weekendTimesText.value = (detail.weekendTimes ?? []).map(normalizeRange).join(',')
    } else {
      resetForm()
    }
    resetFieldErrors()
  }
)

function normalizeRange(text: string) {
  return text.trim().replace(/~/g, '-')
}

function splitTimes(text: string) {
  return text
    .split(/[,，;；\n]+/)
    .map((item) => normalizeRange(item))
    .filter(Boolean)
}

function buildPayload(): OutboundTaskSave | null {
  if (!form.name.trim()) {
    failField('name', '任务名称不能为空')
    return null
  }
  if (!form.agentRouteId) {
    failField('agentRouteId', '请选择呼出模板')
    return null
  }
  if (!form.lineId) {
    failField('lineId', '请选择外呼线路')
    return null
  }
  if (!form.weeks.length) {
    failField('weeks', '请选择拨打星期')
    return null
  }
  if (form.startWay === 2 && !form.startDate) {
    failField('startDate', '定时启动必须填写开始日期')
    return null
  }
  const times = splitTimes(timesText.value)
  if (!times.length) {
    failField('timesText', '拨打时间段不能为空，格式 HH:mm-HH:mm')
    return null
  }
  const weekendTimes = form.isWeekend ? splitTimes(weekendTimesText.value) : []
  if (form.isWeekend && !weekendTimes.length) {
    failField('weekendTimesText', '已开启周末单独设置，请填写周末时间段')
    return null
  }
  if (form.isWeekend && !form.weeks.some((day) => day === 6 || day === 7)) {
    failField('weeks', '已开启周末时段，但拨打星期里没有勾选周六或周日，周末不会外呼')
    return null
  }
  if (form.isReCall && !form.reCallStatus.length) {
    failField('reCallStatus', '开启重呼后必须选择触发重呼的结果')
    return null
  }

  return {
    id: props.editingId ?? undefined,
    name: form.name.trim(),
    priorities: form.priorities,
    restSeconds: form.restSeconds,
    startWay: form.startWay,
    startDate: form.startDate || undefined,
    times,
    weeks: form.weeks,
    isWeekend: form.isWeekend,
    weekendTimes,
    robotNum: form.robotNum,
    // 三态：null=跟随全局配置，true/false=任务级覆盖；undefined 等价于不传
    pacingEnabled: form.pacingEnabled ?? undefined,
    agentRouteId: form.agentRouteId,
    lineId: form.lineId,
    isReCall: form.isReCall,
    reCallStatus: form.isReCall ? form.reCallStatus : [],
    reCallNum: form.isReCall ? form.reCallNum : undefined,
    reCallMinutes: form.isReCall ? form.reCallMinutes : undefined,
    isDuplicates: form.isDuplicates
  }
}

async function submitForm() {
  const payload = buildPayload()
  if (!payload) return
  resetFieldErrors()
  formLoading.value = true
  try {
    if (props.editingId) {
      await updateOutboundTask(payload)
    } else {
      await createOutboundTask(payload)
    }
    message.success(props.editingId ? `已更新任务 ${form.name}` : `已新增任务 ${form.name}`)
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}
</script>

<template>
  <el-drawer
    v-model="visible"
    :title="editingId ? '编辑外呼任务' : '新建外呼任务'"
    :size="isMobile ? '100%' : 720"
    destroy-on-close
  >
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item
            label="任务名称"
            required
            :error="fieldHelp('name')"
          >
            <el-input v-model="form.name" :maxlength="100" placeholder="如 老客户回访" show-word-limit />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="优先级">
            <el-input-number class="xf-w-full" v-model="form.priorities" :min="1" :max="100" />
            <div class="form-hint">1 最高</div>
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="并发机器人">
            <el-input-number class="xf-w-full" v-model="form.robotNum" :min="1" :max="50" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="预测拨号">
            <el-select class="xf-w-full" v-model="form.pacingEnabled">
              <el-option v-for="(opt, optIdx) in PACING_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
            <div class="form-hint">按接通率动态调并发</div>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item
            label="呼出模板"
            required
            :error="fieldHelp('agentRouteId')"
          >
            <el-select v-model="form.agentRouteId" placeholder="选择启用中的呼出流程">
              <el-option v-for="(opt, optIdx) in routes.map((item) => ({ label: item.routeName, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item
            label="外呼线路"
            required
            :error="fieldHelp('lineId')"
          >
            <el-select v-model="form.lineId" placeholder="选择启用且支持呼出的线路">
              <el-option v-for="(opt, optIdx) in lineOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="启动方式">
            <el-radio-group v-model="form.startWay">
              <el-radio v-for="(opt, optIdx) in OUTBOUND_START_WAY_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item
            label="开始日期"
            :required="form.startWay === 2"
            :error="fieldHelp('startDate')"
          >
            <el-input v-model="form.startDate" type="date" :disabled="form.startWay !== 2" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="呼叫间隔（秒）">
            <el-input-number class="xf-w-full" v-model="form.restSeconds" :min="0" :max="3600" />
            <div class="form-hint">同一机器人两次呼叫之间的间隔</div>
          </el-form-item>
        </el-col>
      </el-row>

      <el-divider content-position="left">拨打时间</el-divider>
      <el-form-item
        label="工作日拨打时间段"
        required
        :error="fieldHelp('timesText')"
      >
        <el-input type="textarea" v-model="timesText" :rows="2" placeholder="09:00-12:00,13:00-18:00" />
        <div class="form-hint">每段换行或用逗号分隔，格式 HH:mm-HH:mm，不支持跨天</div>
      </el-form-item>
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item
            label="拨打星期"
            required
            :error="fieldHelp('weeks')"
          >
            <el-checkbox-group v-model="form.weeks">
              <el-checkbox v-for="(opt, optIdx) in WEEK_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
            </el-checkbox-group>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="周末单独设置">
            <el-switch v-model="form.isWeekend" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item
        v-if="form.isWeekend"
        label="周末拨打时间段"
        required
        :error="fieldHelp('weekendTimesText')"
      >
        <el-input type="textarea" v-model="weekendTimesText" :rows="2" placeholder="10:00-12:00,14:00-17:00" />
      </el-form-item>

      <el-divider content-position="left">失败重呼</el-divider>
      <el-row :gutter="16">
        <el-col :span="6">
          <el-form-item label="失败重呼">
            <el-switch v-model="form.isReCall" />
          </el-form-item>
        </el-col>
        <el-col :span="9">
          <el-form-item label="重呼次数">
            <el-input-number
              class="xf-w-full"
              v-model="form.reCallNum"
              :min="1"
              :max="10"
              :disabled="!form.isReCall"
            />
          </el-form-item>
        </el-col>
        <el-col :span="9">
          <el-form-item label="重呼间隔（分钟）">
            <el-input-number
              class="xf-w-full"
              v-model="form.reCallMinutes"
              :min="1"
              :max="1440"
              :disabled="!form.isReCall"
            />
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item
        v-if="form.isReCall"
        label="触发重呼的结果"
        required
        :error="fieldHelp('reCallStatus')"
      >
        <el-checkbox-group v-model="form.reCallStatus">
          <el-checkbox v-for="(opt, optIdx) in OUTBOUND_RECALL_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
        </el-checkbox-group>
      </el-form-item>

      <el-form-item label="号码自动去重">
        <el-switch v-model="form.isDuplicates" />
        <div class="form-hint">开启后重复号码会被跳过；关闭则允许同一号码多次导入</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <div class="xf-drawer-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
      </div>
    </template>
  </el-drawer>
</template>
