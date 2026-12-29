<script setup lang="ts">
import type { DictTypeNode } from '@/apis/systemDict'
import type { DictTypeForm } from './dictTypes'

/**
 * 字典类型新增 / 编辑弹层。
 * 只负责展示与把用户操作抛回父页：open 由父页持有，保存走 save 事件（父页 submitType）。
 */
defineProps<{
  open: boolean
  typeEditing: DictTypeNode | null
  typeForm: DictTypeForm
  typeParentOptions: Array<{ label: string; value: string }>
  typeDialogLoading: boolean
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
    :title="typeEditing ? '编辑字典类型' : '新建字典类型'"
    width="640px"
  >
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="类型名称" required>
            <el-input v-model="typeForm.dictTypeName" :maxlength="50" placeholder="例如：模型接入协议" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="类型编码" required>
            <el-input
              v-model="typeForm.dictTypeCode"
              :maxlength="50"
              :disabled="Boolean(typeEditing)"
              placeholder="例如：MODEL_PROTOCOL"
            />
            <p v-if="typeEditing" class="form-hint">编码创建后不可改：改编码会连带改写该类型下所有字典项</p>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="上级类型">
            <el-select v-model="typeForm.parentId" filterable>
              <el-option v-for="(opt, optIdx) in typeParentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="排序">
            <el-input-number v-model="typeForm.sortNum" class="xf-w-full" :min="0" :max="9999" />
          </el-form-item>
        </el-col>
        <el-col :span="6">
          <el-form-item label="树形结构">
            <el-switch v-model="typeForm.isTree" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="允许删除">
            <el-switch v-model="typeForm.delEnabled" />
            <p class="form-hint">关闭后本页与后端都会拒绝删除该类型</p>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="备注">
            <el-input v-model="typeForm.note" :maxlength="200" placeholder="这个类型给谁用、在哪用" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:open', false)">取消</el-button>
      <el-button type="primary" :loading="typeDialogLoading" @click="emit('save')">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './dict-shared.less';
</style>
