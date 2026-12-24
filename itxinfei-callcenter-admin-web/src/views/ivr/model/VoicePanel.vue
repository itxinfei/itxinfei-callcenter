<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import {
  VOICE_CREATE_TYPE_LABELS,
  VOICE_CREATE_TYPE_OPTIONS,
  createModelVoice,
  getModelVoice,
  listModelOptions,
  pageModelVoices,
  removeModelVoice,
  updateModelVoice,
  type CallModelVoice
} from '@/apis/model'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
const loading = ref(false)
/** 接口失败不当作"还没有音色" */
const loadError = ref(false)
const list = ref<CallModelVoice[]>([])
const total = ref(0)
const modelOptions = ref<{ label: string; value: Id }[]>([])
const query = reactive({
  modelId: undefined as Id | undefined,
  name: '',
  createType: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(
  () => query.modelId !== undefined || Boolean(query.name.trim()) || query.createType !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '音色列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有音色，换个条件再试'
      : '还没有音色，先新建一条'
)

function modelName(value?: Id) {
  if (value === undefined || value === null) return '—'
  const hit = modelOptions.value.find((item) => String(item.value) === String(value))
  return hit?.label ?? `模型 ${value}`
}

function createTypeLabel(value?: number | string) {
  if (value === undefined || value === '') return '—'
  const key = Number(value)
  return VOICE_CREATE_TYPE_LABELS[key] ?? `类型 ${value}`
}

function isUrl(value?: string) {
  return !!value && /^(https?|wss?):\/\//.test(value)
}

function fileKind(value?: string) {
  if (!value) return '—'
  return isUrl(value) ? '外链地址' : '资源文件'
}

function shortId(value?: string) {
  if (!value) return '—'
  return value.length > 18 ? `${value.slice(0, 8)}…${value.slice(-6)}` : value
}

function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}

async function fetchModels() {
  try {
    const res = await listModelOptions()
    modelOptions.value = (res.data ?? []).map((item) => ({ label: item.name, value: item.id }))
  } catch (e) {
    modelOptions.value = []
    message.error(getErrorMessage(e))
  }
}

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageModelVoices({ ...query })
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
  query.modelId = undefined
  query.name = ''
  query.createType = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const voiceForm = reactive({
  name: '',
  description: '',
  modelId: undefined as Id | undefined,
  voiceId: '',
  voiceFile: '',
  createType: 0 as number | undefined
})

function resetForm() {
  voiceForm.name = ''
  voiceForm.description = ''
  voiceForm.modelId = undefined
  voiceForm.voiceId = ''
  voiceForm.voiceFile = ''
  voiceForm.createType = 0
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

async function openEdit(record: CallModelVoice) {
  if (!record.id) return
  resetFieldErrors()
  resetForm()
  editingId.value = record.id
  formVisible.value = true
  try {
    const res = await getModelVoice(record.id)
    const detail = res.data
    if (detail) {
      voiceForm.name = detail.name
      voiceForm.description = detail.description ?? ''
      voiceForm.modelId = detail.modelId
      voiceForm.voiceId = detail.voiceId
      voiceForm.voiceFile = detail.voiceFile
      voiceForm.createType = Number(detail.createType ?? 0)
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function validateForm() {
  if (!voiceForm.modelId) return failField('modelId', '请选择所属模型')
  if (!voiceForm.name.trim()) return failField('name', '请填写音色名称')
  if (!voiceForm.voiceId.trim()) return failField('voiceId', '请填写音色ID，这是传给模型的实际音色值')
  const voiceFile = voiceForm.voiceFile.trim()
  if (voiceFile && !isUrl(voiceFile) && /\s/.test(voiceFile)) return failField('voiceFile', '音色文件ID不能包含空格')
  return true
}

async function submit() {
  if (!validateForm()) return
  resetFieldErrors()
  formLoading.value = true
  try {
    const payload: CallModelVoice = {
      name: voiceForm.name.trim(),
      description: voiceForm.description.trim(),
      modelId: voiceForm.modelId as Id,
      voiceId: voiceForm.voiceId.trim(),
      voiceFile: voiceForm.voiceFile.trim(),
      createType: voiceForm.createType
    }
    if (editingId.value) {
      payload.id = editingId.value
      await updateModelVoice(payload)
      message.success('音色已更新')
    } else {
      await createModelVoice(payload)
      message.success('音色已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: CallModelVoice) {
  if (!record.id) return
  confirmAction({
    title: '删除音色',
    content: `确认删除「${record.name}」？被智能体选用时会拒绝删除。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeModelVoice(record.id as Id)
        message.success('音色已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchModels()
  fetchList()
})
</script>

<template>
  <div class="voice-panel">
    <div class="toolbar">
      <el-select class="xf-w-200"
 v-model="query.modelId"
 clearable
 placeholder="所属模型"

        
      >
<el-option v-for="(opt, optIdx) in modelOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      <el-input class="xf-w-200" v-model="query.name" clearable placeholder="音色名称，支持模糊" />
      <el-select class="xf-w-150"
 v-model="query.createType"
 clearable
 placeholder="创建类型"

        
      >
<el-option v-for="(opt, optIdx) in VOICE_CREATE_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      <el-button type="primary" @click="search">
        <Search />
        查询
      </el-button>
      <el-button @click="resetQuery">
        <Refresh />
        重置
      </el-button>
      <div class="toolbar__right">
        <el-button type="primary" @click="openCreate">
          <Plus />
          新建音色
        </el-button>
      </div>
    </div>

    <el-alert
 type="info"
 show-icon
 title="音色ID 是真正传给模型的取值（如 Raymond、qwen-audio-…-scvoice-…）；音色文件放资源文件ID或可访问的音频地址，用于试听与克隆留档。同一模型下音色ID 不可重复。"
 class="xf-mb-md"
    />

    <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small" class="xf-table-scroll xf-table-scroll--x1000">
<el-table-column prop="name" label="音色名称">
        </el-table-column>
        <el-table-column label="所属模型">
        <template #default="{ row }">
        {{ modelName(row.modelId) }}
        </template>
        </el-table-column>
        <el-table-column label="创建类型">
        <template #default="{ row }">
        <el-tag>{{ createTypeLabel(row.createType) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column prop="voiceId" label="音色ID" show-overflow-tooltip>
        </el-table-column>
        <el-table-column label="音色文件">
        <template #default="{ row }">
        <template v-if="isUrl(row.voiceFile)">
        <a :href="row.voiceFile" target="_blank" rel="noreferrer">试听</a>
        </template>
        <template v-else-if="row.voiceFile">
        <span :title="row.voiceFile">{{ shortId(row.voiceFile) }}</span>
        </template>
        <template v-else>—</template>
        </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" show-overflow-tooltip>
        </el-table-column>
        <el-table-column label="创建时间">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
        <template #default="{ row }">
        <el-space>
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </el-space>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建音色</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
    <el-pagination
      :current-page="pagination.current"
      :page-size="pagination.pageSize"
      :total="pagination.total"
      :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
      @change="onTableChange"
    />

    <template v-if="isMobile">
      <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
        <template #empty-action>
          <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
          <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
          <el-button v-else type="primary" @click="openCreate">新建音色</el-button>
        </template>
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div class="xf-mcard__title">{{ item.name }}</div>
            <div class="xf-mcard__sub">{{ modelName(item.modelId) }} · {{ createTypeLabel(item.createType) }}</div>
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row"><span>音色ID</span><b>{{ item.voiceId }}</b></div>
            <div class="xf-mcard__row"><span>音色文件</span><b>{{ shortId(item.voiceFile) }}</b></div>
            <div class="xf-mcard__row"><span>描述</span><b>{{ item.description || '—' }}</b></div>
          </div>
          <div class="xf-mcard__actions">
            <el-button size="small" @click="openEdit(item)">编辑</el-button>
            <el-button size="small" danger @click="confirmRemove(item)">删除</el-button>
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

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑音色' : '新建音色'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="音色名称" required  :error="fieldHelp('name')">
              <el-input v-model="voiceForm.name" placeholder="如 林川野-客服女声" :maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属模型" required  :error="fieldHelp('modelId')">
              <el-select v-model="voiceForm.modelId"  placeholder="选择所属模型" >
<el-option v-for="(opt, optIdx) in modelOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建类型" required>
              <el-select v-model="voiceForm.createType"  >
<el-option v-for="(opt, optIdx) in VOICE_CREATE_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="音色ID" required  :error="fieldHelp('voiceId')">
              <el-input v-model="voiceForm.voiceId" placeholder="传给模型的值，如 Raymond" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="音色文件"   :error="fieldHelp('voiceFile')">
              <el-input
 v-model="voiceForm.voiceFile"
 placeholder="选填，资源文件ID 或 http(s) 音频地址"
              />
            <div class="form-hint">选填：放资源文件ID 或音频地址用于试听留档；火山这类只认音色ID 的厂商可以不填</div>
</el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="描述">
              <el-input type="textarea" v-model="voiceForm.description" :rows="3" placeholder="音色特点、适用场景" :maxlength="200" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less" >
.danger-link {
  color: var(--xf-danger);
}
</style>
