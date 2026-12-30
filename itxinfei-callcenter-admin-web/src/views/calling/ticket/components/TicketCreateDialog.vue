<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { createTicket } from '@/apis/ticket'
import { pageUsers } from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'created'): void
}>()

const { fail, reset: resetFieldErrors, help } = useFieldErrors()

const creating = ref(false)
const createForm = reactive({
  title: '',
  content: '',
  phone: '',
  category: '',
  priority: 2,
  assignee: undefined as number | undefined
})
const userOptions = ref<{ label: string; value: number }[]>([])

async function searchUsers(keyword: string) {
  try {
    const res = await pageUsers({ nickName: keyword || undefined, pageSize: 20 })
    userOptions.value = (res.data?.list ?? []).map((user) => ({
      label: user.nickName || user.loginId,
      value: Number(user.id)
    }))
  } catch {
    userOptions.value = []
  }
}

function resetForm() {
  createForm.title = ''
  createForm.content = ''
  createForm.phone = ''
  createForm.category = ''
  createForm.priority = 2
  createForm.assignee = undefined
}

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    resetForm()
    searchUsers('')
  }
)

async function submitCreate() {
  if (!createForm.title.trim()) return fail('title', '标题不能为空')
  resetFieldErrors()
  creating.value = true
  try {
    await createTicket({
      title: createForm.title.trim(),
      content: createForm.content,
      phone: createForm.phone.trim(),
      category: createForm.category.trim(),
      priority: createForm.priority,
      assignee: createForm.assignee,
      source: 2
    })
    message.success('工单已创建')
    emit('update:open', false)
    emit('created')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    creating.value = false
  }
}

const createVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="createVisible" title="新建工单" width="640px">
    <el-form label-position="top">
      <el-form-item label="标题" required :error="help('title')">
        <el-input v-model="createForm.title" placeholder="例如：客户要求补发发票" />
      </el-form-item>
      <el-form-item label="问题描述">
        <el-input type="textarea" v-model="createForm.content" :rows="3" placeholder="客户说了什么、承诺了什么" />
      </el-form-item>
      <el-form-item label="客户号码">
        <el-input v-model="createForm.phone" placeholder="可留空" />
      </el-form-item>
      <el-form-item label="分类">
        <el-input v-model="createForm.category" placeholder="例如：售后 / 账务" />
      </el-form-item>
      <el-form-item label="优先级">
        <el-radio-group v-model="createForm.priority">
          <el-radio :value="1">低（24 小时）</el-radio>
          <el-radio :value="2">中（8 小时）</el-radio>
          <el-radio :value="3">高（2 小时）</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="处理人（留空进待派）">
        <el-select
          v-model="createForm.assignee"
          filterable
          placeholder="输入姓名搜索"
          clearable
          :remote-method="searchUsers"
        >
          <el-option v-for="(opt, optIdx) in userOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" :loading="creating" @click="submitCreate">保存</el-button>
    </template>
  </el-dialog>
</template>
