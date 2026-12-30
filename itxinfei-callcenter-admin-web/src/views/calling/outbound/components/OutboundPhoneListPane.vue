<script setup lang="ts">
import { computed, ref } from 'vue'
import { Refresh, Upload } from '@element-plus/icons-vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  OUTBOUND_CALL_RESULT_OPTIONS,
  OUTBOUND_PHONE_STATUS_OPTIONS,
  pageOutboundPhones,
  removeOutboundPhone,
  type OutboundPhone,
  type OutboundPhoneQuery
} from '@/apis/outbound'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import ListTable from '@/components/ListTable.vue'
import { usePagedList } from '@/composables/usePagedList'
import { useViewport } from '@/composables/useViewport'
import { OUTBOUND_PHONE_STATUS_COLOR, xfTagType } from '@/consts/status'
import OutboundImportPanel from './OutboundImportPanel.vue'

const props = defineProps<{
  taskId?: string
  taskStatus?: number
}>()

const emit = defineEmits<{
  /** 号码增删或导入后通知父级刷新统计与任务列表 */
  changed: []
  callback: [row: OutboundPhone]
}>()

const importVisible = ref(false)
const importPanelRef = ref<InstanceType<typeof OutboundImportPanel>>()

const {
  loading: phoneLoading,
  list: phoneList,
  total: phoneTotal,
  query: phoneQuery,
  reload: loadPhones,
  search: searchPhones,
  reset: resetPhoneQuery,
  onPageChange: handlePhoneTableChange
} = usePagedList<OutboundPhoneQuery & { pageNum: number; pageSize: number }, OutboundPhone>({
  initialQuery: {
    phone: '',
    status: undefined as number | undefined,
    callResult: undefined as number | undefined,
    pageNum: 1,
    pageSize: 20
  },
  fetcher: async (q) => {
    if (!props.taskId) return { list: [], total: 0 }
    const res = await pageOutboundPhones(props.taskId, { ...q })
    return { list: res.data?.list ?? [], total: res.data?.total ?? 0 }
  }
})

function toggleImport() {
  importVisible.value = !importVisible.value
  if (importVisible.value) importPanelRef.value?.clearErrors()
}

async function handleImportSuccess() {
  emit('changed')
  await loadPhones()
}

function confirmRemovePhone(phone: OutboundPhone) {
  confirmAction({
    title: '删除号码',
    okText: '删除',
    content: `确认从任务中删除 ${phone.phone}？`,
    okType: 'danger',
    onOk: async () => {
      if (!props.taskId) return
      try {
        await removeOutboundPhone(props.taskId, phone.id)
        message.success(`已删除号码 ${phone.phone}`)
        emit('changed')
        await loadPhones()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function openCallback(record: OutboundPhone) {
  emit('callback', record)
}

/** 抽屉每次打开时回到初始态：重置筛选取数，并清掉导入面板的文本与提示 */
async function reset() {
  importVisible.value = false
  importPanelRef.value?.reset()
  await resetPhoneQuery()
}

defineExpose({ reset, reload: loadPhones })

function phoneStatusLabel(status?: number) {
  return OUTBOUND_PHONE_STATUS_OPTIONS.find((item) => item.value === status)?.label || '未拨打'
}

function callResultLabel(result?: number) {
  if (result === null || result === undefined) return '—'
  return OUTBOUND_CALL_RESULT_OPTIONS.find((item) => item.value === result)?.label || String(result)
}

/** 1200 以下内容区不到 960：主表收掉「呼出模板/外呼线路/启动方式」，号码表收掉「次数/链路ID」 */
const { isMobile: isNarrowTable } = useViewport(1200)

/** 列定义：窄屏（<1200）收掉模板/线路，保留完成一屏任务最关键的几列 */
interface ListColumn {
  key: string
  label: string
  width?: number
  align?: 'left' | 'center' | 'right'
  tooltip?: boolean
}

const phoneColumns = computed<ListColumn[]>(() =>
  isNarrowTable.value
    ? [
        { key: 'phone', label: '号码', width: 120 },
        { key: 'status', label: '拨打状态', width: 90 },
        { key: 'callResult', label: '拨打结果', width: 100 },
        { key: 'callTime', label: '拨打时间', width: 130 },
        { key: 'actions', label: '操作', width: 158 }
      ]
    : [
        { key: 'phone', label: '号码' },
        { key: 'status', label: '拨打状态' },
        { key: 'callResult', label: '拨打结果' },
        { key: 'count', label: '次数', align: 'right' },
        { key: 'callTime', label: '拨打时间' },
        { key: 'linkedId', label: '链路ID' },
        { key: 'actions', label: '操作', width: 158 }
      ]
)
</script>

<template>
  <div class="toolbar">
    <el-input class="xf-w-150" v-model="phoneQuery.phone" clearable placeholder="号码" />
    <el-select class="xf-w-130" v-model="phoneQuery.status" clearable placeholder="拨打状态">
      <el-option v-for="(opt, optIdx) in OUTBOUND_PHONE_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
    </el-select>
    <el-select class="xf-w-140" v-model="phoneQuery.callResult" clearable placeholder="拨打结果">
      <el-option v-for="(opt, optIdx) in OUTBOUND_CALL_RESULT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
    </el-select>
    <el-button type="primary" @click="searchPhones">查询</el-button>
    <el-button @click="resetPhoneQuery">
      <Refresh />
      重置
    </el-button>
    <div class="toolbar__right">
      <el-button
        type="primary"
        :disabled="taskStatus === 1"
        @click="toggleImport"
      >
        <Upload />
        导入号码
      </el-button>
    </div>
  </div>

  <OutboundImportPanel
    ref="importPanelRef"
    v-model:visible="importVisible"
    :task-id="taskId"
    :task-status="taskStatus"
    @success="handleImportSuccess"
  />

  <ListTable
    :columns="phoneColumns"
    :data="phoneList"
    :loading="phoneLoading"
    row-key="id"
    size="small"
  >
    <template #status="{ row }">
      <el-tag :type="xfTagType(OUTBOUND_PHONE_STATUS_COLOR[row.status ?? 0])">{{ phoneStatusLabel(row.status) }}</el-tag>
    </template>
    <template #callResult="{ row }">{{ callResultLabel(row.callResult) }}</template>
    <template #linkedId="{ row }"><span class="mono">{{ row.linkedId || '—' }}</span></template>
    <template #actions="{ row }">
      <el-space>
        <a v-if="row.status === 0" class="danger-link" @click="confirmRemovePhone(row)">删除</a>
        <a v-if="row.status !== 2" @click="openCallback(row)">预约回拨</a>
        <span v-if="row.status === 2" class="sub">拨打中</span>
      </el-space>
    </template>
    <template #empty>
      <EmptyState description="还没有号码，先导入一批">
        <template #action>
          <el-button link :disabled="taskStatus === 1" @click="toggleImport">导入号码</el-button>
        </template>
      </EmptyState>
    </template>
  </ListTable>
  <ListPager
    :page-num="phoneQuery.pageNum"
    :page-size="phoneQuery.pageSize"
    :total="phoneTotal"
    @change="handlePhoneTableChange"
  />
</template>

<style scoped lang="less">
@import './outbound-table.less';
</style>
