<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import {
  assignSkillSeats,
  changeSkillGroupEnabled,
  createSkillGroup,
  listSkillSeats,
  pageSkillGroups,
  removeSkillGroup,
  removeSkillSeat,
  syncSkillGroupToAsterisk,
  updateSkillGroup,
  type SeatSkill,
  type SkillGroup
} from '@/apis/skill'
import { pageSeats, SEAT_STATUS_OPTIONS, type Seat } from '@/apis/seat'
import { listVoiceFiles, voiceList, type VoiceFile } from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { SEAT_STATUS_COLOR, xfTagType } from '@/consts/status'

const STRATEGY_OPTIONS = [
  { label: '随机', value: 0 },
  { label: '轮询', value: 1 },
  { label: '最长空闲', value: 2 },
  { label: '当天最少应答', value: 3 },
  { label: '最长话后时长', value: 4 }
]

const FULL_BUSY_OPTIONS = [
  { label: '排队', value: 0 },
  { label: '溢出', value: 1 },
  { label: '挂机', value: 2 }
]

const OVERFLOW_OPTIONS = [
  { label: '挂机', value: 0 },
  { label: '转 IVR', value: 1 },
  { label: '转技能组', value: 2 },
  { label: '转外线', value: 3 }
]

/**
 * 等待音乐候选：与 PBX 的 musiconhold.conf 已启用类保持一致（default、httpMusic）。
 * 该清单是部署期配置，不是后台可 CRUD 的数据，因此随前端常量维护；
 * 留空表示未配置，后端回落 httpMusic。
 */
const MOH_OPTIONS = [
  { label: 'httpMusic（随机播放，推荐）', value: 'httpMusic' },
  { label: 'default（顺序播放）', value: 'default' }
]

const { fail, reset: resetFieldErrors, status, help } = useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"没有技能组" */
const loadError = ref(false)
const list = ref<SkillGroup[]>([])
/* 语音库启用文件候选：一次拉全量，按用途分组给「排队提示音」「转坐席提示音」两个下拉 */
const voiceFiles = ref<VoiceFile[]>([])
function voiceOptionsOf(purpose: number) {
  return computed(() =>
    voiceFiles.value
      .filter((item) => item.purpose === purpose)
      .map((item) => ({ label: item.name || `语音 ${item.id}`, value: item.id }))
  )
}
const queueVoiceOptions = voiceOptionsOf(1)
const agentVoiceOptions = voiceOptionsOf(2)
const total = ref(0)
const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出技能组列表 */
const filtersOpen = ref(false)

const query = reactive({
  name: '',
  queueName: '',
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

/** 1200 以下内容区不到 960，八列塞不下；收掉「全忙处理/成员振铃/最大排队」，编辑弹窗里能改 */
const { isMobile: isNarrowTable } = useViewport(1200)


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(
  () => Boolean(query.name || query.queueName || query.enabled != null)
)

const emptyText = computed(() =>
  loadError.value
    ? '技能组暂时取不到，稍后重试'
    : hasFilter.value
      ? '没有符合条件的技能组，换个条件试试'
      : '还没有技能组'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageSkillGroups({ ...query })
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

function handleTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.queueName = ''
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive<SkillGroup>({
  name: '',
  queueName: '',
  strategyType: 0,
  fullBusyType: 0,
  overflowType: 0,
  overflowValue: '',
  timeOut: 60,
  queueLength: 50,
  musiconhold: '',
  agentVoice: undefined,
  description: '',
  enabled: true
})

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  Object.assign(form, {
    name: '',
    queueName: '',
    strategyType: 0,
    fullBusyType: 0,
    overflowType: 0,
    overflowValue: '',
    timeOut: 60,
    queueLength: 50,
    queueVoice: undefined,
    musiconhold: '',
    description: '',
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: SkillGroup) {
  editingId.value = record.id ?? null
  resetFieldErrors()
  Object.assign(form, record)
  formVisible.value = true
}

async function submitForm() {
  if (!form.name?.trim()) return fail('name', '技能组名称不能为空')
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateSkillGroup({ ...form, id: editingId.value })
    } else {
      await createSkillGroup({ ...form })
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

async function toggleEnabled(record: SkillGroup, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeSkillGroupEnabled(record.id, enabled)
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

async function syncToAsterisk(record: SkillGroup) {
  if (!record.id) return
  try {
    const res = await syncSkillGroupToAsterisk(record.id)
    if (res.data === false) {
      message.warning('重推未生效')
      return
    }
    message.success('已重推到 Asterisk：queues / queue_members 已刷新')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: SkillGroup) {
  confirmAction({
    title: '删除技能组',
    okText: '删除',
    content: `确认删除「${record.name}」？该组下的坐席关系会一并清理；仍被路由引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeSkillGroup(record.id)
        message.success(`已删除技能组 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ---------------------------- 坐席分配 ---------------------------- */
const seatsVisible = ref(false)
const seatsLoading = ref(false)
const currentGroup = ref<SkillGroup | null>(null)
const groupSeats = ref<SeatSkill[]>([])
const seatOptions = ref<Seat[]>([])
const selectedSeatIds = ref<Id[]>([])
/** 坐席 -> 技能等级。重新打开抽屉时从已有关系回填，保存时避免把用户设过的等级覆盖成 1 */
const levelMap = reactive<Record<Id, number>>({})

/** 等级 1 最高，后端限制在 1-100 */
function normalizeLevel(value?: number | null) {
  if (!value || value < 1) return 1
  if (value > 100) return 100
  return Math.floor(value)
}

async function openSeats(record: SkillGroup) {
  currentGroup.value = record
  seatsVisible.value = true
  selectedSeatIds.value = []
  await Promise.all([loadGroupSeats(), loadSeatOptions()])
}

async function loadGroupSeats() {
  if (!currentGroup.value?.id) return
  const groupId = currentGroup.value.id
  seatsLoading.value = true
  try {
    const res = await listSkillSeats(groupId)
    groupSeats.value = res.data ?? []
    selectedSeatIds.value = groupSeats.value.map((item) => item.seatId)
    groupSeats.value.forEach((item) => {
      levelMap[item.seatId] = normalizeLevel(item.level)
    })
  } catch (e) {
    groupSeats.value = []
    message.error(getErrorMessage(e))
  } finally {
    seatsLoading.value = false
  }
}

/** 分页拉全量启用坐席，避免单页 200 条截断导致漏选 */
async function loadSeatOptions() {
  const pageSize = 200
  const maxPages = 50
  const all: Seat[] = []
  try {
    for (let pageNum = 1; pageNum <= maxPages; pageNum++) {
      const res = await pageSeats({ pageNum, pageSize, enabled: true })
      const list = res.data?.list ?? []
      all.push(...list)
      const total = res.data?.total ?? all.length
      if (list.length < pageSize || all.length >= total) break
    }
    seatOptions.value = all.filter((seat) => seat.id != null)
  } catch (e) {
    seatOptions.value = []
    message.error(getErrorMessage(e))
  }
}

async function saveSeats() {
  if (!currentGroup.value?.id) return
  try {
    await assignSkillSeats(
      currentGroup.value.id,
      selectedSeatIds.value.map((seatId) => ({ seatId, level: normalizeLevel(levelMap[seatId]) }))
    )
    message.success('已保存坐席分配')
    await loadGroupSeats()
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function deleteSeat(item: SeatSkill) {
  const group = currentGroup.value
  const groupId = group?.id
  if (!group || groupId === undefined) return
  confirmAction({
    title: '移出技能组',
    content: `确认把坐席 ${item.name || item.seatNo} 移出「${group.name}」？移出后该坐席不再接这个组的排队电话。`,
    okText: '移出',
    onOk: async () => {
      try {
        await removeSkillSeat(groupId, item.seatId)
        delete levelMap[item.seatId]
        message.success('已移出技能组')
        await loadGroupSeats()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

async function fetchVoiceFiles() {
  try {
    const res = await listVoiceFiles()
    voiceFiles.value = voiceList(res.data)
  } catch {
    // 语音库不可用时不阻塞技能组页面，提示音下拉为空
    voiceFiles.value = []
  }
}

onMounted(() => {
  fetchList()
  fetchVoiceFiles()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">技能组名称</span>
            <el-input class="xf-w-180" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">队列名</span>
            <el-input class="xf-w-160" v-model="query.queueName" clearable placeholder="全部" />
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
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建技能组' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="技能组名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="queueName" label="逻辑队列名" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="分配策略" width="88">
        <template #default="{ row }">
        {{ STRATEGY_OPTIONS.find((item) => item.value === row.strategyType)?.label || '随机' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggleEnabled(row, checked)"
        inline-prompt />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="220">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openSeats(row)">坐席</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="sync" @click="syncToAsterisk(row)">重推队列</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="技能组名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="queueName" label="逻辑队列名" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="分配策略">
        <template #default="{ row }">
        {{ STRATEGY_OPTIONS.find((item) => item.value === row.strategyType)?.label || '随机' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="全忙处理">
        <template #default="{ row }">
        {{ FULL_BUSY_OPTIONS.find((item) => item.value === row.fullBusyType)?.label || '排队' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="成员振铃">
        <template #default="{ row }">
        {{ row.timeOut ? `${row.timeOut} 秒` : '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="最大排队">
        <template #default="{ row }">
        {{ row.queueLength ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggleEnabled(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="220">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openSeats(row)">坐席</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="sync" @click="syncToAsterisk(row)">重推队列</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="link" @click="openCreate">先建一个</el-button>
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
        @change="handleTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList
          :items="list"
          :loading="loading"
          :empty-description="emptyText"
        >
          <template #empty-action>
            <el-button v-if="loadError" size="small" @click="fetchList">重新加载</el-button>
            <el-button v-else-if="hasFilter" size="small" @click="resetQuery">清空筛选</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">队列 {{ item.queueName }}</div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
                @change="(checked: boolean) => toggleEnabled(item, checked)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>策略</label>
                <span>{{ STRATEGY_OPTIONS.find((opt) => opt.value === item.strategyType)?.label || '随机' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>全忙</label>
                <span>{{ FULL_BUSY_OPTIONS.find((opt) => opt.value === item.fullBusyType)?.label || '排队' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>振铃</label>
                <span>{{ item.timeOut ? `${item.timeOut} 秒` : '—' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>最大排队</label>
                <span>{{ item.queueLength ?? '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a @click="openSeats(item)">坐席</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="sync" @click="syncToAsterisk(item)">重推队列</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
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

    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑技能组' : '新建技能组'"
      :size="isMobile ? '100%' : 720"
    >
      <el-form label-position="top">
        <el-alert
 type="info"
 show-icon
 class="xf-mb-sm"
 title="分配策略、成员振铃超时、最大排队人数、等待音乐、排队提示音随保存写入 Asterisk 队列；转坐席提示音由呼入分派在进队列前播放；全忙处理与溢出配置由平台执行，不写入队列。"
        />
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="技能组名称" required  :error="help('name')">
              <el-input v-model="form.name" placeholder="如：售后一组" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="逻辑队列名">
              <el-input v-model="form.queueName" placeholder="租户内唯一；新建留空自动生成，编辑留空保持不变。非默认租户实际队列会自动加 t{租户编码}_ 前缀" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分配策略">
              <el-select v-model="form.strategyType"  >
<el-option v-for="(opt, optIdx) in STRATEGY_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="全忙处理">
              <el-select v-model="form.fullBusyType"  >
<el-option v-for="(opt, optIdx) in FULL_BUSY_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="溢出策略">
              <el-select v-model="form.overflowType"  >
<el-option v-for="(opt, optIdx) in OVERFLOW_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="溢出值">
              <el-input v-model="form.overflowValue" placeholder="IVR 填路由编码；技能组填组ID；外线填 PJSIP/号码@中继" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="成员振铃超时（秒）"
 
            >
              <el-input-number class="xf-w-full" v-model="form.timeOut" :min="5" :max="600" />
            <div class="form-hint">单个坐席响铃多久未接就换下一个，不是呼叫人在队列里的总等待时间</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大排队人数">
              <el-input-number class="xf-w-full" v-model="form.queueLength" :min="1" :max="1000" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="等待音乐"
 
            >
              <el-select v-model="form.musiconhold"  clearable placeholder="默认 httpMusic" >
<el-option v-for="(opt, optIdx) in MOH_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">排队时的背景音，对应 PBX musiconhold.conf 里的类；留空用系统默认 httpMusic</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="排队提示音"
 
            >
              <el-select
 v-model="form.queueVoice"
                
 clearable
 filterable
 placeholder="不放提示音"
              >
<el-option v-for="(opt, optIdx) in queueVoiceOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">周期性播放的提示语音，取自语音管理中用途为排队音的启用文件；不选则只放背景音</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="转坐席提示音"
 
            >
              <el-select
 v-model="form.agentVoice"
                
 clearable
 filterable
 placeholder="不播放"
              >
<el-option v-for="(opt, optIdx) in agentVoiceOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">客户被分到本技能组时、进队列前播的提示语音，取自语音管理中用途为转坐席音的启用文件；不选则直接进队列</div>
</el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="描述">
              <el-input type="textarea" v-model="form.description" :rows="2" placeholder="用于说明该技能组的业务范围" />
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
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer
 v-model="seatsVisible"
      :title="`坐席分配 · ${currentGroup?.name || ''}`"
      :size="isMobile ? '100%' : 640"
    >
      <div class="seats">
        <div class="seats__hint">
          勾选即为该技能组成员；等级可在下表调整（1 最高）；保存按覆盖式写入，取消勾选会被移出。
        </div>
        <el-select class="xf-w-full"
 v-model="selectedSeatIds"
 multiple
 clearable
 placeholder="选择坐席"
          

          
        >
<el-option v-for="(opt, optIdx) in 
 seatOptions.map((seat) => ({
 label: `${seat.seatNo} ${seat.name}${seat.extension ? ' · ' + seat.extension : ''}`,
 value: seat.id as Id
            }))
          " :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <div class="seats__actions">
          <el-button type="primary" @click="saveSeats">保存分配</el-button>
          <el-button :loading="seatsLoading" @click="loadGroupSeats">刷新</el-button>
        </div>

        <el-table :data="groupSeats" v-loading="seatsLoading" row-key="seatId" size="small">
<el-table-column prop="seatNo" label="工号">
        </el-table-column>
        <el-table-column prop="name" label="姓名">
        </el-table-column>
        <el-table-column prop="extension" label="分机">
        </el-table-column>
        <el-table-column label="等级">
        <template #default="{ row }">
        <el-input-number class="xf-w-80"
 v-model="levelMap[row.seatId]"
        :min="1"
        :max="100"
        :precision="0"
 size="small"
        />
        </template>
        </el-table-column>
        <el-table-column label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status ?? 0])">
        {{ SEAT_STATUS_OPTIONS.find((item) => item.value === row.status)?.label || '离线' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
        <template #default="{ row }">
        <a class="danger-link" @click="deleteSeat(row)">移出</a>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="该技能组还没有坐席" />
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

.seats__hint {
  margin-bottom: var(--xf-gap);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.seats__actions {
  display: flex;
  gap: var(--xf-gap);
  margin: var(--xf-gap-md) 0;
}
</style>