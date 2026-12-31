<script setup lang="ts">
import { Refresh, MagicStick, Download } from '@element-plus/icons-vue'
import type { LineProviderStatus } from '@/apis/lineProvider'

/** 供应商切换（select v-model） */
const activeProvider = defineModel<string>({ required: true })

defineProps<{
  providerOptions: { label: string; value: string }[]
  loading: boolean
  status: LineProviderStatus | null
  loadError: boolean
}>()

const emit = defineEmits<{
  (e: 'change'): void
  (e: 'refresh'): void
  (e: 'test'): void
  (e: 'provision', mode: 'create' | 'remove'): void
}>()
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar">
      <div class="xf-field">
        <span class="xf-field__label">供应商</span>
        <el-select
          class="xf-w-200"
          v-model="activeProvider"
          clearable
          placeholder="当前激活项"
          @change="emit('change')"
        >
          <el-option v-for="(opt, optIdx) in providerOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
      <el-button :loading="loading" @click="emit('refresh')">
        <Refresh />
        刷新
      </el-button>
      <el-button type="primary" @click="emit('test')">
        <MagicStick />
        线路测试
      </el-button>
      <el-button @click="emit('provision', 'create')">
        <Download />
        开通线路
      </el-button>
      <el-button @click="emit('provision', 'remove')">回收线路</el-button>
      <span v-if="status" class="status-text">
        状态：{{ status.configured === false ? '未配置' : status.healthy ? '正常' : '异常' }}
        <template v-if="status.latencyMs !== undefined"> · {{ status.latencyMs }}ms</template>
      </span>
    </div>
    <div v-if="loadError" class="alert alert--error">
      供应商信息加载失败，请检查服务后重试。
      <el-button size="small" @click="emit('refresh')">重试</el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';

.status-text {
  /* 状态跟着按钮走，不贴容器最右：窄屏换行后贴右会和按钮组割裂成两半 */
  margin-left: var(--xf-gap-xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  white-space: nowrap;
}
</style>
