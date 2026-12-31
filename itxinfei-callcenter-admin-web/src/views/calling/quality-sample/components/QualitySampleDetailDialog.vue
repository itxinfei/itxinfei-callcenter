<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  getQualitySampleItems,
  type QualitySample,
  type QualitySampleItem
} from '@/apis/quality'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { dimensionText, dimensionTitle, formatTime, levelColor, levelLabel } from './quality-shared'

const props = defineProps<{
  open: boolean
  sample: QualitySample | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'review', item: QualitySampleItem): void
}>()

const { isMobile } = useViewport()
const detailLoading = ref(false)
const detailError = ref(false)
const items = ref<QualitySampleItem[]>([])
const itemTotal = ref(0)
const itemQuery = reactive({ pageNum: 1, pageSize: 10 })

/* 列宽预算：弹窗 960、内容区约 928；固定列合计 682，剩余全给「复核意见」自适应 */
const itemPagination = computed(() => ({
  current: itemQuery.pageNum,
  pageSize: itemQuery.pageSize,
  total: itemTotal.value
}))

async function fetchItems() {
  const sample = props.sample
  if (!sample?.id) return
  detailLoading.value = true
  detailError.value = false
  try {
    const res = await getQualitySampleItems(sample.id as Id, {
      pageNum: itemQuery.pageNum,
      pageSize: itemQuery.pageSize
    })
    items.value = res.data?.list ?? []
    itemTotal.value = res.data?.total ?? 0
  } catch (e) {
    items.value = []
    itemTotal.value = 0
    detailError.value = true
    message.error(getErrorMessage(e))
  } finally {
    detailLoading.value = false
  }
}

function onItemTableChange(current = 1, pageSize = 20) {
  itemQuery.pageNum = current ?? 1
  itemQuery.pageSize = pageSize ?? 10
  fetchItems()
}

function handleItemMobilePage(page: number) {
  itemQuery.pageNum = page
  fetchItems()
}

/** 打开即回到第一页并重新取数（等价原 openDetail 的副作用） */
watch(
  () => props.open,
  (open) => {
    if (!open) return
    itemQuery.pageNum = 1
    detailError.value = false
    fetchItems()
  }
)

defineExpose({ reload: fetchItems })

const detailVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="detailVisible" :title="`抽检明细 · ${sample?.name ?? ''}`" :width="isMobile ? '94%' : '960px'">
    <div class="xf-spin-box" v-loading="detailLoading">
      <template v-if="!isMobile">
        <el-table :data="items" row-key="id" size="small">
          <el-table-column prop="phone" label="客户号码" width="120">
            <template #default="{ row }">
              {{ row.phone || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="拨打时间" width="140">
            <template #default="{ row }">
              {{ formatTime(row.callTime) }}
            </template>
          </el-table-column>
          <el-table-column label="总分" width="64" align="right">
            <template #default="{ row }">
              <b>{{ row.totalScore ?? '—' }}</b>
            </template>
          </el-table-column>
          <el-table-column label="五维得分" width="108" align="right">
            <template #default="{ row }">
              <span class="dim-score" :title="dimensionTitle(row)">{{ dimensionText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="等级" width="84">
            <template #default="{ row }">
              <el-tag :type="xfTagType(levelColor(row.level))">{{ levelLabel(row.level) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="复核状态" width="90">
            <template #default="{ row }">
              <el-tag :type="xfTagType(Number(row.status) === 1 ? 'success' : 'warning')">
                {{ Number(row.status) === 1 ? '已复核' : '待复核' }}
              </el-tag>
              <div class="cell-sub">{{ row.reviewer || '—' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="reviewComment" label="复核意见" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.reviewComment || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="76">
            <template #default="{ row }">
              <a v-if="Number(row.status) !== 1" @click="emit('review', row)">复核</a>
              <span v-else class="reviewed-text">已复核</span>
            </template>
          </el-table-column>
          <template #empty>
            <EmptyState
              :description="detailError ? '明细暂时取不到，稍后重试' : '任务尚未执行或没有抽到通话'"
            >
              <template #action>
                <el-button v-if="detailError" link @click="fetchItems">重新加载</el-button>
              </template>
            </EmptyState>
          </template>
        </el-table>
        <ListPager
          :page-num="itemPagination.current"
          :page-size="itemPagination.pageSize"
          :total="itemPagination.total"
          @change="onItemTableChange"
        />
      </template>

      <template v-else>
        <MobileCardList
          :items="items"
          :loading="detailLoading"
          :empty-description="detailError ? '明细暂时取不到，稍后重试' : '任务尚未执行或没有抽到通话'"
        >
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.phone || '未知号码' }}</div>
              <div class="xf-mcard__sub">{{ formatTime(item.callTime) }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>总分 / 等级</span><b>{{ item.totalScore ?? '—' }} · {{ levelLabel(item.level) }}</b></div>
              <div class="xf-mcard__row">
                <span>五维得分</span>
                <b :title="dimensionTitle(item)">{{ dimensionText(item) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>复核状态</span>
                <b>{{ Number(item.status) === 1 ? '已复核' : '待复核' }}</b>
              </div>
              <div class="xf-mcard__row"><span>复核人</span><b>{{ item.reviewer || '—' }}</b></div>
              <div class="xf-mcard__row"><span>复核意见</span><b>{{ item.reviewComment || '—' }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <el-button v-if="Number(item.status) !== 1" size="small" type="primary" @click="emit('review', item)">复核</el-button>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="itemQuery.pageNum"
          :page-size="itemQuery.pageSize"
          :total="itemTotal"
          @change="handleItemMobilePage"
        />
      </template>
    </div>
  </el-dialog>
</template>

<style scoped lang="less">
@import './quality-shared.less';
</style>
