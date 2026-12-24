<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, QuestionFilled, Refresh, Lightning } from '@element-plus/icons-vue'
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
import { xfTagType } from '@/consts/status'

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


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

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
          <el-tooltip content="路由号码支持正则（如 010.*、138[0-9]{8}），整个号码匹配才算命中；同一方向下按优先级从高到低取第一条，日程不在生效时段会跳过。坐席、技能组、放音的目标值填对应对象 ID，保存时会校验存在且已启用。">
            <el-button type="text" circle aria-label="路由说明">
              <QuestionFilled />
            </el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">路由名称</span>
            <el-input class="xf-w-170" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">路由号码</span>
            <el-input class="xf-w-170" v-model="query.routeNum" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">方向</span>
            <el-select class="xf-w-120"
 v-model="query.type"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in ROUTE_DIRECTION_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">目标类型</span>
            <el-select class="xf-w-140"
 v-model="query.routeType"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in ROUTE_TARGET_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-120"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button @click="openMatch">
            <Lightning />
            {{ isMobile ? '试算' : '匹配试算' }}
          </el-button>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建路由' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="路由名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="方向" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 2 ? 'orange' : 'blue')">{{ directionLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="目标" width="160" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tag>{{ targetTypeLabel(row.routeType) }}</el-tag>
        {{ targetValueLabel(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggle(row, checked)"
        inline-prompt />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="140">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="路由名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="路由号码">
        <template #default="{ row }">
        <code class="xf-code">{{ row.routeNum }}</code>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="方向">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 2 ? 'orange' : 'blue')">{{ directionLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="目标" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tag>{{ targetTypeLabel(row.routeType) }}</el-tag>
        {{ targetValueLabel(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="生效日程">
        <template #default="{ row }">
        {{ scheduleLabel(row.scheduleId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="level" label="优先级" width="90" align="right">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggle(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建路由</el-button>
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
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ item.routeNum }}</div>
              </div>
              <el-space direction="vertical" align="end" :size="4">
                <el-tag :type="xfTagType(item.type === 2 ? 'orange' : 'blue')">{{ directionLabel(item.type) }}</el-tag>
                <el-switch
                  :model-value="item.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
                  @change="(checked: boolean) => toggle(item, checked)"
                />
              </el-space>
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

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑路由' : '新建路由'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="路由名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" placeholder="如 客服总机" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="路由号码（支持正则）"
 required
              
              :error="fieldHelp('routeNum')"
            >
              <el-input v-model="form.routeNum" placeholder="如 400.* 或 138[0-9]{8}" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="方向"
              
              :error="fieldHelp('type')"
            >
              <el-select v-model="form.type"  >
<el-option v-for="(opt, optIdx) in ROUTE_DIRECTION_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="优先级" >
              <el-input-number class="xf-w-full" v-model="form.level" :min="0" :max="10" :precision="0" />
            <div class="form-hint">0-10，越大越先匹配</div>
</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="生效日程" >
              <el-select
 v-model="form.scheduleId"
 clearable
 placeholder="不限"
                
              >
<el-option v-for="(opt, optIdx) in schedules.map((item) => ({ label: item.name, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">为空表示不限时间</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="目标类型">
              <el-select v-model="form.routeType"  @change="onRouteTypeChange" >
<el-option v-for="(opt, optIdx) in ROUTE_TARGET_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="目标值"
 required
              
              :error="fieldHelp('routeValue')"
            >
              <el-select
 v-if="needSelectTarget"
 v-model="form.routeValue"
 filterable
                
                :placeholder="targetPlaceholder"
                
              >
<el-option v-for="(opt, optIdx) in targetValueOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              <el-input v-else v-model="form.routeValue" :placeholder="targetPlaceholder" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="描述">
              <el-input type="textarea" v-model="form.description" :rows="2" placeholder="用途说明，便于交接" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>

    <el-dialog v-model="matchVisible" title="匹配试算"  width="640px">
      <el-form label-position="top">
        <el-row :gutter="12">
          <el-col :span="14">
            <el-form-item label="号码"  :error="fieldHelp('number')">
              <el-input v-model="matchForm.number" placeholder="输入主叫或被叫号码" @keyup.enter="runMatch" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="方向">
              <el-select v-model="matchForm.type"  >
<el-option v-for="(opt, optIdx) in ROUTE_DIRECTION_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-button type="primary" :loading="matchLoading" @click="runMatch" class="xf-w-full" >开始匹配</el-button>

        <el-descriptions v-if="matchDone && matchResult" border size="small" :column="1" class="xf-mt-md">
          <el-descriptions-item label="命中路由">{{ matchResult.name }}</el-descriptions-item>
          <el-descriptions-item label="路由号码">{{ matchResult.routeNum }}</el-descriptions-item>
          <el-descriptions-item label="目标">
            {{ targetTypeLabel(matchResult.routeType) }} / {{ targetValueLabel(matchResult) }}
          </el-descriptions-item>
          <el-descriptions-item label="日程">{{ scheduleLabel(matchResult.scheduleId) }}</el-descriptions-item>
        </el-descriptions>
        <EmptyState
 v-else-if="matchDone"
 compact
 description="没有命中任何生效中的路由"
 class="xf-mt-md"
        />
      </el-form>
    </el-dialog>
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