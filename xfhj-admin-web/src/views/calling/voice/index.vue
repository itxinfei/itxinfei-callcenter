<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { PlusOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import {
  VOICE_FORMAT_OPTIONS,
  VOICE_PURPOSE_OPTIONS,
  changeVoiceFileEnabled,
  createVoiceFile,
  pageVoiceFiles,
  removeVoiceFile,
  updateVoiceFile,
  type VoiceFile
} from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const loading = ref(false)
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

const columns = [
  { title: '文件名称', dataIndex: 'name', width: 220 },
  { title: '用途', key: 'purpose', width: 120 },
  { title: '格式', key: 'format', width: 90 },
  { title: '时长', key: 'duration', width: 100 },
  { title: '文件ID', dataIndex: 'fileId', width: 150 },
  { title: '启用', key: 'enabled', width: 90 },
  { title: '操作', key: 'action', width: 150, fixed: 'right' as const }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

async function fetchList() {
  loading.value = true
  try {
    const res = await pageVoiceFiles({ ...query })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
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
  fetchList()
}

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<VoiceFile>({ name: '', fileId: undefined, duration: undefined, format: 'wav', purpose: 0, enabled: true })

function openCreate() {
  editingId.value = null
  Object.assign(form, { name: '', fileId: undefined, duration: undefined, format: 'wav', purpose: 0, enabled: true })
  formVisible.value = true
}

function openEdit(record: VoiceFile) {
  editingId.value = record.id ?? null
  Object.assign(form, {
    name: record.name,
    fileId: record.fileId,
    duration: record.duration,
    format: record.format ?? 'wav',
    purpose: record.purpose ?? 0,
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

async function submit() {
  if (!form.name?.trim()) {
    message.warning('文件名称不能为空')
    return
  }
  if (!form.fileId) {
    message.warning('文件ID不能为空')
    return
  }
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateVoiceFile({ ...form, id: editingId.value })
    } else {
      await createVoiceFile({ ...form })
    }
    message.success(editingId.value ? '已更新' : '已新增')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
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
  Modal.confirm({
    title: '删除语音文件',
    content: `确认删除「${record.name}」？仍被路由或技能组引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeVoiceFile(record.id as number)
        message.success('已删除')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function purposeLabel(value?: number) {
  return VOICE_PURPOSE_OPTIONS.find((item) => item.value === value)?.label ?? '通用'
}

function formatDuration(value?: number) {
  if (value === undefined || value === null) return '—'
  const seconds = Math.round(value / 1000)
  const min = Math.floor(seconds / 60)
  const sec = seconds % 60
  return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-input v-model:value="query.name" allow-clear placeholder="文件名称" style="width: 180px" />
        <a-select
          v-model:value="query.purpose"
          allow-clear
          placeholder="用途"
          style="width: 140px"
          :options="VOICE_PURPOSE_OPTIONS"
        />
        <a-select
          v-model:value="query.enabled"
          allow-clear
          placeholder="是否启用"
          style="width: 130px"
          :options="[
            { label: '启用', value: true },
            { label: '停用', value: false }
          ]"
        />
        <a-button type="primary" @click="search">查询</a-button>
        <a-button @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            新建语音文件
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        closable
        message="语音文件只登记元数据，音频本体存放在文件服务（fileId 对应 tb_resource_file）。放音链路按用途取用：排队音给队列、转坐席音给转接提示、IVR 放音给流程节点。"
        style="margin-bottom: 16px"
      />

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="middle"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'purpose'">
            <a-tag>{{ purposeLabel(record.purpose) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'format'">
            {{ record.format ? record.format.toUpperCase() : '—' }}
          </template>
          <template v-else-if="column.key === 'duration'">
            {{ formatDuration(record.duration) }}
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled !== false"
              checked-children="启用"
              un-checked-children="停用"
              size="small"
              @change="(checked: boolean) => toggle(record, checked)"
            />
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a class="danger" @click="confirmRemove(record)">删除</a>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="暂无语音文件" />
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" empty-description="暂无语音文件">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ purposeLabel(item.purpose) }} · {{ item.format ? item.format.toUpperCase() : '—' }}</div>
              </div>
              <a-switch
                :checked="item.enabled !== false"
                checked-children="启用"
                un-checked-children="停用"
                size="small"
                @change="(checked: boolean) => toggle(item, checked)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>时长</label>
                <span>{{ formatDuration(item.duration) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>文件ID</label>
                <span>{{ item.fileId || '-' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a class="danger" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑语音文件' : '新建语音文件'"
      :confirm-loading="formLoading"
      width="560px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="文件名称" required>
              <a-input v-model:value="form.name" placeholder="如 欢迎语-中文女声" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="用途">
              <a-select v-model:value="form.purpose" :options="VOICE_PURPOSE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="文件ID" required>
              <a-input-number v-model:value="form.fileId" :min="1" :precision="0" style="width: 100%" />
              <div class="hint">先在文件管理上传音频，取返回的记录ID</div>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="格式">
              <a-select v-model:value="form.format" :options="VOICE_FORMAT_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="时长（毫秒）">
              <a-input-number v-model:value="form.duration" :min="0" :precision="0" style="width: 100%" />
              <div class="hint">留空表示未知，排队音建议填写用于估算等待时长</div>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: 16px;

  &__right {
    margin-left: auto;
  }
}

.danger {
  color: #d4380d;
}

.hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--xf-text-3);
}
</style>
