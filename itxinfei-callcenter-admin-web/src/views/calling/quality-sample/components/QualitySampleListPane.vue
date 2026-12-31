<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  pageQualitySample,
  removeQualitySample,
  runQualitySample,
  type QualitySample
} from '@/apis/quality'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { STATUS_OPTIONS, rangeText } from './quality-shared'

const emit = defineEmits<{
  (e: 'create'): void
  (e: 'detail', row: QualitySample): void
}>()

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出任务列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有任务" */
const loadError = ref(false)
const list = ref<QualitySample[]>([])
const total = ref(0)
const query = reactive({
  name: '',
  status: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

/* 列宽预算：1024 视口侧栏展开时内容区约 688px，六列总和须 <= 它，
   否则表格会把「任务名称」压成两三个字（见截图验收）。
   「备注」下沉为名称列的副行，「抽取 / 成功」并入状态列副行。 */

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

const hasFilter = computed(() => Boolean(query.name.trim()) || query.status !== undefined)

const emptyText = computed(() =>
  loadError.value
    ? '抽检任务暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有抽检任务，换个条件再试'
      : '还没有抽检任务，建一个按比例自动质检'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageQualitySample({
      ...query,
      name: query.name.trim() || undefined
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
  query.name = ''
  query.status = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

// ── 执行抽检：只登记的任务点这里才真正抽样并逐条自动质检 ──
function confirmRun(record: QualitySample) {
  confirmAction({
    title: '执行抽检',
    content: `按 ${record.ratio}% 的比例从 ${rangeText(record)} 的已接通通话里随机抽取并逐条自动质检，确认执行？`,
    okText: '执行',
    async onOk() {
      try {
        await runQualitySample(record.id as Id)
        message.success('抽检完成，可查看明细复核')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function confirmRemove(record: QualitySample) {
  confirmAction({
    title: '删除抽检任务',
    content: `确认删除「${record.name}」？明细一并清除，不可恢复。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeQualitySample(record.id as Id)
        message.success('抽检任务已删除')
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

/** 新建成功后回第一页；行内动作（执行/删除）走 fetchList 原地刷新 */
function reload() {
  query.pageNum = 1
  fetchList()
}

onMounted(fetchList)

defineExpose({ load: fetchList, reload })
</script>

<template>
  <div class="toolbar">
    <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
      {{ filtersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || filtersOpen">
      <div class="xf-field">
        <span class="xf-field__label">任务名称</span>
        <el-input class="xf-w-130" v-model="query.name" clearable placeholder="请输入任务名称" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">状态</span>
        <el-select class="xf-w-90" v-model="query.status" clearable placeholder="全部">
          <el-option v-for="(opt, optIdx) in STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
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
      <el-button type="primary" @click="emit('create')">
        <Plus />
        {{ isMobile ? '新建' : '新建抽检任务' }}
      </el-button>
    </div>
  </div>

  <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
    <el-table-column prop="name" label="任务名称" width="156">
      <template #default="{ row }">
        <div class="cell-main" :title="row.name">{{ row.name }}</div>
        <div class="cell-sub" :title="row.remark">{{ row.remark || '—' }}</div>
      </template>
    </el-table-column>
    <el-table-column label="比例" width="58" align="right">
      <template #default="{ row }">
        {{ row.ratio }}%
      </template>
    </el-table-column>
    <el-table-column label="抽检区间" width="158">
      <template #default="{ row }">
        {{ rangeText(row) }}
      </template>
    </el-table-column>
    <el-table-column label="状态" width="96">
      <template #default="{ row }">
        <el-tag :type="xfTagType(Number(row.status) === 1 ? 'success' : 'default')">
          {{ Number(row.status) === 1 ? '已执行' : '待执行' }}
        </el-tag>
        <div class="cell-sub">抽 {{ row.totalCount }} / 成 {{ row.successCount }}</div>
      </template>
    </el-table-column>
    <el-table-column label="操作" width="210">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('detail', row)">明细</a>
          <el-dropdown v-if="Number(row.status) !== 1" trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="run" @click="confirmRun(row)">执行</el-dropdown-item>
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
          <el-button v-else type="primary" @click="emit('create')">新建抽检任务</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>

  <template v-if="isMobile">
    <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div class="xf-mcard__title">{{ item.name }}</div>
          <div class="xf-mcard__sub">
            {{ item.ratio }}% · {{ rangeText(item) }}
          </div>
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <span>状态</span>
            <b>{{ Number(item.status) === 1 ? '已执行' : '待执行' }}</b>
          </div>
          <div class="xf-mcard__row"><span>抽取 / 成功</span><b>{{ item.totalCount }} / {{ item.successCount }}</b></div>
          <div class="xf-mcard__row"><span>备注</span><b>{{ item.remark || '—' }}</b></div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="emit('detail', item)">明细</a>
          <el-dropdown v-if="Number(item.status) !== 1" trigger="click" placement="top-end">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="run" @click="confirmRun(item)">执行</el-dropdown-item>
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
    @change="onTableChange"
  />
</template>

<style scoped lang="less">
@import './quality-shared.less';
</style>
