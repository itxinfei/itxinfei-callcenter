<script setup lang="ts">
import { computed } from 'vue'
import {
  OUTBOUND_START_WAY_OPTIONS,
  OUTBOUND_STATUS_OPTIONS,
  type OutboundTask
} from '@/apis/outbound'
import { useViewport } from '@/composables/useViewport'
import { OUTBOUND_STATUS_COLOR, xfTagType } from '@/consts/status'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import ListTable from '@/components/ListTable.vue'
import MobileCardList from '@/components/MobileCardList.vue'

const props = withDefaults(
  defineProps<{
    list: OutboundTask[]
    loading?: boolean
    total?: number
    pageNum?: number
    pageSize?: number
    emptyText: string
    loadError?: boolean
    hasFilter?: boolean
    isMobile: boolean
  }>(),
  {
    loading: false,
    total: 0,
    pageNum: 1,
    pageSize: 20,
    loadError: false,
    hasFilter: false
  }
)

const emit = defineEmits<{
  'page-change': [current: number, pageSize: number]
  edit: [row: OutboundTask]
  start: [row: OutboundTask]
  pause: [row: OutboundTask]
  finish: [row: OutboundTask]
  phones: [row: OutboundTask]
  remove: [row: OutboundTask]
  reload: []
  reset: []
  create: []
}>()

/** 1200 以下内容区不到 960：主表收掉「呼出模板/外呼线路/启动方式」，号码表收掉「次数/链路ID」 */
const { isMobile: isNarrowTable } = useViewport(1200)

function statusLabel(status?: number) {
  return OUTBOUND_STATUS_OPTIONS.find((item) => item.value === status)?.label || '未开始'
}

function startWayLabel(value?: number) {
  return OUTBOUND_START_WAY_OPTIONS.find((item) => item.value === value)?.label || '手动启动'
}

/** 后端 LocalDateTime 序列化成 [2026,8,14,11,22,19]，直接塞进表格会渲染成空白 */
function formatTaskTime(value?: string | number[]) {
  if (!value) return '—'
  if (Array.isArray(value)) {
    const [y, mo, d, h, mi] = value
    if (!y) return '—'
    const pad = (n?: number) => String(n ?? 0).padStart(2, '0')
    return `${y}-${pad(mo)}-${pad(d)} ${pad(h)}:${pad(mi)}`
  }
  const text = String(value).replace('T', ' ')
  return text.length >= 16 ? text.slice(0, 16) : text || '—'
}

function onPageChange(current: number, pageSize: number) {
  emit('page-change', current, pageSize)
}

/** 列定义：窄屏（<1200）收掉模板/线路，保留完成一屏任务最关键的几列 */
interface ListColumn {
  key: string
  label: string
  width?: number
  align?: 'left' | 'center' | 'right'
  tooltip?: boolean
}

const taskColumns = computed<ListColumn[]>(() =>
  isNarrowTable.value
    ? [
        { key: 'name', label: '任务名称', width: 130, tooltip: true },
        { key: 'status', label: '状态', width: 76 },
        { key: 'progress', label: '号码进度', width: 110 },
        { key: 'robotNum', label: '并发', width: 66, align: 'right' },
        { key: 'createTime', label: '创建时间', width: 110 },
        { key: 'actions', label: '操作', width: 170 }
      ]
    : [
        { key: 'name', label: '任务名称', width: 200, tooltip: true },
        { key: 'status', label: '状态', width: 120 },
        { key: 'route', label: '模板/线路', width: 210 },
        { key: 'progress', label: '号码进度', width: 190 },
        { key: 'createTime', label: '创建时间', width: 124 },
        { key: 'actions', label: '操作', width: 190 }
      ]
)
</script>

<template>
  <ListTable
    v-if="!isMobile"
    :columns="taskColumns"
    :data="list"
    :loading="loading"
    row-key="id"
    size="small"
  >
    <template #status="{ row }">
      <el-tag :type="xfTagType(OUTBOUND_STATUS_COLOR[row.status ?? 0])">{{ statusLabel(row.status) }}</el-tag>
      <div class="sub">{{ startWayLabel(row.startWay) }}</div>
    </template>
    <template #route="{ row }">
      <div class="sub--nowrap" :title="row.routeName || '未选模板'">{{ row.routeName || '未选模板' }}</div>
      <div
        class="sub sub--nowrap"
        :title="`${row.lineNumber || '未设主叫号'}${row.lineId ? ' · ' + row.lineId : ''}`"
      >{{ row.lineNumber || '未设主叫号' }}<template v-if="row.lineId"> · {{ row.lineId }}</template></div>
    </template>
    <template #progress="{ row }">
      <el-progress
        :percentage="row.totalCallNum ? Math.round(((row.playedCallNum ?? 0) / row.totalCallNum) * 100) : 0"
        size="small"
        :show-text="false"
      />
      <span class="sub progress-text">
        {{ row.playedCallNum ?? 0 }}/{{ row.totalCallNum ?? 0 }} · 待呼 {{ row.waitCallNum ?? 0 }} · 并发 {{ row.robotNum ?? 1 }}
      </span>
    </template>
    <template #createTime="{ row }">{{ formatTaskTime(row.createTime) }}</template>
    <template #actions="{ row }">
      <div class="action-cell">
        <a @click="emit('edit', row)">编辑</a>
        <a v-if="row.status === 0" @click="emit('start', row)">启动</a>
        <a v-else-if="row.status === 1" @click="emit('pause', row)">暂停</a>
        <el-dropdown trigger="click">
          <a @click.prevent>更多</a>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item key="phones" @click="emit('phones', row)">号码</el-dropdown-item>
              <el-dropdown-item v-if="row.status === 1" key="finish" @click="emit('finish', row)">结束</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <a class="danger-link" @click="emit('remove', row)">删除</a>
      </div>
    </template>
    <template #empty>
      <EmptyState :description="emptyText">
        <template #action>
          <el-button v-if="loadError" link @click="emit('reload')">重新加载</el-button>
          <el-button v-else-if="hasFilter" link @click="emit('reset')">清空筛选</el-button>
          <el-button v-else link @click="emit('create')">创建第一个外呼任务</el-button>
        </template>
      </EmptyState>
    </template>
  </ListTable>

  <template v-if="isMobile">
    <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
      <template #empty-action>
        <el-button v-if="loadError" link @click="emit('reload')">重新加载</el-button>
        <el-button v-else-if="hasFilter" link @click="emit('reset')">清空筛选</el-button>
        <el-button v-else link @click="emit('create')">新建外呼任务</el-button>
      </template>
      <template #item="{ item }">
        <div class="xf-mcard__head">
          <div>
            <div class="xf-mcard__title">{{ item.name }}</div>
            <div class="xf-mcard__sub">{{ item.routeName || '未选模板' }}</div>
          </div>
          <el-tag :type="xfTagType(OUTBOUND_STATUS_COLOR[item.status ?? 0])">{{ statusLabel(item.status) }}</el-tag>
        </div>
        <div class="xf-mcard__rows">
          <div class="xf-mcard__row">
            <label>线路</label>
            <span>{{ item.lineNumber || '未设主叫号' }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>并发</label>
            <span>{{ item.robotNum ?? 0 }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>启动方式</label>
            <span>{{ OUTBOUND_START_WAY_OPTIONS.find((opt) => opt.value === item.startWay)?.label || '手动启动' }}</span>
          </div>
          <div class="xf-mcard__row">
            <label>进度</label>
            <span>已拨 {{ item.playedCallNum ?? 0 }} / {{ item.totalCallNum ?? 0 }}</span>
          </div>
        </div>
        <div class="xf-mcard__actions">
          <a @click="emit('edit', item)">编辑</a>
          <a v-if="item.status === 0" @click="emit('start', item)">启动</a>
          <a v-else-if="item.status === 1" @click="emit('pause', item)">暂停</a>
          <el-dropdown trigger="click" placement="top-end">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item key="phones" @click="emit('phones', item)">号码</el-dropdown-item>
                <el-dropdown-item v-if="item.status === 1" key="finish" @click="emit('finish', item)">结束</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a class="danger-link" @click="emit('remove', item)">删除</a>
        </div>
      </template>
    </MobileCardList>
  </template>
  <ListPager
    :page-num="pageNum"
    :page-size="pageSize"
    :total="total"
    @change="onPageChange"
  />
</template>

<style scoped lang="less">
@import './outbound-table.less';
</style>
