<script setup lang="ts">
import { computed } from 'vue'
import { LeftOutlined, RightOutlined } from '@ant-design/icons-vue'

const props = withDefaults(
  defineProps<{
    pageNum: number
    pageSize: number
    total: number
    unit?: string
  }>(),
  {
    pageNum: 1,
    pageSize: 20,
    total: 0,
    unit: '条'
  }
)

const emit = defineEmits<{
  (e: 'change', page: number): void
}>()

const pageCount = computed(() => Math.max(1, Math.ceil(props.total / Math.max(1, props.pageSize))))

function go(page: number) {
  const next = Math.min(Math.max(1, page), pageCount.value)
  if (next === props.pageNum) return
  emit('change', next)
}
</script>

<template>
  <div class="xf-mpager">
    <span class="xf-mpager__info">共 {{ total }} {{ unit }} · 第 {{ pageNum }} / {{ pageCount }} 页</span>
    <div class="xf-mpager__ctrl">
      <a-button size="small" :disabled="pageNum <= 1" @click="go(pageNum - 1)">
        <LeftOutlined />
        上一页
      </a-button>
      <a-button size="small" :disabled="pageNum >= pageCount" @click="go(pageNum + 1)">
        下一页
        <RightOutlined />
      </a-button>
    </div>
  </div>
</template>
