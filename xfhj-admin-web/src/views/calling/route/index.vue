<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, QuestionCircleOutlined, ReloadOutlined, ThunderboltOutlined } from '@ant-design/icons-vue'
import {
  ROUTE_DIRECTION_OPTIONS,
  ROUTE_TARGET_OPTIONS,
  ROUTE_TARGET_SELECT_TYPES,
  changeRouteEnabled,
  createRoute,
  matchRoute,
  pageRoutes,
  removeRoute,
  updateRoute,
  type CallRoute
} from '@/apis/route'
import { listSchedules, type CallSchedule } from '@/apis/schedule'
import { pageSeats, type Seat } from '@/apis/seat'
import { listSkillGroups, type SkillGroup } from '@/apis/skill'
import { listVoiceFiles, voiceList, type VoiceFile } from '@/apis/voice'
import { listTrunks, type CallTrunk } from '@/apis/trunk'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"还没有路由" */
const loadError = ref(false)
const list = ref<CallRoute[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「路由号码/生效日程/优先级」，名称与目标加省略号 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出路由列表 */
const filtersOpen = ref(false)
const query = reactive({
  name: '',
  routeNum: '',
  type: undefined as number | undefined,
  routeType: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const schedules = ref<CallSchedule[]>([])
const seats = ref<Seat[]>([])
const skills = ref<SkillGroup[]>([])
const voices = ref<VoiceFile[]>([])
const trunks = ref<CallTrunk[]>([])

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '路由名称', dataIndex: 'name', width: 150, ellipsis: true },
        { title: '方向', key: 'type', width: 80 },
        { title: '目标', key: 'target', width: 160, ellipsis: true },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '操作', key: 'action', width: 140 }
      ]
    : [
        { title: '路由名称', dataIndex: 'name', ellipsis: true },
        { title: '路由号码', key: 'routeNum' },
        { title: '方向', key: 'type' },
        { title: '目标', key: 'target', ellipsis: true },
        { title: '生效日程', key: 'schedule' },
        { title: '优先级', dataIndex: 'level', width: 90, align: 'right' },
        { title: '启用', key: 'enabled' },
        { title: '操作', key: 'action', width: 150 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasFilter = computed(
  () =>
    Boolean(query.name.trim()) ||
    Boolean(query.routeNum.trim()) ||
    query.type !== undefined ||
    query.routeType !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '路由列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有路由，换个条件再试'
      : '还没有路由，号码进来后没规则就走不通'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageRoutes({ ...query })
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

async function fetchOptions() {
  try {
    const [scheduleRes, skillRes, voiceRes, seatRes, trunkRes] = await Promise.all([
      listSchedules(),
      listSkillGroups(),
      listVoiceFiles(),
      pageSeats({ pageNum: 1, pageSize: 200 }),
      listTrunks()
    ])
    schedules.value = scheduleRes.data ?? []
    skills.value = skillRes.data ?? []
    voices.value = voiceList(voiceRes.data)
    seats.value = seatRes.data?.list ?? []
    trunks.value = (trunkRes.data ?? []).filter(
      (item) => item.trunkType === 2 || item.trunkType === 3 || item.trunkType === undefined
    )
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.routeNum = ''
  query.type = undefined
  query.routeType = undefined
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
const editingId = ref<Id | null>(null)
const form = reactive<CallRoute>({
  name: '',
  routeNum: '',
  type: 1,
  level: 5,
  scheduleId: undefined,
  routeType: 4,
  routeValue: '',
  description: '',
  enabled: true
})

const needSelectTarget = computed(() => ROUTE_TARGET_SELECT_TYPES.includes(form.routeType ?? 4))

const targetValueOptions = computed(() => {
  switch (form.routeType) {
    case 1:
      return seats.value.map((item) => ({
        label: `${item.name}（${item.extension || '未绑定分机'}）`,
        value: String(item.id)
      }))
    case 4:
      return skills.value.map((item) => ({ label: item.name, value: String(item.id) }))
    case 5:
      return voices.value.map((item) => ({ label: item.name, value: String(item.id) }))
    case 2:
      return trunks.value.map((item) => ({
        label: `${item.name}（${item.endpoint}）`,
        value: item.endpoint ?? ''
      }))
    default:
      return []
  }
})

const targetPlaceholder = computed(() => {
  switch (form.routeType) {
    case 3:
      return 'SIP 地址，如 sip:1001@192.168.1.10'
    case 6:
      return 'IVR 流程编码'
    default:
      return '请选择'
  }
})

function onRouteTypeChange() {
  form.routeValue = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  Object.assign(form, {
    name: '',
    routeNum: '',
    type: 1,
    level: 5,
    scheduleId: undefined,
    routeType: 4,
    routeValue: '',
    description: '',
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: CallRoute) {
  editingId.value = record.id ?? null
  resetFieldErrors()
  Object.assign(form, {
    name: record.name,
    routeNum: record.routeNum,
    type: record.type ?? 1,
    level: record.level ?? 0,
    scheduleId: record.scheduleId,
    routeType: record.routeType ?? 4,
    routeValue: record.routeValue,
    description: record.description ?? '',
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

async function submit() {
  if (!form.name?.trim()) return failField('name', '路由名称不能为空')
  if (!form.routeNum?.trim()) return failField('routeNum', '路由号码不能为空')
  if (!form.routeValue?.trim()) return failField('routeValue', '路由目标值不能为空')
  if (form.routeType === 2 && form.type !== 2) {
    return failField('type', '外呼线路只能用于呼出路由，请把方向改成呼出')
  }
  resetFieldErrors()

  formLoading.value = true
  try {
    // scheduleId 清空时必须显式发 null，否则 JSON 序列化会丢掉字段，后端无法区分“不限时间”和“没传”
    const payload = { ...form, scheduleId: form.scheduleId ?? null }
    if (editingId.value) {
      await updateRoute({ ...payload, id: editingId.value })
    } else {
      await createRoute(payload)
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

async function toggle(record: CallRoute, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeRouteEnabled(record.id, enabled)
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

function confirmRemove(record: CallRoute) {
  confirmAction({
    title: '删除路由',
    okText: '删除',
    content: `确认删除「${record.name}」？该号码后续将走兜底路由。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeRoute(record.id!)
        message.success(`已删除路由 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* 匹配试算 */
const matchVisible = ref(false)
const matchLoading = ref(false)
const matchForm = reactive({ number: '', type: 1 })
const matchResult = ref<CallRoute | null>(null)
const matchDone = ref(false)

function openMatch() {
  resetFieldErrors()
  matchForm.number = ''
  matchForm.type = 1
  matchResult.value = null
  matchDone.value = false
  matchVisible.value = true
}

async function runMatch() {
  if (!matchForm.number.trim()) return failField('number', '请输入号码')
  matchLoading.value = true
  try {
    const res = await matchRoute(matchForm.number.trim(), matchForm.type)
    matchResult.value = res.data ?? null
    matchDone.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    matchLoading.value = false
  }
}

function directionLabel(value?: number) {
  return ROUTE_DIRECTION_OPTIONS.find((item) => item.value === value)?.label ?? '呼入'
}

function targetTypeLabel(value?: number) {
  return ROUTE_TARGET_OPTIONS.find((item) => item.value === value)?.label ?? '技能组'
}

function targetValueLabel(record: CallRoute) {
  const value = record.routeValue
  if (record.routeType === 1) {
    const seat = seats.value.find((item) => String(item.id) === value)
    return seat ? `${seat.name}（${value}）` : value
  }
  if (record.routeType === 4) {
    const skill = skills.value.find((item) => String(item.id) === value)
    return skill ? skill.name : value
  }
  if (record.routeType === 5) {
    const voice = voices.value.find((item) => String(item.id) === value)
    return voice ? voice.name : value
  }
  if (record.routeType === 2) {
    const trunk = trunks.value.find((item) => item.endpoint === value)
    return trunk ? `${trunk.name}（${value}）` : value
  }
  return value
}

function scheduleLabel(id?: Id | null) {
  if (!id) return '不限'
  return schedules.value.find((item) => item.id === id)?.name ?? `#${id}`
}

onMounted(() => {
  fetchList()
  fetchOptions()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <a-tooltip title="路由号码支持正则（如 010.*、138[0-9]{8}），整个号码匹配才算命中；同一方向下按优先级从高到低取第一条，日程不在生效时段会跳过。坐席、技能组、放音的目标值填对应对象 ID，保存时会校验存在且已启用。">
            <a-button type="text" shape="circle" aria-label="路由说明">
              <QuestionCircleOutlined />
            </a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">路由名称</span>
            <a-input class="xf-w-170" v-model:value="query.name" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">路由号码</span>
            <a-input class="xf-w-170" v-model:value="query.routeNum" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">方向</span>
            <a-select class="xf-w-120"
              v-model:value="query.type"
              allow-clear
              placeholder="全部"
              :options="ROUTE_DIRECTION_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">目标类型</span>
            <a-select class="xf-w-140"
              v-model:value="query.routeType"
              allow-clear
              placeholder="全部"
              :options="ROUTE_TARGET_OPTIONS"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-120"
              v-model:value="query.enabled"
              allow-clear
              placeholder="全部"
              :options="[
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">查询</a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button @click="openMatch">
            <ThunderboltOutlined />
            {{ isMobile ? '试算' : '匹配试算' }}
          </a-button>
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建路由' }}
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
          <template v-if="column.key === 'routeNum'">
            <a-typography-text code>{{ record.routeNum }}</a-typography-text>
          </template>
          <template v-else-if="column.key === 'type'">
            <a-tag :color="record.type === 2 ? 'orange' : 'blue'">{{ directionLabel(record.type) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'target'">
            <a-tag>{{ targetTypeLabel(record.routeType) }}</a-tag>
            {{ targetValueLabel(record) }}
          </template>
          <template v-else-if="column.key === 'schedule'">
            {{ scheduleLabel(record.scheduleId) }}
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
            <div class="action-cell">
              <a @click="openEdit(record)">编辑</a>
              <a class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建路由</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ item.routeNum }}</div>
              </div>
              <a-space direction="vertical" align="end" :size="4">
                <a-tag :color="item.type === 2 ? 'orange' : 'blue'">{{ directionLabel(item.type) }}</a-tag>
                <a-switch
                  :checked="item.enabled !== false"
                  checked-children="启用"
                  un-checked-children="停用"
                  size="small"
                  @change="(checked: boolean) => toggle(item, checked)"
                />
              </a-space>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>目标</label>
                <span>{{ targetTypeLabel(item.routeType) }} {{ targetValueLabel(item) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>日程</label>
                <span>{{ scheduleLabel(item.scheduleId) }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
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
      :title="editingId ? '编辑路由' : '新建路由'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="路由名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" placeholder="如 客服总机" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="路由号码（支持正则）"
              required
              :validate-status="fieldStatus('routeNum')"
              :help="fieldHelp('routeNum')"
            >
              <a-input v-model:value="form.routeNum" placeholder="如 400.* 或 138[0-9]{8}" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item
              label="方向"
              :validate-status="fieldStatus('type')"
              :help="fieldHelp('type')"
            >
              <a-select v-model:value="form.type" :options="ROUTE_DIRECTION_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="优先级" extra="0-10，越大越先匹配">
              <a-input-number class="xf-w-full" v-model:value="form.level" :min="0" :max="10" :precision="0" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="生效日程" extra="为空表示不限时间">
              <a-select
                v-model:value="form.scheduleId"
                allow-clear
                placeholder="不限"
                :options="schedules.map((item) => ({ label: item.name, value: item.id }))"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="目标类型">
              <a-select v-model:value="form.routeType" :options="ROUTE_TARGET_OPTIONS" @change="onRouteTypeChange" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="目标值"
              required
              :validate-status="fieldStatus('routeValue')"
              :help="fieldHelp('routeValue')"
            >
              <a-select
                v-if="needSelectTarget"
                v-model:value="form.routeValue"
                show-search
                option-filter-prop="label"
                :placeholder="targetPlaceholder"
                :options="targetValueOptions"
              />
              <a-input v-else v-model:value="form.routeValue" :placeholder="targetPlaceholder" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="描述">
              <a-textarea v-model:value="form.description" :rows="2" placeholder="用途说明，便于交接" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>

    <a-modal v-model:open="matchVisible" title="匹配试算" :footer="null" width="640px">
      <a-form layout="vertical">
        <a-row :gutter="12">
          <a-col :span="14">
            <a-form-item label="号码" :validate-status="fieldStatus('number')" :help="fieldHelp('number')">
              <a-input v-model:value="matchForm.number" placeholder="输入主叫或被叫号码" @press-enter="runMatch" />
            </a-form-item>
          </a-col>
          <a-col :span="10">
            <a-form-item label="方向">
              <a-select v-model:value="matchForm.type" :options="ROUTE_DIRECTION_OPTIONS" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-button type="primary" block :loading="matchLoading" @click="runMatch">开始匹配</a-button>

        <a-descriptions v-if="matchDone && matchResult" bordered size="small" :column="1" class="xf-mt-md">
          <a-descriptions-item label="命中路由">{{ matchResult.name }}</a-descriptions-item>
          <a-descriptions-item label="路由号码">{{ matchResult.routeNum }}</a-descriptions-item>
          <a-descriptions-item label="目标">
            {{ targetTypeLabel(matchResult.routeType) }} / {{ targetValueLabel(matchResult) }}
          </a-descriptions-item>
          <a-descriptions-item label="日程">{{ scheduleLabel(matchResult.scheduleId) }}</a-descriptions-item>
        </a-descriptions>
        <EmptyState
          v-else-if="matchDone"
          compact
          description="没有命中任何生效中的路由"
          class="xf-mt-md"
        />
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
    display: flex;
    gap: var(--xf-gap);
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
</style>