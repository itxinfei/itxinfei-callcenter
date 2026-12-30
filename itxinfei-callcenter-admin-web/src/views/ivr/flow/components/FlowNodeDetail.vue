<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import { xfTagType } from '@/consts/status'
import FlowNodeFields from './FlowNodeFields.vue'
import type { EditorNode, FieldSchema } from './flow-shared'

/* 右侧节点详情：名称/编码、下一节点或分支提示、动态字段、扩展参数 JSON */
withDefaults(
  defineProps<{
    selectedNode?: EditorNode
    currentTypeLabel: string
    isBranchNode: boolean
    currentFields: FieldSchema[]
    nextNodeOptions: Array<{ label: string; value: string }>
  }>(),
  { selectedNode: undefined }
)

const extensionJson = defineModel<string>('extensionJson', { required: true })

const emit = defineEmits<{
  blurExtension: []
}>()
</script>

<template>
              <div class="flow-editor__detail">
                <template v-if="selectedNode">
                  <div class="detail-head">
                    <div>
                      <div class="detail-title">{{ selectedNode.name || '未命名节点' }}</div>
                      <div class="detail-sub">{{ currentTypeLabel }} · {{ selectedNode.code }}</div>
                    </div>
                    <el-tag :type="xfTagType(selectedNode.type === 'start' ? 'blue' : 'green')">{{ selectedNode.type }}</el-tag>
                  </div>
                  <el-form label-position="top">
                    <el-row :gutter="12">
                      <el-col :span="12">
                        <el-form-item label="节点名称">
                          <el-input v-model="selectedNode.name" :maxlength="50" />
                        </el-form-item>
                      </el-col>
                      <el-col :span="12">
                        <el-form-item label="节点编码">
                          <el-input v-model="selectedNode.code" :maxlength="64" />
                        </el-form-item>
                      </el-col>
                    </el-row>
                    <el-form-item v-if="!isBranchNode" label="下一节点">
                      <el-select v-model="selectedNode.nextNode" filterable>
                        <el-option v-for="(opt, optIdx) in nextNodeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
                      </el-select>
                    </el-form-item>
                    <template v-else>
                      <el-form-item label="分支连线">
                        <div class="branch-hint">
                          条件、意图、转接等分支节点的下一节点写在下方参数 JSON 的 nextNode 字段里，目标节点编码必须在流程中存在，结束填 end。
                        </div>
                      </el-form-item>
                    </template>

                    <FlowNodeFields :fields="currentFields" :selected-node="selectedNode" />

                    <el-form-item label="扩展参数（JSON）">
                      <el-input
                        type="textarea"
                        v-model="extensionJson"
                        :rows="6"
                        placeholder='{"playMusic":true}'
                        @blur="emit('blurExtension')"
                      />
                      <div class="field-hint">保留画布坐标、分支条件、HTTP headers 等未在上方表单展示的字段。</div>
                    </el-form-item>
                  </el-form>
                </template>
                <EmptyState v-else description="从左侧选择一个节点开始编辑" />
              </div>
</template>

<style scoped lang="less">
@import './flow-shared.less';

.flow-editor__detail {
  flex: 1;
  min-width: 0;
  padding: 0 var(--xf-gap-2xs);
  max-height: 620px;
  overflow-y: auto;
}

.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--xf-gap-md);
}

.detail-title {
  font-size: var(--xf-font-md);
  font-weight: 600;
}

.detail-sub {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}
</style>
