<script setup lang="ts">
/* 流程基础信息表单：字段全部直接改父级传入的 meta 响应式对象 */
defineProps<{
  meta: {
    routeCode: string
    routeName: string
    callingReg: string
    calledReg: string
    process: number
    type: number
    priority: number
    status: boolean
  }
}>()
</script>

<template>
    <el-form label-position="top" class="meta-form">
      <el-row :gutter="12">
        <el-col :xs="24" :md="6">
          <el-form-item label="路由编码" required>
            <el-input v-model="meta.routeCode" placeholder="字母/数字/_/-，2-30 位" :maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :md="8">
          <el-form-item label="路由名称" required>
            <el-input v-model="meta.routeName" placeholder="例如：售后咨询主流程" :maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :xs="12" :md="5">
          <el-form-item label="流程类型">
            <el-select v-model="meta.process">
              <el-option :value="1">呼入</el-option>
              <el-option :value="2">呼出</el-option>
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="12" :md="5">
          <el-form-item label="配置类型">
            <el-select v-model="meta.type">
              <el-option :value="1">主流程</el-option>
              <el-option :value="2">子流程</el-option>
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="8" :md="4">
          <el-form-item label="优先级">
            <el-input-number class="xf-w-full" v-model="meta.priority" :min="0" :max="10" />
          </el-form-item>
        </el-col>
        <el-col :xs="8" :md="5">
          <el-form-item label="状态">
            <el-switch v-model="meta.status" active-text="启用" inactive-text="停用" inline-prompt />
          </el-form-item>
        </el-col>
        <el-col :xs="8" :md="7">
          <el-form-item label="主叫正则">
            <el-input v-model="meta.callingReg" placeholder="最多 10 位，可空" :maxlength="10" />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :md="8">
          <el-form-item label="被叫正则">
            <el-input v-model="meta.calledReg" placeholder="最多 10 位，可空" :maxlength="10" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
</template>

<style scoped lang="less">
.meta-form {
  padding: var(--xf-gap) var(--xf-gap-md) 0;
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  margin-bottom: var(--xf-gap);
}
</style>
