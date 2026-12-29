<script setup lang="ts">
import type { DictItem } from '@/apis/systemDict'
import type { DictItemForm } from './dictTypes'

/**
 * 字典项新增 / 编辑弹层。
 * 只负责展示与把用户操作抛回父页：open 由父页持有，保存走 save 事件（父页 submitItem）。
 */
defineProps<{
  open: boolean
  itemEditing: DictItem | null
  itemForm: DictItemForm
  localeOptions: Array<{ label: string; value: string }>
  currentCode: string
  itemDialogLoading: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'save'): void
}>()
</script>

<template>
  <el-dialog
    :model-value="open"
    @update:model-value="emit('update:open', $event)"
    :title="itemEditing ? '编辑字典项' : '新增字典项'"
    width="640px"
  >
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="字典编码" required>
            <el-input v-model="itemForm.code" :maxlength="64" :disabled="Boolean(itemEditing)" placeholder="例如：openai-chat" />
            <p class="form-hint">
              归属类型 {{ currentCode || '—' }}，同一类型下编码唯一
            </p>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="字典名称" required>
            <el-input v-model="itemForm.name" :maxlength="100" placeholder="下拉里显示的文字" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="语言">
            <el-select v-model="itemForm.locale">
              <el-option v-for="(opt, optIdx) in localeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="排序">
            <el-input-number v-model="itemForm.sortNum" class="xf-w-full" :min="0" :max="9999" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="状态">
            <el-switch v-model="itemForm.isStop" active-text="停用" inactive-text="启用" inline-prompt />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="备注">
            <el-input v-model="itemForm.note" :maxlength="200" placeholder="选填，说明这个值的用途或注意事项" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:open', false)">取消</el-button>
      <el-button type="primary" :loading="itemDialogLoading" @click="emit('save')">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './dict-shared.less';
</style>
