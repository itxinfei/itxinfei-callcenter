<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { PlusOutlined, ReloadOutlined, UnorderedListOutlined } from '@ant-design/icons-vue'
import {
  NUMBER_POOL_TYPE_OPTIONS,
  NUMBER_TYPE_OPTIONS,
  assignNumberPoolNumbers,
  changeNumberEnabled,
  changeNumberPoolEnabled,
  createNumber,
  createNumberPool,
  listNumberPoolNumbers,
  nextNumberFromPool,
  pageNumberPools,
  pageNumbers,
  removeNumber,
  removeNumberPool,
  removeNumberPoolNumber,
  updateNumber,
  updateNumberPool,
  type CallNumber,
  type NumberPool,
  type NumberPoolRel
} from '@/apis/number'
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
const activeTab = ref('number')

/* ================================ 号码 ================================ */
const numberLoading = ref(false)
/** 接口失败不当作"没有号码" */
const numberLoadError = ref(false)
const numbers = ref<CallNumber[]>([])
const numberTotal = ref(0)
const numberQuery = reactive({
  phone: '',
  type: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const numberColumns = [
  { title: '号码', dataIndex: 'phone' },
  { title: '类型', key: 'type' },
  { title: '归属地', dataIndex: 'area' },
  { title: '启用', key: 'enabled' },
  { title: '操作', key: 'action', width: 180 }
]

const numberPagination = computed(() => ({
  current: numberQuery.pageNum,
  pageSize: numberQuery.pageSize,
  total: numberTotal.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const numberHasFilter = computed(
  () => Boolean(numberQuery.phone || numberQuery.type != null || numberQuery.enabled != null)
)

const numberEmptyText = computed(() =>
  numberLoadError.value
    ? '号码暂时取不到，稍后重试'
    : numberHasFilter.value
      ? '没有符合条件的号码，换个条件试试'
      : '还没有号码'
)

async function fetchNumbers() {
  numberLoading.value = true
  numberLoadError.value = false
  try {
    const res = await pageNumbers({ ...numberQuery })
    numbers.value = res.data?.list ?? []
    numberTotal.value = res.data?.total ?? 0
  } catch (e) {
    numbers.value = []
    numberTotal.value = 0
    numberLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    numberLoading.value = false
  }
}

function searchNumbers() {
  numberQuery.pageNum = 1
  fetchNumbers()
}

function resetNumberQuery() {
  numberQuery.phone = ''
  numberQuery.type = undefined
  numberQuery.enabled = undefined
  numberQuery.pageNum = 1
  fetchNumbers()
}

function onNumberTableChange(page: { current?: number; pageSize?: number }) {
  numberQuery.pageNum = page.current ?? 1
  numberQuery.pageSize = page.pageSize ?? 20
  fetchNumbers()
}

const numberFormVisible = ref(false)
const numberFormLoading = ref(false)
const editingNumberId = ref<Id | null>(null)
const numberForm = reactive<CallNumber>({ phone: '', type: 1, area: '', enabled: true })

function openNumberCreate() {
  editingNumberId.value = null
  resetFieldErrors()
  Object.assign(numberForm, { phone: '', type: 1, area: '', enabled: true })
  numberFormVisible.value = true
}

function openNumberEdit(record: CallNumber) {
  editingNumberId.value = record.id ?? null
  Object.assign(numberForm, {
    phone: record.phone,
    type: record.type ?? 1,
    area: record.area ?? '',
    enabled: record.enabled !== false
  })
  numberFormVisible.value = true
}

async function submitNumber() {
  if (!numberForm.phone?.trim()) return failField('phone', '号码不能为空')
  resetFieldErrors()
  numberFormLoading.value = true
  try {
    if (editingNumberId.value) {
      await updateNumber({ ...numberForm, id: editingNumberId.value })
    } else {
      await createNumber({ ...numberForm })
    }
    message.success(editingNumberId.value ? '已更新' : '已新增')
    numberFormVisible.value = false
    fetchNumbers()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    numberFormLoading.value = false
  }
}

async function toggleNumber(record: CallNumber, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeNumberEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchNumbers()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemoveNumber(record: CallNumber) {
  confirmAction({
    title: '删除号码',
    okText: '删除',
    content: `确认删除「${record.phone}」？该号码会从所有号码池中移除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeNumber(record.id as Id)
        message.success(`已删除号码 ${record.phone}`)
        fetchNumbers()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* =============================== 号码池 =============================== */
const poolLoading = ref(false)
/** 接口失败不当作"没有号码池" */
const poolLoadError = ref(false)
const pools = ref<NumberPool[]>([])
const poolTotal = ref(0)
const poolQuery = reactive({
  name: '',
  type: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const poolColumns = [
  { title: '号码池名称', dataIndex: 'name', ellipsis: true },
  { title: '取号策略', key: 'type' },
  { title: '描述', dataIndex: 'description', ellipsis: true },
  { title: '启用', key: 'enabled' },
  { title: '操作', key: 'action', width: 220 }
]

const poolPagination = computed(() => ({
  current: poolQuery.pageNum,
  pageSize: poolQuery.pageSize,
  total: poolTotal.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const poolHasFilter = computed(
  () => Boolean(poolQuery.name || poolQuery.type != null || poolQuery.enabled != null)
)

const poolEmptyText = computed(() =>
  poolLoadError.value
    ? '号码池暂时取不到，稍后重试'
    : poolHasFilter.value
      ? '没有符合条件的号码池，换个条件试试'
      : '还没有号码池'
)

async function fetchPools() {
  poolLoading.value = true
  poolLoadError.value = false
  try {
    const res = await pageNumberPools({ ...poolQuery })
    pools.value = res.data?.list ?? []
    poolTotal.value = res.data?.total ?? 0
  } catch (e) {
    pools.value = []
    poolTotal.value = 0
    poolLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    poolLoading.value = false
  }
}

function searchPools() {
  poolQuery.pageNum = 1
  fetchPools()
}

function resetPoolQuery() {
  poolQuery.name = ''
  poolQuery.type = undefined
  poolQuery.enabled = undefined
  poolQuery.pageNum = 1
  fetchPools()
}

function onPoolTableChange(page: { current?: number; pageSize?: number }) {
  poolQuery.pageNum = page.current ?? 1
  poolQuery.pageSize = page.pageSize ?? 20
  fetchPools()
}

function handleMobileNumberPage(page: number) {
  numberQuery.pageNum = page
  fetchNumbers()
}

function handleMobilePoolPage(page: number) {
  poolQuery.pageNum = page
  fetchPools()
}

const poolFormVisible = ref(false)
const poolFormLoading = ref(false)
const editingPoolId = ref<Id | null>(null)
const poolForm = reactive<NumberPool>({ name: '', type: 1, description: '', enabled: true })

function openPoolCreate() {
  editingPoolId.value = null
  resetFieldErrors()
  Object.assign(poolForm, { name: '', type: 1, description: '', enabled: true })
  poolFormVisible.value = true
}

function openPoolEdit(record: NumberPool) {
  editingPoolId.value = record.id ?? null
  resetFieldErrors()
  Object.assign(poolForm, {
    name: record.name,
    type: record.type ?? 1,
    description: record.description ?? '',
    enabled: record.enabled !== false
  })
  poolFormVisible.value = true
}

async function submitPool() {
  if (!poolForm.name?.trim()) return failField('name', '号码池名称不能为空')
  resetFieldErrors()
  poolFormLoading.value = true
  try {
    if (editingPoolId.value) {
      await updateNumberPool({ ...poolForm, id: editingPoolId.value })
    } else {
      await createNumberPool({ ...poolForm })
    }
    message.success(editingPoolId.value ? '已更新' : '已新增')
    poolFormVisible.value = false
    fetchPools()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    poolFormLoading.value = false
  }
}

async function togglePool(record: NumberPool, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeNumberPoolEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchPools()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemovePool(record: NumberPool) {
  confirmAction({
    title: '删除号码池',
    okText: '删除',
    content: `确认删除「${record.name}」？池内号码关系会一并清理。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeNumberPool(record.id as Id)
        message.success(`已删除号码池 ${record.name}`)
        fetchPools()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ---------------------------- 号码池成员 ---------------------------- */
const membersVisible = ref(false)
const membersLoading = ref(false)
const currentPool = ref<NumberPool | null>(null)
const members = ref<NumberPoolRel[]>([])
const options = ref<CallNumber[]>([])
const selectedIds = ref<Id[]>([])
/** 号码 -> 权重。重新打开抽屉时从已有分配回填，保存时按勾选顺序提交，避免覆盖掉用户设过的权重 */
const weightMap = reactive<Record<Id, number>>({})

const memberColumns = [
  { title: '号码', dataIndex: 'phone' },
  { title: '类型', key: 'type' },
  { title: '权重', key: 'weight' },
  { title: '操作', key: 'action', width: 80 }
]

async function openMembers(record: NumberPool) {
  currentPool.value = record
  membersVisible.value = true
  selectedIds.value = []
  await Promise.all([loadMembers(), loadNumberOptions()])
}

async function loadMembers() {
  if (!currentPool.value?.id) return
  const poolId = currentPool.value.id
  membersLoading.value = true
  try {
    const res = await listNumberPoolNumbers(poolId)
    members.value = res.data ?? []
    selectedIds.value = members.value.map((item) => item.numberId)
    members.value.forEach((item) => {
      weightMap[item.numberId] = normalizeWeight(item.weight)
    })
  } catch (e) {
    members.value = []
    message.error(getErrorMessage(e))
  } finally {
    membersLoading.value = false
  }
}

/** 权重只允许 1-100 的整数，后端同样会校验 */
function normalizeWeight(value?: number | null) {
  if (!value || value < 1) return 1
  if (value > 100) return 100
  return Math.floor(value)
}

/** 分页拉全量启用号码：单页 200 条会漏号，这里按 total 翻页直到取完 */
async function loadNumberOptions() {
  const pageSize = 200
  const maxPages = 50
  const all: CallNumber[] = []
  try {
    for (let pageNum = 1; pageNum <= maxPages; pageNum++) {
      const res = await pageNumbers({ pageNum, pageSize, enabled: true })
      const list = res.data?.list ?? []
      all.push(...list)
      const total = res.data?.total ?? all.length
      if (list.length < pageSize || all.length >= total) break
    }
    options.value = all
  } catch (e) {
    options.value = []
    message.error(getErrorMessage(e))
  }
}

async function saveMembers() {
  if (!currentPool.value?.id) return
  try {
    await assignNumberPoolNumbers(
      currentPool.value.id,
      selectedIds.value.map((numberId) => ({ numberId, weight: normalizeWeight(weightMap[numberId]) }))
    )
    message.success('已保存号码分配')
    await loadMembers()
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function deleteMember(item: NumberPoolRel) {
  const pool = currentPool.value
  const poolId = pool?.id
  if (!pool || poolId === undefined) return
  confirmAction({
    title: '移出号码池',
    content: `确认把 ${item.phone || '该号码'} 移出「${pool.name}」？移出后不再参与这个池的分配。`,
    okText: '移出',
    onOk: async () => {
      try {
        await removeNumberPoolNumber(poolId, item.numberId)
        delete weightMap[item.numberId]
        message.success('已移出号码池')
        await loadMembers()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function onTabChange(key: string | number) {
  if (key === 'number') fetchNumbers()
  if (key === 'pool') fetchPools()
}

/** 按池策略取一个号，验证随机/轮询是否按预期轮转 */
async function tryNextNumber() {
  if (!currentPool.value?.id) return
  try {
    const res = await nextNumberFromPool(currentPool.value.id)
    message.success(`取到号码：${res.data?.phone ?? '—'}`)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

onMounted(fetchNumbers)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <a-tabs v-model:activeKey="activeTab" @change="onTabChange">
        <a-tab-pane key="number" tab="号码">
          <div class="toolbar">
            <div class="xf-field">
              <span class="xf-field__label">号码</span>
              <a-input class="xf-w-150" v-model:value="numberQuery.phone" allow-clear placeholder="全部" />
            </div>
            <div class="xf-field">
              <span class="xf-field__label">类型</span>
              <a-select class="xf-w-120"
                v-model:value="numberQuery.type"
                allow-clear
                placeholder="全部"
                :options="NUMBER_TYPE_OPTIONS"
              />
            </div>
            <div class="xf-field">
              <span class="xf-field__label">状态</span>
              <a-select class="xf-w-110"
                v-model:value="numberQuery.enabled"
                allow-clear
                placeholder="全部"
                :options="[
                  { label: '启用', value: true },
                  { label: '停用', value: false }
                ]"
              />
            </div>
            <a-button type="primary" @click="searchNumbers">查询</a-button>
            <a-button @click="resetNumberQuery">
              <ReloadOutlined />
              重置
            </a-button>
            <div class="toolbar__right">
              <a-button type="primary" @click="openNumberCreate">
                <PlusOutlined />
                新建号码
              </a-button>
            </div>
          </div>

          <a-table
            v-if="!isMobile"
            :columns="numberColumns"
            :data-source="numbers"
            :loading="numberLoading"
            :pagination="numberPagination"
            row-key="id"
            size="small"
            @change="onNumberTableChange"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'type'">
                {{ NUMBER_TYPE_OPTIONS.find((item) => item.value === record.type)?.label || '主叫显号' }}
              </template>
              <template v-else-if="column.key === 'enabled'">
                <a-switch
                  :checked="record.enabled !== false"
                  checked-children="启用"
                  un-checked-children="停用"
                  size="small"
                  @change="(checked: boolean) => toggleNumber(record, checked)"
                />
              </template>
              <template v-else-if="column.key === 'action'">
                <div class="action-cell">
                  <a @click="openNumberEdit(record)">编辑</a>
                  <a class="danger-link" @click="confirmRemoveNumber(record)">删除</a>
                </div>
              </template>
            </template>
            <template #emptyText>
              <EmptyState :description="numberEmptyText">
                <template #action>
                  <a-button v-if="numberLoadError" type="link" @click="fetchNumbers">重新加载</a-button>
                  <a-button v-else-if="numberHasFilter" type="link" @click="resetNumberQuery">清空筛选</a-button>
                  <a-button v-else type="primary" @click="openNumberCreate">新建号码</a-button>
                </template>
              </EmptyState>
            </template>
          </a-table>

          <template v-else>
          <MobileCardList
            :items="numbers"
            :loading="numberLoading"
            :empty-description="numberEmptyText"
          >
            <template #empty-action>
              <a-button v-if="numberLoadError" size="small" @click="fetchNumbers">重新加载</a-button>
              <a-button v-else-if="numberHasFilter" size="small" @click="resetNumberQuery">清空筛选</a-button>
            </template>
            <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.phone }}</div>
                    <div class="xf-mcard__sub">{{ NUMBER_TYPE_OPTIONS.find((opt) => opt.value === item.type)?.label || '主叫显号' }}</div>
                  </div>
                  <a-switch
                    :checked="item.enabled !== false"
                    checked-children="启用"
                    un-checked-children="停用"
                    size="small"
                    @change="(checked: boolean) => toggleNumber(item, checked)"
                  />
                </div>
                <div class="xf-mcard__rows">
                  <div class="xf-mcard__row">
                    <label>归属地</label>
                    <span>{{ item.area || '—' }}</span>
                  </div>
                </div>
                <div class="xf-mcard__actions">
                  <a @click="openNumberEdit(item)">编辑</a>
                  <a class="danger-link" @click="confirmRemoveNumber(item)">删除</a>
                </div>
              </template>
            </MobileCardList>
            <MobilePager
              :page-num="numberQuery.pageNum"
              :page-size="numberQuery.pageSize"
              :total="numberTotal"
              @change="handleMobileNumberPage"
            />
          </template>
        </a-tab-pane>

        <a-tab-pane key="pool" tab="号码池">
          <div class="toolbar">
            <div class="xf-field">
              <span class="xf-field__label">号码池</span>
              <a-input class="xf-w-160" v-model:value="poolQuery.name" allow-clear placeholder="全部" />
            </div>
            <div class="xf-field">
              <span class="xf-field__label">策略</span>
              <a-select class="xf-w-120"
                v-model:value="poolQuery.type"
                allow-clear
                placeholder="全部"
                :options="NUMBER_POOL_TYPE_OPTIONS"
              />
            </div>
            <div class="xf-field">
              <span class="xf-field__label">状态</span>
              <a-select class="xf-w-110"
                v-model:value="poolQuery.enabled"
                allow-clear
                placeholder="全部"
                :options="[
                  { label: '启用', value: true },
                  { label: '停用', value: false }
                ]"
              />
            </div>
            <a-button type="primary" @click="searchPools">查询</a-button>
            <a-button @click="resetPoolQuery">
              <ReloadOutlined />
              重置
            </a-button>
            <div class="toolbar__right">
              <a-button type="primary" @click="openPoolCreate">
                <PlusOutlined />
                新建号码池
              </a-button>
            </div>
          </div>

          <a-table
            v-if="!isMobile"
            :columns="poolColumns"
            :data-source="pools"
            :loading="poolLoading"
            :pagination="poolPagination"
            row-key="id"
            size="small"
            @change="onPoolTableChange"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'type'">
                {{ NUMBER_POOL_TYPE_OPTIONS.find((item) => item.value === record.type)?.label || '随机' }}
              </template>
              <template v-else-if="column.key === 'enabled'">
                <a-switch
                  :checked="record.enabled !== false"
                  checked-children="启用"
                  un-checked-children="停用"
                  size="small"
                  @change="(checked: boolean) => togglePool(record, checked)"
                />
              </template>
            <template v-else-if="column.key === 'action'">
              <div class="action-cell">
                <a @click="openPoolEdit(record)">编辑</a>
                <a-dropdown :trigger="['click']">
                  <a @click.prevent>更多</a>
                  <template #overlay>
                    <a-menu>
                      <a-menu-item key="members" @click="openMembers(record)">
                        <UnorderedListOutlined />
                        号码
                      </a-menu-item>
                    </a-menu>
                  </template>
                </a-dropdown>
                <a class="danger-link" @click="confirmRemovePool(record)">删除</a>
              </div>
            </template>
            </template>
            <template #emptyText>
              <EmptyState :description="poolEmptyText">
                <template #action>
                  <a-button v-if="poolLoadError" type="link" @click="fetchPools">重新加载</a-button>
                  <a-button v-else-if="poolHasFilter" type="link" @click="resetPoolQuery">清空筛选</a-button>
                  <a-button v-else type="primary" @click="openPoolCreate">新建号码池</a-button>
                </template>
              </EmptyState>
            </template>
          </a-table>

          <template v-else>
          <MobileCardList
            :items="pools"
            :loading="poolLoading"
            :empty-description="poolEmptyText"
          >
            <template #empty-action>
              <a-button v-if="poolLoadError" size="small" @click="fetchPools">重新加载</a-button>
              <a-button v-else-if="poolHasFilter" size="small" @click="resetPoolQuery">清空筛选</a-button>
            </template>
            <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.name }}</div>
                    <div class="xf-mcard__sub">{{ NUMBER_POOL_TYPE_OPTIONS.find((opt) => opt.value === item.type)?.label || '随机' }}</div>
                  </div>
                  <a-switch
                    :checked="item.enabled !== false"
                    checked-children="启用"
                    un-checked-children="停用"
                    size="small"
                    @change="(checked: boolean) => togglePool(item, checked)"
                  />
                </div>
                <div class="xf-mcard__rows">
                  <div class="xf-mcard__row xf-mcard__row--full">
                    <label>描述</label>
                    <span>{{ item.description || '—' }}</span>
                  </div>
                </div>
                <div class="xf-mcard__actions">
                  <a @click="openPoolEdit(item)">编辑</a>
                  <a-dropdown :trigger="['click']" placement="topRight">
                    <a @click.prevent>更多</a>
                    <template #overlay>
                      <a-menu>
                        <a-menu-item key="members" @click="openMembers(item)">号码</a-menu-item>
                      </a-menu>
                    </template>
                  </a-dropdown>
                  <a class="danger-link" @click="confirmRemovePool(item)">删除</a>
                </div>
              </template>
            </MobileCardList>
            <MobilePager
              :page-num="poolQuery.pageNum"
              :page-size="poolQuery.pageSize"
              :total="poolTotal"
              @change="handleMobilePoolPage"
            />
          </template>
        </a-tab-pane>
      </a-tabs>
    </div>

    <a-modal
      v-model:open="numberFormVisible"
      :title="editingNumberId ? '编辑号码' : '新建号码'"
      :confirm-loading="numberFormLoading"
      width="640px"
      ok-text="保存"
      @ok="submitNumber"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="号码"
              required
              :validate-status="fieldStatus('phone')"
              :help="fieldHelp('phone')"
            >
              <a-input v-model:value="numberForm.phone" placeholder="如 01088886666" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="号码类型">
              <a-select v-model:value="numberForm.type" :options="NUMBER_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="归属地">
              <a-input v-model:value="numberForm.area" placeholder="如 北京" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="启用">
              <a-switch v-model:checked="numberForm.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="poolFormVisible"
      :title="editingPoolId ? '编辑号码池' : '新建号码池'"
      :confirm-loading="poolFormLoading"
      width="640px"
      ok-text="保存"
      @ok="submitPool"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="号码池名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="poolForm.name" placeholder="如 北京外呼主叫池" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="取号策略">
              <a-select v-model:value="poolForm.type" :options="NUMBER_POOL_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="描述">
              <a-textarea v-model:value="poolForm.description" :rows="2" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="启用">
              <a-switch v-model:checked="poolForm.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <a-drawer
      v-model:open="membersVisible"
      :title="`号码分配 · ${currentPool?.name || ''}`"
      :width="isMobile ? '100%' : 640"
    >
      <div class="members">
        <div class="members__hint">
          勾选即加入该池，权重可在下表逐条调整（1-100，越大被抽中概率越高）；保存按覆盖式写入，取消勾选会被移出。
        </div>
        <a-select class="xf-w-full"
          v-model:value="selectedIds"
          mode="multiple"
          allow-clear
          placeholder="选择号码"
          option-filter-prop="label"

          :options="
            options.filter((item) => item.id != null).map((item) => ({
              label: `${item.phone}${item.area ? ' · ' + item.area : ''}`,
              value: item.id as Id
            }))
          "
        />
        <div class="members__actions">
          <a-button type="primary" @click="saveMembers">保存分配</a-button>
          <a-button :loading="membersLoading" @click="loadMembers">刷新</a-button>
          <a-button @click="tryNextNumber">测试取号</a-button>
        </div>

        <a-table
          :columns="memberColumns"
          :data-source="members"
          :loading="membersLoading"
          :pagination="false"
          row-key="numberId"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'type'">
              {{ NUMBER_TYPE_OPTIONS.find((item) => item.value === record.type)?.label || '主叫显号' }}
            </template>
            <template v-else-if="column.key === 'weight'">
              <a-input-number class="xf-w-90"
                v-model:value="weightMap[record.numberId]"
                :min="1"
                :max="100"
                :precision="0"
                size="small"

              />
            </template>
            <template v-else-if="column.key === 'action'">
              <a class="danger" @click="deleteMember(record)">移出</a>
            </template>
          </template>
          <template #emptyText>
            <EmptyState description="该号码池还没有号码" />
          </template>
        </a-table>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  &__right {
    margin-left: auto;
  }
}

.danger,
.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.members__hint {
  margin-bottom: var(--xf-gap);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.members__actions {
  display: flex;
  gap: var(--xf-gap);
  margin: var(--xf-gap-md) 0;
}
</style>