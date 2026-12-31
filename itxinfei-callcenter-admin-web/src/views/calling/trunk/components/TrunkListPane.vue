<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Filter, Plus, QuestionFilled, Refresh } from '@element-plus/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  TRUNK_CONNECT_OPTIONS,
  TRUNK_TYPE_OPTIONS,
  changeTrunkEnabled,
  pageTrunks,
  removeTrunk,
  syncTrunk,
  type CallTrunk
} from '@/apis/trunk'
import { getErrorMessage } from '@/utils/error'
import { usePagedList } from '@/composables/usePagedList'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import {
  TRUNK_ENABLED_OPTIONS,
  connectLabel,
  endpointLabel,
  transportLabel,
  typeLabel,
  type TrunkListQuery
} from './trunk-shared'

const props = defineProps<{
  isMobile: boolean
  /** 1200 以下内容区不到 960，八列塞不下；收掉「对接方式/线路号码/端点标识」，编辑弹窗里都有 */
  isNarrowTable: boolean
}>()

const emit = defineEmits<{
  (e: 'create'): void
  (e: 'edit', row: CallTrunk): void
}>()

/* 手机端筛选默认收起，首屏优先露出线路列表 */
const filtersOpen = ref(false)
const showMore = ref(false)

const {
  loading,
  loadError,
  list,
  total,
  query,
  reload,
  search,
  reset: resetQuery,
  onPageChange: onTableChange
} = usePagedList<TrunkListQuery, CallTrunk>({
  initialQuery: {
    name: '',
    host: '',
    trunkType: undefined,
    connectType: undefined,
    enabled: undefined,
    pageNum: 1,
    pageSize: 20
  },
  fetcher: async (q) => {
    const res = await pageTrunks({ ...q })
    return { list: res.data?.list ?? [], total: res.data?.total ?? 0 }
  }
})

/** 是否带了筛选条件 */
const hasFilter = computed(
  () =>
    Boolean(query.name) ||
    Boolean(query.host) ||
    query.trunkType !== undefined ||
    query.connectType !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '线路列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有线路，换个条件再试'
      : '还没有线路，SIP 中继接上才能收发电话'
)

async function toggle(record: CallTrunk, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeTrunkEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await reload()
      return
    }
    record.enabled = enabled
    message.success(`${enabled ? '已启用' : '已停用'}线路 ${record.name}`)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

async function resync(record: CallTrunk) {
  if (!record.id) return
  try {
    await syncTrunk(record.id)
    message.success(`已重新下发线路 ${record.name} 到 Asterisk`)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: CallTrunk) {
  confirmAction({
    title: '删除线路',
    okText: '删除',
    content: `确认删除线路「${record.name}」？Asterisk 端点会一并回收；被路由或未结束外呼任务引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeTrunk(record.id as number)
        message.success(`已删除线路 ${record.name}`)
        reload()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

defineExpose({ reload })
</script>

<template>
  <div class="toolbar">
    <span v-if="!isMobile" class="xf-help">
      <el-tooltip content="线路直接对应 Asterisk PJSIP 端点，端点标识为 trunk_<ID>，外呼拨号串为 PJSIP/被叫号码@trunk_<ID>。IP 对接按对端 IP/CIDR 识别；账号认证可承接对端注册并用于出局鉴权。停用即回收端点，删除前会检查是否仍被路由引用。">
        <el-button link circle aria-label="线路说明">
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
        <span class="xf-field__label">线路</span>
        <el-input v-model="query.name" class="xf-w-150" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">对端</span>
        <el-input v-model="query.host" class="xf-w-150" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">用途</span>
        <el-select v-model="query.trunkType" class="xf-w-110" clearable placeholder="全部">
          <el-option v-for="(opt, optIdx) in TRUNK_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
    </template>
    <el-button type="primary" @click="search">查询</el-button>
    <el-button v-if="!isMobile" @click="resetQuery">
      <Refresh />
      重置
    </el-button>
    <el-button v-if="!isMobile" link @click="showMore = !showMore">
      {{ showMore ? '收起筛选' : '更多筛选' }}
    </el-button>
    <div class="toolbar__right">
      <el-button type="primary" @click="emit('create')">
        <Plus />
        新建线路
      </el-button>
    </div>
  </div>

  <div v-if="showMore" class="toolbar">
    <div class="xf-field">
      <span class="xf-field__label">对接</span>
      <el-select v-model="query.connectType" class="xf-w-120" clearable placeholder="全部">
        <el-option v-for="(opt, optIdx) in TRUNK_CONNECT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>
    <div class="xf-field">
      <span class="xf-field__label">状态</span>
      <el-select v-model="query.enabled" class="xf-w-105" clearable placeholder="全部">
        <el-option v-for="(opt, optIdx) in TRUNK_ENABLED_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>
  </div>

  <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
    <el-table-column v-if="isNarrowTable" prop="name" label="线路名称" width="150" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="用途" width="88">
      <template #default="{ row }">
        <!-- 用途是分类而非状态，不套状态语义色；统一中性灰靠文字区分 -->
        <el-tag>{{ typeLabel(row.trunkType) }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="对端地址" width="150">
      <template #default="{ row }">
        {{ row.host }}:{{ row.port || 5060 }}
        <span class="muted">/ {{ transportLabel(row.transport) }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="启用" width="96">
      <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          active-text="启用"
          inactive-text="停用"
          size="small"
          inline-prompt
          @change="(checked: boolean) => toggle(row, checked)"
        />
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="160">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="resync" @click="resync(row)">重新下发</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" prop="name" label="线路名称" width="140" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="用途" width="80">
      <template #default="{ row }">
        <!-- 用途是分类而非状态，不套状态语义色；统一中性灰靠文字区分 -->
        <el-tag>{{ typeLabel(row.trunkType) }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="对接方式" width="84">
      <template #default="{ row }">
        <el-tag>{{ connectLabel(row.connectType) }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="对端地址" width="132">
      <template #default="{ row }">
        {{ row.host }}:{{ row.port || 5060 }}
        <span class="muted">/ {{ transportLabel(row.transport) }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" prop="lineNumber" label="线路号码" width="110">
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="端点标识" width="140" show-overflow-tooltip>
      <template #default="{ row }">
        <el-tooltip :content="endpointLabel(row)"><span class="endpoint">{{ endpointLabel(row) }}</span></el-tooltip>
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="启用" width="96">
      <template #default="{ row }">
        <el-switch
          :model-value="row.enabled !== false"
          active-text="启用"
          inactive-text="停用"
          size="small"
          inline-prompt
          @change="(checked: boolean) => toggle(row, checked)"
        />
      </template>
    </el-table-column>
    <el-table-column v-if="!isNarrowTable" label="操作" width="176">
      <template #default="{ row }">
        <div class="action-cell">
          <a @click="emit('edit', row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="resync" @click="resync(row)">重新下发</el-dropdown-item>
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
          <el-button v-if="loadError" link @click="reload">重新加载</el-button>
          <el-button v-else-if="hasFilter" link @click="resetQuery">清空筛选</el-button>
          <el-button v-else type="primary" @click="emit('create')">新建线路</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>

  <template v-if="isMobile">
    <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ item.name }}</div>
            <div class="xf-mcard__sub">{{ endpointLabel(item) }}</div>
          </div>
          <el-switch
            :model-value="item.enabled !== false"
            active-text="启用"
            inactive-text="停用"
            size="small"
            inline-prompt
            @change="(checked: boolean) => toggle(item, checked)"
          />
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <label>用途</label>
            <span>{{ typeLabel(item.trunkType) }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>对接</label>
            <span>{{ connectLabel(item.connectType) }}</span>
          </div>
          <div class="xf-mcard__row xf-mcard__row--full">
            <label>对端</label>
            <span>{{ item.host }}:{{ item.port || 5060 }} / {{ transportLabel(item.transport) }}</span>
          </div>
          <div class="xf-mcard__row xf-mcard__row--full">
            <label>线路号</label>
            <span>{{ item.lineNumber || '—' }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="emit('edit', item)">编辑</a>
          <el-dropdown trigger="click" placement="top-end">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="resync" @click="resync(item)">重新下发</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a class="danger-link" @click="confirmRemove(item)">删除</a>
        </div>
      </template>
    </MobileCardList>
  </template>
    <ListPager
    :page-num="query.pageNum"
    :page-size="query.pageSize"
    :total="total"
    @change="onTableChange"
  />
</template>

<style scoped lang="less">
@import './trunk-shared.less';
</style>
