<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { formatListTime } from '@/utils/time'
import { Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import {
  ACTION_TYPE_LABELS,
  HOOK_POINT_LABELS,
  HOOK_POINT_OPTIONS,
  SKILL_TYPE_LABELS,
  SKILL_TYPE_OPTIONS,
  changeAgentSkillEnabled,
  pageAgentSkills,
  removeAgentSkill,
  type SkillHookPoint,
  type SkillRow,
  type SkillType
} from '@/apis/agentSkill'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  agentOptions: { label: string; value: Id }[]
  agentName: (agentId?: Id) => string
  openCreate: () => void
  openEdit: (record: SkillRow) => void
  openSimulate: (record: SkillRow) => void
}>()

/* 手机端筛选默认收起，首屏优先露出技能列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有技能" */
const loadError = ref(false)
const list = ref<SkillRow[]>([])
const total = ref(0)
const query = reactive({
  agentId: undefined as Id | undefined,
  skillName: '',
  skillType: undefined as SkillType | undefined,
  hookPoint: undefined as SkillHookPoint | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
}))

function hookLabel(value?: string) {
  if (!value) return '—'
  return HOOK_POINT_LABELS[value] ?? value
}

function actionLabel(value?: string) {
  if (!value) return '—'
  return ACTION_TYPE_LABELS[value] ?? value
}

const hasFilter = computed(
  () =>
    Boolean(query.skillName.trim()) ||
    query.agentId !== undefined ||
    query.skillType !== undefined ||
    query.hookPoint !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '技能列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有技能，换个条件再试'
      : '还没有智能体技能，先从一条关键词话术或工具调用开始'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageAgentSkills({ ...query, skillName: query.skillName.trim() || undefined })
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
  query.agentId = undefined
  query.skillName = ''
  query.skillType = undefined
  query.hookPoint = undefined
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

async function toggleEnabled(record: SkillRow, checked: boolean) {
  try {
    await changeAgentSkillEnabled(record.id, checked)
    record.enabled = checked
    message.success(checked ? '已启用，新会话装配该技能' : '已停用，新会话不再装配')
  } catch (e) {
    message.error(getErrorMessage(e))
    fetchList()
  }
}

function confirmRemove(record: SkillRow) {
  confirmAction({
    title: '删除技能',
    content: `确认删除技能「${record.skillName}」？删除后该智能体的实时会话不再执行这条技能。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeAgentSkill(record.id)
        message.success('技能已删除')
        if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchList()
})

defineExpose({ fetchList })
</script>

<template>
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <el-tooltip content="链路型技能挂在固定钩子上，条件命中即执行，不消耗模型调用；工具型技能交给模型自行判断何时调用，描述就是模型唯一的判断依据。挂载点决定能做什么动作：电话接通时不能播话术，电话结束时不能挂机。">
            <el-button type="text" circle aria-label="技能说明"><QuestionFilled /></el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">所属智能体</span>
            <el-select class="xf-w-110"
 v-model="query.agentId"
 clearable
 filterable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in agentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">技能</span>
            <el-input class="xf-w-110" v-model="query.skillName" clearable placeholder="名称" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <el-select class="xf-w-100"
 v-model="query.skillType"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in SKILL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">挂载点</span>
            <el-select class="xf-w-100"
 v-model="query.hookPoint"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in HOOK_POINT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-90"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '已启用', value: true },
                { label: '已停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建技能' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="skillName" label="技能名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="所属智能体" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="类型" width="76">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.skillType === 'FUNCTION' ? 'purple' : 'cyan')">
        {{ SKILL_TYPE_LABELS[row.skillType] ?? row.skillType }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="挂载点" width="100">
        <template #default="{ row }">
        {{ hookLabel(row.hookPoint) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="66">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="simulate" @click="openSimulate(row)">试跑</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="skillName" label="技能名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="所属智能体" show-overflow-tooltip>
        <template #default="{ row }">
        {{ agentName(row.agentId) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="skillCode" label="编码" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.skillCode || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="类型" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.skillType === 'FUNCTION' ? 'purple' : 'cyan')">
        {{ SKILL_TYPE_LABELS[row.skillType] ?? row.skillType }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="挂载点" width="110">
        <template #default="{ row }">
        {{ hookLabel(row.hookPoint) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="动作" width="96">
        <template #default="{ row }">
        {{ actionLabel(row.actionType) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="orderNo" label="顺序" width="60">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="70">
        <template #default="{ row }">
        <el-switch :model-value="row.enabled" size="small" @change="(checked: boolean) => toggleEnabled(row, checked)" />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="150">
        <template #default="{ row }">
        {{ formatListTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="simulate" @click="openSimulate(row)">试跑</el-dropdown-item>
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
        <el-button v-else type="primary" @click="openCreate">新建技能</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.skillName }}</div>
              <div class="xf-mcard__sub">{{ agentName(item.agentId) }} · {{ item.skillCode || '无编码' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>类型 / 挂载点</span>
                <b>{{ SKILL_TYPE_LABELS[item.skillType] }} · {{ hookLabel(item.hookPoint) }}</b>
              </div>
              <div class="xf-mcard__row"><span>动作</span><b>{{ actionLabel(item.actionType) }}</b></div>
              <div class="xf-mcard__row">
                <span>启用</span>
                <el-switch :model-value="item.enabled" size="small" @change="(checked: boolean) => toggleEnabled(item, checked)" />
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="simulate" @click="openSimulate(item)">试跑</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
      </template>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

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
