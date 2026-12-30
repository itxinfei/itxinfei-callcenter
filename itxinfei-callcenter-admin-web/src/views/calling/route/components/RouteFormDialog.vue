<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  ROUTE_DIRECTION_OPTIONS,
  ROUTE_TARGET_OPTIONS,
  ROUTE_TARGET_SELECT_TYPES,
  createRoute,
  updateRoute,
  type CallRoute,
} from '@/apis/route'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { RouteOptionSets } from './route-shared'

interface RouteFormProps extends RouteOptionSets {
  open: boolean
  record: CallRoute | null
}

const props = defineProps<RouteFormProps>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const {
  fail: failField,
  reset: resetFieldErrors,
  help: fieldHelp,
} = useFieldErrors()

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
const form = reactive<CallRoute>({
  name: '',
  routeNum: '',
  type: 1,
  level: 5,
  scheduleId: undefined,
  routeType: 4,
  routeValue: '',
  description: '',
  enabled: true,
})

const needSelectTarget = computed(() =>
  ROUTE_TARGET_SELECT_TYPES.includes(form.routeType ?? 4),
)

const targetValueOptions = computed(() => {
  switch (form.routeType) {
    case 1:
      return props.seats.map((item) => ({
        label: `${item.name}（${item.extension || '未绑定分机'}）`,
        value: String(item.id),
      }))
    case 4:
      return props.skills.map((item) => ({
        label: item.name,
        value: String(item.id),
      }))
    case 5:
      return props.voices.map((item) => ({
        label: item.name,
        value: String(item.id),
      }))
    case 2:
      return props.trunks.map((item) => ({
        label: `${item.name}（${item.endpoint}）`,
        value: item.endpoint ?? '',
      }))
    default:
      return []
  }
})

const targetPlaceholder = computed(() => {
  switch (form.routeType) {
    case 3:
      return 'SIP 地址，如 sip:1001@192.168.1.10'
    case 6:
      return 'IVR 流程编码'
    default:
      return '请选择'
  }
})

function onRouteTypeChange() {
  form.routeValue = ''
}

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    Object.assign(
      form,
      props.record
        ? {
            name: props.record.name,
            routeNum: props.record.routeNum,
            type: props.record.type ?? 1,
            level: props.record.level ?? 0,
            scheduleId: props.record.scheduleId,
            routeType: props.record.routeType ?? 4,
            routeValue: props.record.routeValue,
            description: props.record.description ?? '',
            enabled: props.record.enabled !== false,
          }
        : {
            name: '',
            routeNum: '',
            type: 1,
            level: 5,
            scheduleId: undefined,
            routeType: 4,
            routeValue: '',
            description: '',
            enabled: true,
          },
    )
  },
)

async function submit() {
  if (!form.name?.trim()) return failField('name', '路由名称不能为空')
  if (!form.routeNum?.trim()) return failField('routeNum', '路由号码不能为空')
  if (!form.routeValue?.trim())
    return failField('routeValue', '路由目标值不能为空')
  if (form.routeType === 2 && form.type !== 2) {
    return failField('type', '外呼线路只能用于呼出路由，请把方向改成呼出')
  }
  resetFieldErrors()

  formLoading.value = true
  try {
    // scheduleId 清空时必须显式发 null，否则 JSON 序列化会丢掉字段，后端无法区分“不限时间”和“没传”
    const payload = { ...form, scheduleId: form.scheduleId ?? null }
    if (editingId.value) {
      await updateRoute({ ...payload, id: editingId.value })
    } else {
      await createRoute(payload)
    }
    message.success(editingId.value ? '已更新' : '已新增')
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value),
})
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="editingId ? '编辑路由' : '新建路由'"
    width="640px"
  >
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="路由名称" required :error="fieldHelp('name')">
            <el-input v-model="form.name" placeholder="如 客服总机" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item
            label="路由号码（支持正则）"
            required
            :error="fieldHelp('routeNum')"
          >
            <el-input
              v-model="form.routeNum"
              placeholder="如 400.* 或 138[0-9]{8}"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="方向" :error="fieldHelp('type')">
            <el-select v-model="form.type">
              <el-option
                v-for="(opt, optIdx) in ROUTE_DIRECTION_OPTIONS"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="优先级">
            <el-input-number
              v-model="form.level"
              class="xf-w-full"
              :min="0"
              :max="10"
              :precision="0"
            />
            <div class="form-hint">0-10，越大越先匹配</div>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="生效日程">
            <el-select v-model="form.scheduleId" clearable placeholder="不限">
              <el-option
                v-for="(opt, optIdx) in props.schedules.map((item) => ({
                  label: item.name,
                  value: item.id,
                }))"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
            <div class="form-hint">为空表示不限时间</div>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="目标类型">
            <el-select v-model="form.routeType" @change="onRouteTypeChange">
              <el-option
                v-for="(opt, optIdx) in ROUTE_TARGET_OPTIONS"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item
            label="目标值"
            required
            :error="fieldHelp('routeValue')"
          >
            <el-select
              v-if="needSelectTarget"
              v-model="form.routeValue"
              filterable
              :placeholder="targetPlaceholder"
            >
              <el-option
                v-for="(opt, optIdx) in targetValueOptions"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
            <el-input
              v-else
              v-model="form.routeValue"
              :placeholder="targetPlaceholder"
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="描述">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="2"
              placeholder="用途说明，便于交接"
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="启用">
            <el-switch v-model="form.enabled" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit"
        >保存</el-button
      >
    </template>
  </el-dialog>
</template>
