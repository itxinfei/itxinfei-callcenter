<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  getOutboundStats,
  type OutboundPhone,
  type OutboundStats,
  type OutboundTask
} from '@/apis/outbound'
import OutboundCallbackDialog from './OutboundCallbackDialog.vue'
import OutboundPhoneListPane from './OutboundPhoneListPane.vue'
import OutboundStatsBar from './OutboundStatsBar.vue'

const props = defineProps<{
  open: boolean
  task: OutboundTask | null
  isMobile: boolean
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 号码增删后父页刷新任务列表（进度/总数会变） */
  changed: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const stats = ref<OutboundStats | null>(null)
const phonePaneRef = ref<InstanceType<typeof OutboundPhoneListPane>>()

const callbackVisible = ref(false)
const callbackPhone = ref('')

/** 打开抽屉即回到初始筛选并重新取号码与统计，与原「号码」入口行为一致 */
watch(
  () => props.open,
  async (value) => {
    if (!value) return
    await Promise.all([phonePaneRef.value?.reset(), loadStats()])
  }
)

async function loadStats() {
  if (!props.task?.id) return
  try {
    const res = await getOutboundStats(props.task.id)
    stats.value = res.data ?? null
  } catch (e) {
    stats.value = null
  }
}

async function handleListChanged() {
  emit('changed')
  await loadStats()
}

function openCallback(record: OutboundPhone) {
  if (!props.task) return
  callbackPhone.value = record.phone
  callbackVisible.value = true
}

async function refreshAfterCallback() {
  await Promise.all([phonePaneRef.value?.reload(), loadStats()])
}
</script>

<template>
  <el-drawer v-model="visible" :title="`号码管理 · ${task?.name || ''}`" :size="isMobile ? '100%' : 720">
    <OutboundStatsBar :stats="stats" />
    <OutboundPhoneListPane
      ref="phonePaneRef"
      :task-id="task?.id"
      :task-status="task?.status"
      @changed="handleListChanged"
      @callback="openCallback"
    />
  </el-drawer>

  <OutboundCallbackDialog
    v-model:open="callbackVisible"
    :task-id="task?.id"
    :phone="callbackPhone"
    @saved="refreshAfterCallback"
  />
</template>
