<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh, List } from '@element-plus/icons-vue'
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

const numberPagination = computed(() => ({
  current: numberQuery.pageNum,
  pageSize: numberQuery.pageSize,
  total: numberTotal.value,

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

function onNumberTableChange(current = 1, pageSize = 20){
  numberQuery.pageNum = current ?? 1
  numberQuery.pageSize = pageSize ?? 20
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

const poolPagination = computed(() => ({
  current: poolQuery.pageNum,
  pageSize: poolQuery.pageSize,
  total: poolTotal.value,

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

function onPoolTableChange(current = 1, pageSize = 20){
  poolQuery.pageNum = current ?? 1
  poolQuery.pageSize = pageSize ?? 20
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
      <el-tabs v-model="activeTab" @change="onTabChange">
        <el-tab-pane name="number" label="号码">
          <div class="toolbar">
            <div class="xf-field">
              <span class="xf-field__label">号码</span>
              <el-input class="xf-w-150" v-model="numberQuery.phone" clearable placeholder="全部" />
            </div>
            <div class="xf-field">
              <span class="xf-field__label">类型</span>
              <el-select class="xf-w-120"
 v-model="numberQuery.type"
 clearable
 placeholder="全部"
                
              >
<el-option v-for="(opt, optIdx) in NUMBER_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </div>
            <div class="xf-field">
              <span class="xf-field__label">状态</span>
              <el-select class="xf-w-110"
 v-model="numberQuery.enabled"
 clearable
 placeholder="全部"
                
              >
<el-option v-for="(opt, optIdx) in [
                  { label: '启用', value: true },
                  { label: '停用', value: false }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </div>
            <el-button type="primary" @click="searchNumbers">查询</el-button>
            <el-button @click="resetNumberQuery">
              <Refresh />
              重置
            </el-button>
            <div class="toolbar__right">
              <el-button type="primary" @click="openNumberCreate">
                <Plus />
                新建号码
              </el-button>
            </div>
          </div>

          <el-table v-if="!isMobile" :data="numbers" v-loading="numberLoading" row-key="id" size="small">
<el-table-column prop="phone" label="号码">
        </el-table-column>
        <el-table-column label="类型">
        <template #default="{ row }">
        {{ NUMBER_TYPE_OPTIONS.find((item) => item.value === row.type)?.label || '主叫显号' }}
        </template>
        </el-table-column>
        <el-table-column prop="area" label="归属地">
        </el-table-column>
        <el-table-column label="启用">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggleNumber(row, checked)"
        inline-prompt />
        </template>
        </el-table-column>
        <el-table-column label="操作" width="180">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openNumberEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemoveNumber(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="numberEmptyText">
        <template #action>
        <el-button v-if="numberLoadError" type="link" @click="fetchNumbers">重新加载</el-button>
        <el-button v-else-if="numberHasFilter" type="link" @click="resetNumberQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openNumberCreate">新建号码</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
          <el-pagination
            :current-page="numberPagination.current"
            :page-size="numberPagination.pageSize"
            :total="numberPagination.total"
            :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
            @change="onNumberTableChange"
          />

          <template v-if="isMobile">
          <MobileCardList
            :items="numbers"
            :loading="numberLoading"
            :empty-description="numberEmptyText"
          >
            <template #empty-action>
              <el-button v-if="numberLoadError" size="small" @click="fetchNumbers">重新加载</el-button>
              <el-button v-else-if="numberHasFilter" size="small" @click="resetNumberQuery">清空筛选</el-button>
            </template>
            <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.phone }}</div>
                    <div class="xf-mcard__sub">{{ NUMBER_TYPE_OPTIONS.find((opt) => opt.value === item.type)?.label || '主叫显号' }}</div>
                  </div>
                  <el-switch
                    :model-value="item.enabled !== false"
                    active-text="启用"
                    inactive-text="停用"
                    size="small"
                    @change="(checked: boolean) => toggleNumber(item, checked)"
                    inline-prompt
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
        </el-tab-pane>

        <el-tab-pane name="pool" label="号码池">
          <div class="toolbar">
            <div class="xf-field">
              <span class="xf-field__label">号码池</span>
              <el-input class="xf-w-160" v-model="poolQuery.name" clearable placeholder="全部" />
            </div>
            <div class="xf-field">
              <span class="xf-field__label">策略</span>
              <el-select class="xf-w-120"
 v-model="poolQuery.type"
 clearable
 placeholder="全部"
                
              >
<el-option v-for="(opt, optIdx) in NUMBER_POOL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </div>
            <div class="xf-field">
              <span class="xf-field__label">状态</span>
              <el-select class="xf-w-110"
 v-model="poolQuery.enabled"
 clearable
 placeholder="全部"
                
              >
<el-option v-for="(opt, optIdx) in [
                  { label: '启用', value: true },
                  { label: '停用', value: false }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </div>
            <el-button type="primary" @click="searchPools">查询</el-button>
            <el-button @click="resetPoolQuery">
              <Refresh />
              重置
            </el-button>
            <div class="toolbar__right">
              <el-button type="primary" @click="openPoolCreate">
                <Plus />
                新建号码池
              </el-button>
            </div>
          </div>

          <el-table v-if="!isMobile" :data="pools" v-loading="poolLoading" row-key="id" size="small">
<el-table-column prop="name" label="号码池名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column label="取号策略">
        <template #default="{ row }">
        {{ NUMBER_POOL_TYPE_OPTIONS.find((item) => item.value === row.type)?.label || '随机' }}
        </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" show-overflow-tooltip>
        </el-table-column>
        <el-table-column label="启用">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => togglePool(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column label="操作" width="220">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openPoolEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="members" @click="openMembers(row)">
        <List />
        号码
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemovePool(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="poolEmptyText">
        <template #action>
        <el-button v-if="poolLoadError" type="link" @click="fetchPools">重新加载</el-button>
        <el-button v-else-if="poolHasFilter" type="link" @click="resetPoolQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openPoolCreate">新建号码池</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
          <el-pagination
            :current-page="poolPagination.current"
            :page-size="poolPagination.pageSize"
            :total="poolPagination.total"
            :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
            @change="onPoolTableChange"
          />

          <template v-if="isMobile">
          <MobileCardList
            :items="pools"
            :loading="poolLoading"
            :empty-description="poolEmptyText"
          >
            <template #empty-action>
              <el-button v-if="poolLoadError" size="small" @click="fetchPools">重新加载</el-button>
              <el-button v-else-if="poolHasFilter" size="small" @click="resetPoolQuery">清空筛选</el-button>
            </template>
            <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.name }}</div>
                    <div class="xf-mcard__sub">{{ NUMBER_POOL_TYPE_OPTIONS.find((opt) => opt.value === item.type)?.label || '随机' }}</div>
                  </div>
                  <el-switch
                    :model-value="item.enabled !== false"
 active-text="启用"
 inactive-text="停用"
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
                  <el-dropdown trigger="click" placement="top-end">
                    <a @click.prevent>更多</a>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item key="members" @click="openMembers(item)">号码</el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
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
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog
 v-model="numberFormVisible"
      :title="editingNumberId ? '编辑号码' : '新建号码'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="号码"
 required
              
              :error="fieldHelp('phone')"
            >
              <el-input v-model="numberForm.phone" placeholder="如 01088886666" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="号码类型">
              <el-select v-model="numberForm.type"  >
<el-option v-for="(opt, optIdx) in NUMBER_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属地">
              <el-input v-model="numberForm.area" placeholder="如 北京" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用">
              <el-switch v-model="numberForm.enabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="numberFormVisible = false">取消</el-button>
          <el-button type="primary" :loading="numberFormLoading" @click="submitNumber">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="poolFormVisible"
      :title        ="editingPoolId ? '编辑号码池' : '新建号码池'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="号码池名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="poolForm.name" placeholder="如 北京外呼主叫池" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="取号策略">
              <el-select v-model="poolForm.type"  >
<el-option v-for="(opt, optIdx) in NUMBER_POOL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="描述">
              <el-input type="textarea" v-model="poolForm.description" :rows="2" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="启用">
              <el-switch v-model="poolForm.enabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="poolFormVisible = false">取消</el-button>
          <el-button type="primary" :loading="poolFormLoading" @click="submitPool">保存</el-button>
        </template>
</el-dialog>

    <el-drawer
 v-model="membersVisible"
      :title="`号码分配 · ${currentPool?.name || ''}`"
      :size="isMobile ? '100%' : 640"
    >
      <div class="members">
        <div class="members__hint">
          勾选即加入该池，权重可在下表逐条调整（1-100，越大被抽中概率越高）；保存按覆盖式写入，取消勾选会被移出。
        </div>
        <el-select class="xf-w-full"
 v-model="selectedIds"
 multiple
 clearable
 placeholder="选择号码"
          

          
        >
<el-option v-for="(opt, optIdx) in 
 options.filter((item) => item.id != null).map((item) => ({
 label: `${item.phone}${item.area ? ' · ' + item.area : ''}`,
 value: item.id as Id
            }))
          " :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <div class="members__actions">
          <el-button type="primary" @click="saveMembers">保存分配</el-button>
          <el-button :loading="membersLoading" @click="loadMembers">刷新</el-button>
          <el-button @click="tryNextNumber">测试取号</el-button>
        </div>

        <el-table :data="members" v-loading="membersLoading" row-key="numberId" size="small">
<el-table-column prop="phone" label="号码">
        </el-table-column>
        <el-table-column label="类型">
        <template #default="{ row }">
        {{ NUMBER_TYPE_OPTIONS.find((item) => item.value === row.type)?.label || '主叫显号' }}
        </template>
        </el-table-column>
        <el-table-column label="权重">
        <template #default="{ row }">
        <el-input-number class="xf-w-90"
 v-model="weightMap[row.numberId]"
        :min="1"
        :max="100"
        :precision="0"
 size="small"
        />
        </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
        <template #default="{ row }">
        <a class="danger" @click="deleteMember(row)">移出</a>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="该号码池还没有号码" />
        </template>
      </el-table>
      </div>
    </el-drawer>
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