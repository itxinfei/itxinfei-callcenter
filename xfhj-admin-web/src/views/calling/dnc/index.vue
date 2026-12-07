<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { DeleteOutlined, EditOutlined, PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import {
  DNC_SOURCE_OPTIONS,
  checkDnc,
  createDnc,
  dncSourceLabel,
  importDnc,
  normalizeDncPhone,
  pageDnc,
  removeDnc,
  setDncEnabled,
  updateDnc,
  type DncRecord,
  type DncImportResult
} from '@/apis/dnc'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { isMobile } = useViewport()
const { fail, reset: resetFieldErrors, status, help } = useFieldErrors()
/* 手机端筛选默认收起，首屏优先露出名单 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有名单" */
const loadError = ref(false)
const list = ref<DncRecord[]>([])
const total = ref(0)
const query = reactive({
  phone: '',
  source: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const SOURCE_OPTIONS = DNC_SOURCE_OPTIONS
const ENABLED_OPTIONS = [
  { label: '启用中', value: true },
  { label: '已停用', value: false }
]

/* 列宽预算：1024 视口侧栏展开时内容区约 688px；备注下沉为号码列副行，五列总和 582 <= 它 */
const columns = [
  { title: '被叫号码', dataIndex: 'phone', width: 150 },
  { title: '来源', key: 'source', width: 96 },
  { title: '状态', key: 'enabled', width: 88 },
  { title: '添加时间', key: 'createTime', width: 140 },
  { title: '操作', key: 'action', width: 108 }
]

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

function formatTime(value?: string) {
  if (!value) return '—'
  return String(value).slice(0, 16)
}

const hasFilter = computed(() => Boolean(query.phone.trim()) || query.source !== undefined || query.enabled !== undefined)

const emptyText = computed(() =>
  loadError.value
    ? '禁呼名单暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有禁呼号码，换个条件再试'
      : '还没有禁呼号码，加一个避免误呼'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageDnc({
      ...query,
      phone: query.phone.trim() || undefined
    })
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
  query.phone = ''
  query.source = undefined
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

// ── 启用/停用：外呼拦截开关，失败回滚 ──
const switchLoading = ref<string | number | undefined>(undefined)

async function changeEnabled(record: DncRecord, enabled: boolean) {
  switchLoading.value = record.id
  const prev = record.enabled
  record.enabled = enabled
  try {
    await setDncEnabled(record.id as Id, enabled)
    message.success(enabled ? '已启用，外呼会拦截该号码' : '已停用，外呼不再拦截')
  } catch (e) {
    record.enabled = prev
    message.error(getErrorMessage(e))
  } finally {
    switchLoading.value = undefined
  }
}

// ── 新增 / 编辑 ──
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | undefined>(undefined)
const form = reactive({
  phone: '',
  source: 1,
  remark: '',
  enabled: true
})

/** 输入时实时显示规范化结果，口径与后端一致（只留数字、剥 86 前缀） */
const normalizedPreview = computed(() => {
  const digits = normalizeDncPhone(form.phone)
  return form.phone.trim() && digits ? digits : ''
})

function openCreate() {
  resetFieldErrors()
  editingId.value = undefined
  form.phone = ''
  form.source = 1
  form.remark = ''
  form.enabled = true
  formVisible.value = true
}

function openEdit(record: DncRecord) {
  editingId.value = record.id
  form.phone = record.phone
  form.source = Number(record.source) || 1
  form.remark = record.remark ?? ''
  form.enabled = Boolean(record.enabled)
  formVisible.value = true
}

function validateForm() {
  const digits = normalizeDncPhone(form.phone)
  if (!digits) return fail('phone', '请填写被叫号码（至少包含数字）')
  if (digits.length < 3) return fail('phone', '号码过短，请确认是否输入完整')
  return false
}

async function submit() {
  if (validateForm()) return
  formLoading.value = true
  try {
    const payload = {
      // 提交规范化后的号码，和后端入库口径一致
      phone: normalizeDncPhone(form.phone),
      source: Number(form.source),
      remark: form.remark.trim(),
      enabled: Boolean(form.enabled)
    }
    if (editingId.value === undefined) {
      await createDnc(payload)
      message.success('已加入禁呼名单，外呼该号码会被拦截')
    } else {
      await updateDnc({ ...payload, id: editingId.value })
      message.success('名单已更新')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: DncRecord) {
  confirmAction({
    title: '删除禁呼号码',
    content: `确认把 ${record.phone} 移出禁呼名单？之后外呼不再拦截该号码。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeDnc(record.id as Id)
        message.success('已移出禁呼名单')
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

// ── 批量导入：把一批号码灌进禁呼名单 ──
const importVisible = ref(false)
const importLoading = ref(false)
const importPhones = ref('')
const importRemark = ref('')

function openImport() {
  resetFieldErrors()
  importPhones.value = ''
  importRemark.value = ''
  importVisible.value = true
}

/** 本地先数一遍有效行数，避免空贴提交 */
const importPreviewCount = computed(() =>
  importPhones.value.split(/[\s,，;；]+/).filter((item) => normalizeDncPhone(item)).length
)

async function submitImport() {
  if (!importPreviewCount.value) {
    return fail('importPhones', '请先粘贴号码，换行/逗号/分号分隔都可以')
  }
  importLoading.value = true
  try {
    // request.post<T> 返回 ApiResult<T>，导入结果在 res.data
    const result = (
      await importDnc({
        phones: importPhones.value,
        remark: importRemark.value.trim() || undefined
      })
    )?.data as DncImportResult | undefined
    message.success(
      `导入完成：新增 ${result?.imported ?? 0} 个，跳过 ${result?.duplicateSkipped ?? 0} 个（重复或已在名单中）`
    )
    importVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    importLoading.value = false
  }
}

// ── 号码命中校验：外呼前查一下会不会被拦截 ──
const checkVisible = ref(false)
const checkLoading = ref(false)
const checkPhone = ref('')
const checkResult = ref<{ blocked: boolean; phone: string } | null>(null)

function openCheck() {
  resetFieldErrors()
  checkPhone.value = ''
  checkResult.value = null
  checkVisible.value = true
}

async function submitCheck() {
  if (!normalizeDncPhone(checkPhone.value)) {
    return fail('checkPhone', '请输入要校验的号码')
  }
  checkLoading.value = true
  checkResult.value = null
  try {
    // request.get<T> 返回 ApiResult<T>，命中与否在 res.data；直接 Boolean(res) 会恒为 true
    const res = await checkDnc(normalizeDncPhone(checkPhone.value))
    checkResult.value = { blocked: Boolean(res?.data), phone: normalizeDncPhone(checkPhone.value) }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    checkLoading.value = false
  }
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">号码</span>
            <a-input class="xf-w-130" v-model:value="query.phone" allow-clear placeholder="模糊搜索" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">来源</span>
            <a-select class="xf-w-120" v-model:value="query.source" allow-clear placeholder="全部" :options="SOURCE_OPTIONS" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">状态</span>
            <a-select class="xf-w-100" v-model:value="query.enabled" allow-clear placeholder="全部" :options="ENABLED_OPTIONS" />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button v-if="!isMobile || filtersOpen" @click="openImport">
            <PlusOutlined />
            {{ isMobile ? '导入' : '批量导入' }}
          </a-button>
          <a-button @click="openCheck">
            <SearchOutlined />
            号码校验
          </a-button>
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新增' : '新增名单' }}
          </a-button>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'phone'">
            <div class="cell-main">{{ record.phone }}</div>
            <div class="cell-sub" :title="record.remark">{{ record.remark || '—' }}</div>
          </template>
          <template v-else-if="column.key === 'source'">
            <a-tag color="orange">{{ dncSourceLabel(record.source) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              size="small"
              :checked="Boolean(record.enabled)"
              :loading="switchLoading === record.id"
              @change="(val: boolean) => changeEnabled(record, val)"
            />
          </template>
          <template v-else-if="column.key === 'createTime'">{{ formatTime(record.createTime) }}</template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">
                <EditOutlined />
                编辑
              </a>
              <a class="danger-link" @click="confirmRemove(record)">
                <DeleteOutlined />
                删除
              </a>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新增名单</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.phone }}</div>
              <div class="xf-mcard__sub">
                {{ dncSourceLabel(item.source) }} · {{ formatTime(item.createTime) }}
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>备注</span>
                <b>{{ item.remark || '—' }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>拦截</span>
                <b>
                  <a-switch
                    size="small"
                    :checked="Boolean(item.enabled)"
                    :loading="switchLoading === item.id"
                    @change="(val: boolean) => changeEnabled(item, val)"
                  />
                </b>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openEdit(item)">
                <EditOutlined />
                编辑
              </a-button>
              <a-button size="small" danger @click="confirmRemove(item)">
                <DeleteOutlined />
                删除
              </a-button>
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

    <!-- 批量导入 -->
    <a-modal
      v-model:open="importVisible"
      title="批量导入禁呼名单"
      :confirm-loading="importLoading"
      width="640"
      ok-text="导入"
      cancel-text="取消"
      destroy-on-close
      @ok="submitImport"
    >
      <a-form layout="vertical">
        <a-form-item label="号码文本" required :validate-status="status('importPhones')" :help="help('importPhones')">
          <a-textarea
            v-model:value="importPhones"
            :rows="10"
            placeholder="一行一个，或逗号/分号分隔；带空格、横线、括号、+86 都可以"
          />
          <div class="form-hint">
            识别到 {{ importPreviewCount }} 个有效号码；重复与已在名单中的会自动跳过，来源记为「名单导入」
          </div>
        </a-form-item>
        <a-form-item label="整批备注">
          <a-input v-model:value="importRemark" allow-clear :maxlength="200" placeholder="选填，如：某线路商要求禁呼的批次" />
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 新增 / 编辑 -->
    <a-modal
      v-model:open="formVisible"
      :title="editingId === undefined ? '新增禁呼号码' : '编辑禁呼号码'"
      :confirm-loading="formLoading"
      width="480"
      ok-text="保存"
      cancel-text="取消"
      destroy-on-close
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-form-item label="被叫号码" required :validate-status="status('phone')" :help="help('phone')">
          <a-input v-model:value="form.phone" allow-clear :maxlength="32" placeholder="如 13800001234，带空格/横线/+86 都可以" />
          <div v-if="normalizedPreview" class="form-hint">
            将按 {{ normalizedPreview }} 入库比对（自动只保留数字）
          </div>
        </a-form-item>
        <a-form-item label="来源" required>
          <a-select v-model:value="form.source" :options="SOURCE_OPTIONS" />
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea v-model:value="form.remark" :rows="3" :maxlength="200" placeholder="为什么禁呼：投诉、线路商要求、客户明确要求等" />
        </a-form-item>
        <a-form-item label="启用拦截">
          <a-switch v-model:checked="form.enabled" checked-children="启用" un-checked-children="停用" />
          <div class="form-hint">停用后外呼不再拦截该号码，记录保留</div>
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 号码命中校验 -->
    <a-modal
      v-model:open="checkVisible"
      title="号码校验"
      :confirm-loading="checkLoading"
      width="480"
      ok-text="校验"
      cancel-text="取消"
      @ok="submitCheck"
    >
      <a-form layout="vertical">
        <a-form-item label="待呼号码" :validate-status="status('checkPhone')" :help="help('checkPhone')">
          <a-input
            v-model:value="checkPhone"
            allow-clear
            :maxlength="32"
            placeholder="输入被叫号码，自动按名单口径规范化"
            @press-enter="submitCheck"
          />
        </a-form-item>
        <div v-if="checkResult" class="check-result" :class="checkResult.blocked ? 'is-blocked' : 'is-pass'">
          <template v-if="checkResult.blocked">
            命中禁呼名单：{{ checkResult.phone }} 外呼会被拦截
          </template>
          <template v-else>
            未命中：{{ checkResult.phone }} 不在禁呼名单内，可以外呼
          </template>
        </div>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.danger-link {
  color: var(--xf-danger, #dc2626);
}

.form-hint {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.cell-main {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.cell-sub {
  margin-top: var(--xf-gap-xs);
  overflow: hidden;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.check-result {
  padding: var(--xf-gap-xs) var(--xf-gap);
  border-radius: var(--xf-radius-sm);
  font-size: var(--xf-font-sm);

  &.is-blocked {
    color: var(--xf-danger, #dc2626);
    background: var(--xf-danger-tint);
  }

  &.is-pass {
    color: var(--xf-success, #16a34a);
    background: var(--xf-success-tint);
  }
}
</style>
