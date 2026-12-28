<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { saveCustomerFromSeat } from '@/apis/customer'
import { getErrorMessage } from '@/utils/error'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{
  /** 弹屏上看到的脱敏号码，只用于展示 */
  maskedPhone?: string
  seatId?: number | string
  isMobile: boolean
}>()
const emit = defineEmits<{ saved: [seatId: number | string] }>()

const saving = ref(false)
const form = reactive({
  name: '',
  company: '',
  tags: '',
  level: 1,
  remark: ''
})

/** 打开时清空上一次的填写，与父页原 openCustomerForm 的复位保持一致 */
watch(
  () => visible.value,
  (open) => {
    if (!open) return
    form.name = ''
    form.company = ''
    form.tags = ''
    form.level = 1
    form.remark = ''
  }
)

async function submit() {
  const seatId = props.seatId
  if (seatId == null) return
  saving.value = true
  try {
    await saveCustomerFromSeat(seatId, {
      name: form.name.trim(),
      company: form.company.trim(),
      tags: form.tags.trim(),
      level: form.level,
      remark: form.remark.trim()
    })
    message.success('已建档，弹屏会显示客户姓名')
    visible.value = false
    emit('saved', seatId)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" title="就地建档" :width="isMobile ? '100%' : '640px'" >
    <el-form label-position="top">
      <el-form-item label="号码">
        <el-input :value="maskedPhone" disabled />
        <div class="form-hint">号码取自这通电话，全号由后端补齐</div>
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="form.name" placeholder="可留空" />
      </el-form-item>
      <el-form-item label="公司">
        <el-input v-model="form.company" placeholder="可留空" />
      </el-form-item>
      <el-form-item label="标签">
        <el-input v-model="form.tags" placeholder="逗号分隔，例如：老客户,催发票" />
      </el-form-item>
      <el-form-item label="等级">
        <el-radio-group v-model="form.level">
          <el-radio :value="1">普通</el-radio>
          <el-radio :value="2">重点</el-radio>
          <el-radio :value="3">VIP</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注">
        <el-input type="textarea" v-model="form.remark" :rows="2" placeholder="客户诉求、忌讳" />
      </el-form-item>
    </el-form>
  <template #footer>
          <el-button @click="visible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="submit">确定</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './workbench-dialog.less';
</style>
