<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  changeVoiceFileEnabled,
  pageVoiceFiles,
  removeVoiceFile,
  type VoiceFile
} from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import VoiceToolbar from './components/VoiceToolbar.vue'
import VoiceDesktopTable from './components/VoiceDesktopTable.vue'
import VoiceMobileList from './components/VoiceMobileList.vue'
import VoiceFormDialog from './components/VoiceFormDialog.vue'
import VoicePreviewDialog from './components/VoicePreviewDialog.vue'
import VoiceSynthDialog from './components/VoiceSynthDialog.vue'
import VoiceBatchDialog from './components/VoiceBatchDialog.vue'

const loading = ref(false)
/** 接口失败不当作"还没有语音文件" */
const loadError = ref(false)
const list = ref<VoiceFile[]>([])
const total = ref(0)
const { isMobile } = useViewport()
const query = reactive({
  name: '',
  purpose: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
}))

const hasFilter = computed(
  () => Boolean(query.name.trim()) || query.purpose !== undefined || query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '语音文件暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有语音文件，换个条件再试'
      : '还没有语音文件，IVR 里的播报全靠它'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageVoiceFiles({ ...query })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.purpose = undefined
  query.enabled = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

/* ------------------------------- 弹层开关 ------------------------------- */
const formOpen = ref(false)
const formRecord = ref<VoiceFile | null>(null)
const previewOpen = ref(false)
const previewRecord = ref<VoiceFile | null>(null)
const synthOpen = ref(false)
const batchOpen = ref(false)

function openCreate() {
  formRecord.value = null
  formOpen.value = true
}

function openEdit(record: VoiceFile) {
  formRecord.value = record
  formOpen.value = true
}

async function preview(record: VoiceFile) {
  if (!record.fileId) {
    message.warning('该语音还没有文件 ID')
    return
  }
  previewRecord.value = record
  previewOpen.value = true
}

function openSynth() {
  synthOpen.value = true
}

function openBatch() {
  batchOpen.value = true
}

async function toggle(record: VoiceFile, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeVoiceFileEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: VoiceFile) {
  confirmAction({
    title: '删除语音文件',
    okText: '删除',
    content: `确认删除「${record.name}」？仍被路由或技能组引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeVoiceFile(record.id as number)
        message.success(`已删除语音文件 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <VoiceToolbar
        :query="query"
        @search="search"
        @reset="resetQuery"
        @synth="openSynth"
        @batch="openBatch"
        @create="openCreate"
      />

      <VoiceDesktopTable
        :list="list"
        :loading="loading"
        :load-error="loadError"
        :has-filter="hasFilter"
        :empty-text="emptyText"
        @edit="openEdit"
        @toggle="toggle"
        @preview="preview"
        @remove="confirmRemove"
        @reload="fetchList"
        @reset="resetQuery"
        @create="openCreate"
      />

      <template v-if="isMobile">
        <VoiceMobileList
          :items="list"
          :loading="loading"
          :empty-description="emptyText"
          @edit="openEdit"
          @toggle="toggle"
          @preview="preview"
          @remove="confirmRemove"
        />
      </template>

      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />
    </div>

    <VoiceFormDialog v-model:open="formOpen" :record="formRecord" @saved="fetchList" />
    <VoicePreviewDialog v-model:open="previewOpen" :record="previewRecord" />
    <VoiceSynthDialog v-model:open="synthOpen" @saved="fetchList" />
    <VoiceBatchDialog v-model:open="batchOpen" @submitted="fetchList" />
  </div>
</template>
