<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import dayjs from 'dayjs'
import { createQualitySample } from '@/apis/quality'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'created'): void
}>()

const { fail, reset: resetFieldErrors, help } = useFieldErrors()

const formLoading = ref(false)
const form = reactive({
  name: '',
  ratio: 10,
  range: [] as string[],
  remark: ''
})

/** 每次打开都从默认值重来（时间范围取近 7 天） */
function resetForm() {
  resetFieldErrors()
  form.name = ''
  form.ratio = 10
  // el-date-picker 配了 value-format，v-model 收的是字符串
  form.range = [
    dayjs().subtract(7, 'day').startOf('day').format('YYYY-MM-DD HH:mm:ss'),
    dayjs().endOf('day').format('YYYY-MM-DD HH:mm:ss')
  ]
  form.remark = ''
}

watch(
  () => props.open,
  (open) => {
    if (open) resetForm()
  }
)

function validateForm() {
  if (!form.name.trim()) return fail('name', '请填写任务名称')
  if (form.ratio < 1 || form.ratio > 100) return fail('ratio', '抽检比例需在 1-100 之间')
  if (!form.range.length || !form.range[0] || !form.range[1]) return fail('range', '请选择抽检通话的时间范围')
  if (dayjs(form.range[0]).isAfter(dayjs(form.range[1]))) return fail('range', '起始时间不能晚于结束时间')
  return false
}

async function submit() {
  if (validateForm()) return
  resetFieldErrors()
  formLoading.value = true
  try {
    await createQualitySample({
      name: form.name.trim(),
      ratio: Number(form.ratio),
      beginTime: dayjs(form.range[0]).format('YYYY-MM-DD HH:mm:ss'),
      endTime: dayjs(form.range[1]).format('YYYY-MM-DD HH:mm:ss'),
      remark: form.remark.trim()
    })
    message.success('抽检任务已创建，点「执行」开始抽样')
    emit('update:open', false)
    emit('created')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const formVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="formVisible" title="新建抽检任务" width="640px">
    <el-form label-position="top">
      <el-form-item label="任务名称" required :error="help('name')">
        <el-input v-model="form.name" :maxlength="64" placeholder="如 12 月第一周呼入抽检" />
      </el-form-item>
      <el-form-item label="抽检比例（%）" required :error="help('ratio')">
        <el-input-number v-model="form.ratio" :min="1" :max="100" :precision="0" class="xf-w-130" />
        <div class="form-hint">从该时间段已接通且未质检的通话里随机抽取，比例越大抽样越多。</div>
      </el-form-item>
      <el-form-item label="抽检通话时间范围" required :error="help('range')">
        <el-date-picker
          v-model="form.range"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          format="YYYY-MM-DD HH:mm:ss"
          class="xf-w-full"
          start-placeholder="起始时间"
          end-placeholder="结束时间"
        />
      </el-form-item>
      <el-form-item label="备注">
        <el-input type="textarea" v-model="form.remark" :rows="3" :maxlength="200" placeholder="抽检目的、重点关注项" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="formVisible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './quality-shared.less';
</style>
