<script setup lang="ts">
import { computed } from 'vue'
import { FUNCTION_TYPE_OPTIONS, type FunctionType } from '@/apis/systemMenu'
import type { Id } from '@/apis/types'

/** 新建 / 编辑功能节点抽屉：表单字段原样保留，开关与保存动作上抛父页 */
const props = defineProps<{
  open: boolean
  editingId: Id | null
  isMobile: boolean
  formLoading: boolean
  form: {
    parentId: Id | undefined
    functionName: string
    alias: string
    code: string
    functionType: FunctionType
    url: string
    route: string
    icon: string
    target: string
    sort: number
    isHide: boolean
    remark: string
  }
  parentOptions: Array<{ label: string; value: Id }>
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
    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑功能节点' : '新建功能节点'"
      :size="isMobile ? '100%' : 640"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="功能名称" required>
              <el-input v-model="form.functionName" placeholder="唯一标识或中文名称" :maxlength="80" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="别名">
              <el-input v-model="form.alias" placeholder="界面展示名，例如 租户管理" :maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="功能编码" required>
              <el-input v-model="form.code" placeholder="例如 SYSTEM_MENU，全局唯一" :maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="功能类型" required>
              <el-radio-group v-model="form.functionType"  >
<el-radio v-for="(opt, optIdx) in FUNCTION_TYPE_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-radio>
</el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="上级节点">
              <el-select
 v-model="form.parentId"
 clearable
 filterable
 placeholder="不选则为顶级节点"
                
              >
<el-option v-for="(opt, optIdx) in parentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="排序">
              <el-input-number class="xf-w-full" v-model="form.sort" :min="0" :max="9999" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="页面地址 / 接口 URL">
              <el-input v-model="form.url" placeholder="例如 /system/menu 或 /core/function/listTree" :maxlength="180" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="前端路由">
              <el-input v-model="form.route" placeholder="可选，例如 system/menu" :maxlength="120" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="打开方式">
              <el-select
 v-model="form.target"
                
              >
<el-option v-for="(opt, optIdx) in [
                  { label: '当前窗口', value: '_self' },
                  { label: '新窗口', value: '_blank' }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="图标">
              <el-input v-model="form.icon" placeholder="例如 carbon:settings" :maxlength="80" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="是否隐藏">
              <el-switch v-model="form.isHide" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input type="textarea" v-model="form.remark" :rows="2" :maxlength="200" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>
</template>
