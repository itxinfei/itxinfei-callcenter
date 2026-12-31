<script setup lang="ts">
import { computed } from 'vue'
import { ArrowLeft, ArrowRight } from '@element-plus/icons-vue'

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
    <span class="xf-mpager__info">
      共 {{ total }} {{ unit }}<template v-if="pageCount > 1"> · 第 {{ pageNum }} / {{ pageCount }} 页</template>
    </span>
    <!-- 一页就能装下时不给翻页按钮：0 条或 3 条列表还摆着两个灰按钮没用 -->
    <div v-if="pageCount > 1" class="xf-mpager__ctrl">
      <el-button :disabled="pageNum <= 1" @click="go(pageNum - 1)">
        <ArrowLeft />
        上一页
      </el-button>
      <el-button :disabled="pageNum >= pageCount" @click="go(pageNum + 1)">
        下一页
        <ArrowRight />
      </el-button>
    </div>
  </div>
</template>
