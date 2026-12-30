<script setup lang="ts">
import type { EditorNode, FieldSchema } from './flow-shared'

/* 节点详情里的动态字段区：按节点类型的 schema 渲染输入控件，直接写回节点对象 */
defineProps<{
  fields: FieldSchema[]
  selectedNode: EditorNode
}>()
</script>

<template>
                    <template v-for="field in fields" :key="field.key">
                      <el-form-item :label="field.label">
                        <el-switch v-if="field.kind === 'switch'" v-model="selectedNode[field.key]" />
                        <el-input-number
                          class="xf-w-200"
                          v-else-if="field.kind === 'number'"
                          v-model="selectedNode[field.key]"
                        />
                        <el-select
                          v-else-if="field.kind === 'select'"
                          v-model="selectedNode[field.key]"
                        >
                          <el-option v-for="(opt, optIdx) in field.options" :key="optIdx" :label="opt.label" :value="opt.value" />
                        </el-select>
                        <el-input
                          type="textarea"
                          v-else-if="field.kind === 'textarea'"
                          v-model="selectedNode[field.key]"
                          :rows="field.rows ?? 3"
                          :placeholder="field.placeholder"
                        />
                        <el-input v-else v-model="selectedNode[field.key]" :placeholder="field.placeholder" />
                      </el-form-item>
                    </template>
</template>
