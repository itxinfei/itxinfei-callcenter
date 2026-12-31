<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import {
  changeSkillGroupEnabled,
  pageSkillGroups,
  removeSkillGroup,
  syncSkillGroupToAsterisk,
  type SkillGroup
} from '@/apis/skill'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { FULL_BUSY_OPTIONS, STRATEGY_OPTIONS } from './skill-group-options'

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  openCreate: () => void
  openEdit: (record: SkillGroup) => void
  openSeats: (record: SkillGroup) => void
}>()

/* 手机端筛选默认收起，首屏优先露出技能组列表 */
const filtersOpen = ref(false)

const loading = ref(false)
/** 接口失败不当作"没有技能组" */
const loadError = ref(false)
const list = ref<SkillGroup[]>([])
const total = ref(0)

const query = reactive({
  name: '',
  queueName: '',
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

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

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.queueName = ''
  query.enabled = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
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

onMounted(() => {
  fetchList()
})

defineExpose({ fetchList })
</script>

<template>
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
        <el-button v-if="!isMobile || filtersOpen" type="primary" @click="search">查询</el-button>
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
          inline-prompt
          @change="(checked: boolean) => toggleEnabled(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="220">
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
        <el-button v-if="loadError" link @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" link @click="resetQuery">清空筛选</el-button>
        <el-button v-else link @click="openCreate">先建一个</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>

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
                inline-prompt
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
      </template>
        <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="handleTableChange"
      />
</template>

<style scoped lang="less">
@import './skill-group-shared.less';
</style>
