<script setup lang="ts">
/**
 * 标签输入框（string[] 模型）。
 *
 * Element Plus 的 el-select 没有 ant-design-vue `:token-separators` 那种
 * 「输入逗号即自动拆成多个标签」的能力，只能回车确认。这里补一层 keyup：
 * 当前输入以 , 或 ， 结尾时，把这段文本切片并入模型并清空输入框，
 * 让 antd 迁移过来的标签字段（关键词 / 疑问词 / 停用词 / 排除正则）交互不退化。
 */
const props = withDefaults(
  defineProps<{
    modelValue?: string[]
    placeholder?: string
    disabled?: boolean
    size?: 'large' | 'default' | 'small'
  }>(),
  {
    modelValue: () => []
  }
)

const emit = defineEmits<{ 'update:modelValue': [value: string[]] }>()

function onKeyup(event: KeyboardEvent) {
  const input = event.target as HTMLInputElement | null
  if (!input) return
  const raw = input.value
  if (!raw || !(raw.endsWith(',') || raw.endsWith('，'))) return

  const parts = raw
    .split(/[,，]/)
    .map((item) => item.trim())
    .filter(Boolean)
  if (parts.length > 0) {
    const next = [...props.modelValue]
    for (const part of parts) {
      if (!next.includes(part)) next.push(part)
    }
    emit('update:modelValue', next)
  }

  // 分隔符本身不进输入框；清空后派发 input，让 el-select 内部状态同步为空
  input.value = ''
  input.dispatchEvent(new InputEvent('input', { bubbles: true }))
}
</script>

<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    :disabled="disabled"
    :size="size"
    class="xf-tags-input"
    multiple
    filterable
    allow-create
    default-first-option
    no-data-text="输入后按逗号或回车添加"
    @update:model-value="emit('update:modelValue', $event as string[])"
    @keyup="onKeyup"
  >
    <el-option v-for="item in modelValue" :key="item" :label="item" :value="item" />
  </el-select>
</template>
