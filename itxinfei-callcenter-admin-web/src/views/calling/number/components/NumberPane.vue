<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh } from '@element-plus/icons-vue'
import {
  NUMBER_TYPE_OPTIONS,
  changeNumberEnabled,
  pageNumbers,
  removeNumber,
  type CallNumber
} from '@/apis/number'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'

const emit = defineEmits<{
  (e: 'create'): void
  (e: 'edit', record: CallNumber): void
}>()

const { isMobile } = useViewport()

/* ================================ 号码 ================================ */
const numberLoading = ref(false)
/** 接口失败不当作"没有号码" */
const numberLoadError = ref(false)
const numbers = ref<CallNumber[]>([])
const numberTotal = ref(0)
const numberQuery = reactive({
  phone: '',
  type: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const numberPagination = computed(() => ({
  current: numberQuery.pageNum,
  pageSize: numberQuery.pageSize,
  total: numberTotal.value,
}))

const numberHasFilter = computed(
  () => Boolean(numberQuery.phone || numberQuery.type != null || numberQuery.enabled != null)
)

const numberEmptyText = computed(() =>
  numberLoadError.value
    ? '号码暂时取不到，稍后重试'
    : numberHasFilter.value
      ? '没有符合条件的号码，换个条件试试'
      : '还没有号码'
)

async function fetchNumbers() {
  numberLoading.value = true
  numberLoadError.value = false
  try {
    const res = await pageNumbers({ ...numberQuery })
    numbers.value = res.data?.list ?? []
    numberTotal.value = res.data?.total ?? 0
  } catch (e) {
    numbers.value = []
    numberTotal.value = 0
    numberLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    numberLoading.value = false
  }
}

function searchNumbers() {
  numberQuery.pageNum = 1
  fetchNumbers()
}

function resetNumberQuery() {
  numberQuery.phone = ''
  numberQuery.type = undefined
  numberQuery.enabled = undefined
  numberQuery.pageNum = 1
  numberQuery.pageSize = 20
  fetchNumbers()
}

function onNumberTableChange(current = 1, pageSize = 20){
  numberQuery.pageNum = current ?? 1
  numberQuery.pageSize = pageSize ?? 20
  fetchNumbers()
}

async function toggleNumber(record: CallNumber, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeNumberEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchNumbers()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemoveNumber(record: CallNumber) {
  confirmAction({
    title: '删除号码',
    okText: '删除',
    content: `确认删除「${record.phone}」？该号码会从所有号码池中移除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeNumber(record.id as Id)
        message.success(`已删除号码 ${record.phone}`)
        fetchNumbers()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(fetchNumbers)
defineExpose({ fetchNumbers })
</script>

<template>
  <el-tab-pane name="number" label="号码">
    <div class="toolbar">
      <div class="xf-field">
        <span class="xf-field__label">号码</span>
        <el-input class="xf-w-150" v-model="numberQuery.phone" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">类型</span>
        <el-select
          class="xf-w-120"
          v-model="numberQuery.type"
          clearable
          placeholder="全部"
        >
          <el-option
            v-for="(opt, optIdx) in NUMBER_TYPE_OPTIONS"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">状态</span>
        <el-select
          class="xf-w-110"
          v-model="numberQuery.enabled"
          clearable
          placeholder="全部"
        >
          <el-option
            v-for="(opt, optIdx) in [
              { label: '启用', value: true },
              { label: '停用', value: false }
            ]"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>
      <el-button type="primary" @click="searchNumbers">查询</el-button>
      <el-button @click="resetNumberQuery">
        <Refresh />
        重置
      </el-button>
      <div class="toolbar__right">
        <el-button type="primary" @click="emit('create')">
          <Plus />
          新建号码
        </el-button>
      </div>
    </div>

    <el-table v-if="!isMobile" :data="numbers" v-loading="numberLoading" row-key="id" size="small">
      <el-table-column prop="phone" label="号码">
      </el-table-column>
      <el-table-column label="类型">
        <template #default="{ row }">
          {{ NUMBER_TYPE_OPTIONS.find((item) => item.value === row.type)?.label || '主叫显号' }}
        </template>
      </el-table-column>
      <el-table-column prop="area" label="归属地">
      </el-table-column>
      <el-table-column label="启用">
        <template #default="{ row }">
          <el-switch
            :model-value="row.enabled !== false"
            active-text="启用"
            inactive-text="停用"
            size="small"
            @change="(checked: boolean) => toggleNumber(row, checked)"
            inline-prompt
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <div class="action-cell">
            <a @click="emit('edit', row)">编辑</a>
            <a class="danger-link" @click="confirmRemoveNumber(row)">删除</a>
          </div>
        </template>
      </el-table-column>
      <template #empty>
        <EmptyState :description="numberEmptyText">
          <template #action>
            <el-button v-if="numberLoadError" type="link" @click="fetchNumbers">重新加载</el-button>
            <el-button v-else-if="numberHasFilter" type="link" @click="resetNumberQuery">清空筛选</el-button>
            <el-button v-else type="primary" @click="emit('create')">新建号码</el-button>
          </template>
        </EmptyState>
      </template>
    </el-table>
    <ListPager
      :page-num="numberPagination.current"
      :page-size="numberPagination.pageSize"
      :total="numberPagination.total"
      @change="onNumberTableChange"
    />

    <template v-if="isMobile">
      <MobileCardList
        :items="numbers"
        :loading="numberLoading"
        :empty-description="numberEmptyText"
      >
        <template #empty-action>
          <el-button v-if="numberLoadError" size="small" @click="fetchNumbers">重新加载</el-button>
          <el-button v-else-if="numberHasFilter" size="small" @click="resetNumberQuery">清空筛选</el-button>
        </template>
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div>
              <div class="xf-mcard__title">{{ item.phone }}</div>
              <div class="xf-mcard__sub">{{ NUMBER_TYPE_OPTIONS.find((opt) => opt.value === item.type)?.label || '主叫显号' }}</div>
            </div>
            <el-switch
              :model-value="item.enabled !== false"
              active-text="启用"
              inactive-text="停用"
              size="small"
              @change="(checked: boolean) => toggleNumber(item, checked)"
              inline-prompt
            />
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row">
              <label>归属地</label>
              <span>{{ item.area || '—' }}</span>
            </div>
          </div>
          <div class="xf-mcard__actions">
            <a @click="emit('edit', item)">编辑</a>
            <a class="danger-link" @click="confirmRemoveNumber(item)">删除</a>
          </div>
        </template>
      </MobileCardList>
    </template>
  </el-tab-pane>
</template>

<style scoped lang="less">
@import './number-shared.less';
</style>
