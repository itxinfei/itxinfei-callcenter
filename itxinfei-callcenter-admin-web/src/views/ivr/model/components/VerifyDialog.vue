<script setup lang="ts">
import type { CallModel, ModelVerifyResult } from '@/apis/model'

defineProps<{
  open: boolean
  result: ModelVerifyResult | null
  target: CallModel | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

/** 单段结论 → 页面文案与样式类；ok 为 null 一律按"跳过"呈现，不当失败 */
function stepFlag(ok: boolean | null | undefined) {
  if (ok === true) return { text: '通过', cls: 'verify-step__flag--ok' }
  if (ok === false) return { text: '未通过', cls: 'verify-step__flag--fail' }
  return { text: '跳过', cls: 'verify-step__flag--skip' }
}

function stepTime(millis?: number) {
  return millis && millis > 0 ? `${millis} ms` : '—'
}
</script>

<template>
    <el-dialog
      :model-value="open"
      @update:model-value="emit('update:open', $event)"
      :title="`检测结果 · ${target?.name ?? ''}`"
      width="640px"
    >
      <div v-if="result" class="verify-body">
        <div
          class="verify-summary"
          :class="result.healthy ? 'verify-summary--ok' : 'verify-summary--warn'"
        >
          {{ result.conclusion || '检测完成' }}
        </div>
        <div class="verify-meta">
          {{ result.protocol || '—' }} · {{ result.model || '—' }} ·
          {{ result.host || '—' }}:{{ result.port ?? '—' }}
        </div>
        <div v-for="item in result.steps" :key="item.code" class="verify-step">
          <span class="verify-step__flag" :class="stepFlag(item.ok).cls">{{ stepFlag(item.ok).text }}</span>
          <div class="verify-step__body">
            <div class="verify-step__title">
              <span>{{ item.title }}</span>
              <span class="verify-step__time">{{ stepTime(item.millis) }}</span>
            </div>
            <div class="verify-step__detail">{{ item.detail }}</div>
          </div>
        </div>
        <div v-if="result.advice" class="verify-advice">建议：{{ result.advice }}</div>
        <div class="verify-foot">检测时间 {{ result.checkedAt }}</div>
      </div>
    </el-dialog>
</template>

<style scoped lang="less">
/* 检测结果：四段结论逐行展示，"跳过"用中性色，避免和"未通过"混淆 */
.verify-summary {
  font-weight: 600;
  margin-bottom: var(--xf-gap-2xs);
}

.verify-summary--ok {
  color: var(--xf-success);
}

.verify-summary--warn {
  color: var(--xf-danger);
}

.verify-meta {
  color: var(--xf-text-3);
  margin-bottom: var(--xf-gap-xs);
  word-break: break-all;
}

.verify-step {
  display: flex;
  gap: var(--xf-gap-xs);
  padding-block: var(--xf-gap-2xs);
  border-bottom: 1px solid var(--xf-border);
}

.verify-step__flag {
  flex: 0 0 auto;
  font-weight: 600;
}

.verify-step__flag--ok {
  color: var(--xf-success);
}

.verify-step__flag--fail {
  color: var(--xf-danger);
}

.verify-step__flag--skip {
  color: var(--xf-text-3);
}

.verify-step__body {
  flex: 1;
  min-width: 0;
}

.verify-step__title {
  display: flex;
  justify-content: space-between;
  gap: var(--xf-gap-2xs);
}

.verify-step__time {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.verify-step__detail {
  color: var(--xf-text-3);
  word-break: break-all;
}

.verify-advice {
  margin-top: var(--xf-gap-xs);
}

.verify-foot {
  margin-top: var(--xf-gap-2xs);
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}
</style>
