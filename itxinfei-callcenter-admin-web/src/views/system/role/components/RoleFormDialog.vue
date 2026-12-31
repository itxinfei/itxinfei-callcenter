<script setup lang="ts">
import { computed } from 'vue'
import type { Id } from '@/apis/types'

/** 新建 / 编辑角色弹层：表单字段与校验提示，保存动作仍由父页执行 */
const props = defineProps<{
  open: boolean
  editingId: Id | null
  formLoading: boolean
  form: {
    name: string
    alias: string
    parentId: Id | undefined
    sort: number
    remark: string
  }
  parentOptions: Array<{ label: string; value: Id }>
  fieldHelp: (name: string) => string | undefined
  submit: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const formVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="formVisible" :title="editingId ? '编辑角色' : '新建角色'" width="640px">
    <el-form label-position="top">
      <el-form-item label="角色名称" required :error="fieldHelp('name')">
        <el-input v-model="form.name" placeholder="例如：坐席组长" :maxlength="50" />
      </el-form-item>
      <el-form-item label="角色别名">
        <el-input v-model="form.alias" placeholder="英文标识，用于代码鉴权，例如 team_leader" :maxlength="50" />
      </el-form-item>
      <el-form-item label="上级角色">
        <el-select v-model="form.parentId" clearable filterable placeholder="不选则为顶级角色">
          <el-option v-for="(opt, optIdx) in parentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="排序">
        <el-input-number class="xf-w-160" v-model="form.sort" :min="0" :max="9999" />
      </el-form-item>
      <el-form-item label="备注">
        <el-input type="textarea" v-model="form.remark" :rows="3" :maxlength="200" show-word-limit />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="formVisible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
