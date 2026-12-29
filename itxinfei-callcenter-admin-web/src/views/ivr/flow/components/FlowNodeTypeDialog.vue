<script setup lang="ts">
/* 弹层统一 open + update:open；节点类型用 newNodeType 双向绑定 */
const open = defineModel<boolean>('open', { required: true })
const newNodeType = defineModel<string>('newNodeType', { required: true })

defineProps<{
  nodeTypes: Array<{ value: string; label: string }>
  confirmAddNode: () => void
}>()
</script>

<template>
    <el-dialog v-model="open" title="添加节点" width="480px" >
      <el-form label-position="top">
        <el-form-item label="节点类型">
          <el-select v-model="newNodeType">
            <el-option v-for="item in nodeTypes" :key="item.value" :value="item.value">{{ item.label }}</el-option>
          </el-select>
        </el-form-item>
        <div class="field-hint">添加后会追加到流程末尾；如果上一节点的下一节点是 end，会自动接到新节点。</div>
      </el-form>
    <template #footer>
          <el-button @click="open = false">取消</el-button>
          <el-button type="primary" @click="confirmAddNode">保存</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './flow-shared.less';
</style>
