<script setup lang="ts">
import { ArrowDown, ArrowUp, Delete, Plus } from '@element-plus/icons-vue'
import EmptyState from '@/components/EmptyState.vue'
import type { EditorNode } from './flow-shared'

/* 左侧节点顺序面板：只负责展示与派发动作，数据与行为都在父级 */
defineProps<{
  nodes: EditorNode[]
  selectedIndex: number
  nodeTypes: Array<{ value: string; label: string }>
  missingStart: boolean
}>()

const emit = defineEmits<{
  addStart: []
  addNode: []
  select: [index: number]
  move: [index: number, offset: number]
  remove: [index: number]
}>()
</script>

<template>
              <div class="flow-editor__list">
                <div class="flow-editor__list-head">
                  <span>节点顺序</span>
                  <el-space>
                    <el-button v-if="missingStart" size="small" danger @click="emit('addStart')">补开始节点</el-button>
                    <el-button size="small" type="primary" @click="emit('addNode')">
                      <Plus />
                      加节点
                    </el-button>
                  </el-space>
                </div>
                <el-alert
                  v-if="missingStart"
                  type="warning"
                  show-icon
                  title="该历史流程缺少开始节点，运行期不会执行。请补一个开始节点并指向第一个业务节点。"
                  class="xf-mb-xs"
                />
                <div class="node-list">
                  <template v-for="(node, index) in nodes" :key="node.code">
                    <div
                      class="node-item"
                      :class="{ active: index === selectedIndex, start: node.type === 'start' }"
                      @click="emit('select', index)"
                    >
                      <div class="node-item__index">{{ index + 1 }}</div>
                      <div class="node-item__main">
                        <div class="node-item__name">{{ node.name || '未命名节点' }}</div>
                        <div class="node-item__meta">{{ nodeTypes.find((item) => item.value === node.type)?.label }} · {{ node.code }}</div>
                      </div>
                      <div class="node-item__ops" @click.stop>
                        <el-button link size="small" :disabled="index === 0" @click="emit('move', index, -1)">
                          <ArrowUp />
                        </el-button>
                        <el-button link size="small" :disabled="index === nodes.length - 1" @click="emit('move', index, 1)">
                          <ArrowDown />
                        </el-button>
                        <el-button link size="small" danger :disabled="node.type === 'start'" @click="emit('remove', index)">
                          <Delete />
                        </el-button>
                      </div>
                    </div>
                    <div v-if="index < nodes.length - 1" class="node-connector"></div>
                  </template>
                  <EmptyState v-if="!nodes.length" description="先添加开始节点" />
                </div>
              </div>
</template>

<style scoped lang="less">
.flow-editor__list {
  width: 320px;
  flex: none;
  border-right: 1px solid var(--xf-border);
  padding-right: var(--xf-gap-md);
}

.flow-editor__list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--xf-gap);
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.node-list {
  max-height: 560px;
  overflow-y: auto;
  padding-right: var(--xf-gap-2xs);
}

.node-item {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  padding: var(--xf-gap);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  cursor: pointer;
  background: var(--xf-surface);
  transition: border-color 0.2s, box-shadow 0.2s;
}

.node-item.active {
  border-color: var(--xf-primary);
  box-shadow: var(--xf-focus-ring);
}

.node-item.start {
  background: var(--xf-primary-tint);
}

.node-item__index {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--xf-bg);
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.node-item__main {
  flex: 1;
  min-width: 0;
}

.node-item__name {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.node-item__meta {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.node-item__ops {
  display: flex;
  gap: 0;
}

.node-connector {
  width: 1px;
  height: 16px;
  margin-left: var(--xf-gap-lg);
  background: var(--xf-border);
}

@media (max-width: 767px) {
  .flow-editor__list {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid var(--xf-border);
    padding-right: 0;
    padding-bottom: var(--xf-gap);
  }

  .node-list {
    max-height: 260px;
  }
}
</style>
