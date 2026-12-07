<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import {
  getSummaryDetail,
  pageSummary,
  regenerateSummary,
  INTENT_LEVEL_COLORS,
  INTENT_LEVEL_LABELS,
  type SummaryDetail,
  type SummaryRow
} from '@/apis/summary'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/** 窄表断点：1280 以下先收「模型」列，保证摘要与操作列不被挤出视口 */
const { isMobile: isNarrowTable } = useViewport(1280)

const loading = ref(false)
/** 接口挂了和「还没有摘要」要分开：前者给重试入口，后者不误导 */
const loadError = ref('')
const rows = ref<SummaryRow[]>([])
const phone = ref('')
const intentLevel = ref<string | undefined>(undefined)
const pageNum = ref(1)
const pageSize = ref(15)
const total = ref(0)

const detailVisible = ref(false)
const detailLoading = ref(false)
const current = ref<SummaryDetail | null>(null)
const regenerating = ref(false)

const levelLabel = (level?: string) => (level && INTENT_LEVEL_LABELS[level]) || '未识别'
const levelColor = (level?: string) => (level && INTENT_LEVEL_COLORS[level]) || 'default'

/** 摘要表：核心列固定，窄屏只收模型列 */
const columns = computed(() => {
  const base = [
    { title: '拨打时间', dataIndex: 'callTime', width: 140 },
    { title: '客户号码', dataIndex: 'phone', width: 110 },
    { title: '意向等级', key: 'intentLevel', width: 80 },
    { title: '意向标签', dataIndex: 'intentLabel', width: 110 },
    { title: 'AI 摘要', dataIndex: 'summary', ellipsis: true },
    { title: '模型', dataIndex: 'modelName', width: 120, ellipsis: true },
    { title: '操作', key: 'action', width: 130 }
  ]
  if (isNarrowTable.value) {
    return base.filter((col) => col.dataIndex !== 'modelName')
  }
  return base
})

const pagination = computed(() => ({
  current: pageNum.value,
  pageSize: pageSize.value,
  total: total.value,
  showSizeChanger: false,
  showTotal: (value: number) => `共 ${value} 条`
}))

async function fetchList() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageSummary({
      phone: phone.value.trim() || undefined,
      intentLevel: intentLevel.value,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    rows.value = res.data?.list ?? []
    total.value = Number(res.data?.total) || 0
  } catch (e) {
    rows.value = []
    total.value = 0
    loadError.value = getErrorMessage(e)
    message.error(loadError.value)
  } finally {
    loading.value = false
  }
}

function search() {
  pageNum.value = 1
  fetchList()
}

function resetQuery() {
  phone.value = ''
  intentLevel.value = undefined
  search()
}

function onTableChange(pag: { current?: number }) {
  pageNum.value = pag.current ?? 1
  fetchList()
}

async function openDetail(row: SummaryRow) {
  detailVisible.value = true
  detailLoading.value = true
  current.value = null
  try {
    const res = await getSummaryDetail(row.callId)
    current.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function regenerate(row: SummaryRow) {
  Modal.confirm({
    title: '重新生成摘要',
    content: '将按最新轮次文本重新调用大模型生成，确定继续？',
    okText: '重新生成',
    cancelText: '取消',
    onOk: async () => {
      regenerating.value = true
      try {
        await regenerateSummary(row.callId)
        message.success('已重新生成')
        if (detailVisible.value && current.value?.callId === row.callId) {
          const res = await getSummaryDetail(row.callId)
          current.value = res.data ?? current.value
        }
        await fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        regenerating.value = false
      }
    }
  })
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <!-- §11：二级页不再有页内大标题，页面名由面包屑承担 -->
    <div class="xf-page__desc">挂机后由大模型按对话轮次生成摘要与意向等级，用于快速回看与跟进排序。</div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">客户号码</span>
          <a-input v-model:value="phone" class="xf-w-160" allow-clear placeholder="模糊匹配" @press-enter="search" />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">意向等级</span>
          <a-select v-model:value="intentLevel" class="xf-w-130" allow-clear placeholder="全部">
            <a-select-option value="A">高意向</a-select-option>
            <a-select-option value="B">中意向</a-select-option>
            <a-select-option value="C">低意向</a-select-option>
            <a-select-option value="N">未识别</a-select-option>
          </a-select>
        </div>
        <div class="toolbar__actions">
          <a-button type="primary" @click="search">
            <SearchOutlined />
            查询
          </a-button>
          <a-button @click="resetQuery">
            <ReloadOutlined />
            重置
          </a-button>
        </div>
      </div>

      <a-alert
        type="info"
        show-icon
        message="数据来自 call_summary：优先取轮次留档（带打断标注）生成，无轮次时回退对话明细；未配置大模型或无对话文本的通话不会有摘要。"
        class="xf-mb-md"
      />

      <a-spin :spinning="loading">
        <EmptyState v-if="loadError && !loading" compact description="摘要数据暂时取不到，请稍后重试">
          <template #action>
            <a-button type="link" @click="fetchList">重新加载</a-button>
          </template>
        </EmptyState>
        <EmptyState
          v-else-if="!rows.length && !loading"
          description="还没有符合条件的摘要"
        />

        <a-table
          v-else-if="!isMobile"
          :columns="columns"
          :data-source="rows"
          :pagination="pagination"
          :loading="loading"
          row-key="id"
          size="small"
          @change="(p: { current?: number }) => onTableChange(p as { current?: number })"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'intentLevel'">
              <a-tag :color="levelColor((record as SummaryRow).intentLevel)">
                {{ levelLabel((record as SummaryRow).intentLevel) }}
              </a-tag>
            </template>
            <template v-else-if="column.key === 'action'">
              <a @click="openDetail(record as SummaryRow)">详情</a>
              <a-divider type="vertical" />
              <a @click="regenerate(record as SummaryRow)">重新生成</a>
            </template>
          </template>
          <template #emptyText>
            <EmptyState description="还没有符合条件的摘要" />
          </template>
        </a-table>

        <MobileCardList v-else :items="rows" empty-description="还没有符合条件的摘要">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.phone || '未知号码' }}</div>
              <div class="xf-mcard__sub">拨打于 {{ item.callTime || '—' }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>意向等级</span>
                <b>
                  <a-tag :color="levelColor(item.intentLevel)">{{ levelLabel(item.intentLevel) }}</a-tag>
                </b>
              </div>
              <div class="xf-mcard__row"><span>意向标签</span><b>{{ item.intentLabel || '—' }}</b></div>
              <div class="xf-mcard__row">
                <span>摘要</span>
                <b class="sm-text">{{ item.summary || '—' }}</b>
              </div>
              <div class="xf-mcard__row"><span>生成模型</span><b>{{ item.modelName || '—' }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a-button size="small" @click="openDetail(item)">详情</a-button>
              <a-button size="small" type="primary" ghost :loading="regenerating" @click="regenerate(item)">
                重新生成
              </a-button>
            </div>
          </template>
        </MobileCardList>
      </a-spin>
    </div>

    <!-- 摘要详情：完整正文 + 判定依据，列表里被截断的内容都在这里看 -->
    <a-drawer v-model:open="detailVisible" title="摘要详情" :width="isMobile ? '100%' : 640" placement="right">
      <a-spin :spinning="detailLoading">
        <div v-if="current" class="sm-detail">
          <div class="sm-detail__row"><span>客户号码</span><b>{{ current.phone || '—' }}</b></div>
          <div class="sm-detail__row"><span>拨打时间</span><b>{{ current.callTime || '—' }}</b></div>
          <div class="sm-detail__row">
            <span>意向等级</span>
            <b>
              <a-tag :color="levelColor(current.intentLevel)">{{ levelLabel(current.intentLevel) }}</a-tag>
            </b>
          </div>
          <div class="sm-detail__row"><span>意向标签</span><b>{{ current.intentLabel || '—' }}</b></div>
          <div class="sm-detail__block">
            <div class="sm-detail__label">AI 摘要</div>
            <div class="sm-detail__text">{{ current.summary || '—' }}</div>
          </div>
          <div class="sm-detail__block">
            <div class="sm-detail__label">判定依据</div>
            <div class="sm-detail__text">{{ current.reason || '—' }}</div>
          </div>
          <div class="sm-detail__row"><span>生成模型</span><b>{{ current.modelName || '—' }}</b></div>
          <div class="sm-detail__row"><span>生成时间</span><b>{{ current.createTime || '—' }}</b></div>
        </div>
        <EmptyState v-else-if="!detailLoading" description="该通话没有摘要" />
      </a-spin>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.sm-text {
  font-weight: normal;
  color: var(--xf-text-2);
  white-space: pre-wrap;
  word-break: break-all;
  text-align: right;
}

.sm-detail {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);

  &__row {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-sm);
    font-size: var(--xf-font-sm);

    span {
      flex: none;
      width: 72px;
      color: var(--xf-text-3);
    }

    b {
      min-width: 0;
      color: var(--xf-text-1);
      word-break: break-all;
    }
  }

  &__block {
    padding: var(--xf-gap);
    background: var(--xf-fill-1);
    border-radius: var(--radius-md);
  }

  &__label {
    margin-bottom: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }

  &__text {
    font-size: var(--xf-font-sm);
    line-height: 1.7;
    color: var(--xf-text-1);
    white-space: pre-wrap;
    word-break: break-all;
  }
}
</style>
