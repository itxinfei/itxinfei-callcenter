<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { List, Plus, Refresh } from '@element-plus/icons-vue'
import {
  NUMBER_POOL_TYPE_OPTIONS,
  changeNumberPoolEnabled,
  pageNumberPools,
  removeNumberPool,
  type NumberPool
} from '@/apis/number'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'

const emit = defineEmits<{
  (e: 'create'): void
  (e: 'edit', record: NumberPool): void
  (e: 'members', record: NumberPool): void
}>()

const { isMobile } = useViewport()

/* =============================== 号码池 =============================== */
const poolLoading = ref(false)
/** 接口失败不当作"没有号码池" */
const poolLoadError = ref(false)
const pools = ref<NumberPool[]>([])
const poolTotal = ref(0)
const poolQuery = reactive({
  name: '',
  type: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const poolPagination = computed(() => ({
  current: poolQuery.pageNum,
  pageSize: poolQuery.pageSize,
  total: poolTotal.value,
}))

const poolHasFilter = computed(
  () => Boolean(poolQuery.name || poolQuery.type != null || poolQuery.enabled != null)
)

const poolEmptyText = computed(() =>
  poolLoadError.value
    ? '号码池暂时取不到，稍后重试'
    : poolHasFilter.value
      ? '没有符合条件的号码池，换个条件试试'
      : '还没有号码池'
)

async function fetchPools() {
  poolLoading.value = true
  poolLoadError.value = false
  try {
    const res = await pageNumberPools({ ...poolQuery })
    pools.value = res.data?.list ?? []
    poolTotal.value = res.data?.total ?? 0
  } catch (e) {
    pools.value = []
    poolTotal.value = 0
    poolLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    poolLoading.value = false
  }
}

function searchPools() {
  poolQuery.pageNum = 1
  fetchPools()
}

function resetPoolQuery() {
  poolQuery.name = ''
  poolQuery.type = undefined
  poolQuery.enabled = undefined
  poolQuery.pageNum = 1
  poolQuery.pageSize = 20
  fetchPools()
}

function onPoolTableChange(current = 1, pageSize = 20){
  poolQuery.pageNum = current ?? 1
  poolQuery.pageSize = pageSize ?? 20
  fetchPools()
}

async function togglePool(record: NumberPool, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeNumberPoolEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchPools()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemovePool(record: NumberPool) {
  confirmAction({
    title: '删除号码池',
    okText: '删除',
    content: `确认删除「${record.name}」？池内号码关系会一并清理。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeNumberPool(record.id as Id)
        message.success(`已删除号码池 ${record.name}`)
        fetchPools()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

defineExpose({ fetchPools })
</script>

<template>
  <el-tab-pane name="pool" label="号码池">
    <div class="toolbar">
      <div class="xf-field">
        <span class="xf-field__label">号码池</span>
        <el-input class="xf-w-160" v-model="poolQuery.name" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">策略</span>
        <el-select
          class="xf-w-120"
          v-model="poolQuery.type"
          clearable
          placeholder="全部"
        >
          <el-option
            v-for="(opt, optIdx) in NUMBER_POOL_TYPE_OPTIONS"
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
          v-model="poolQuery.enabled"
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
      <el-button type="primary" @click="searchPools">查询</el-button>
      <el-button @click="resetPoolQuery">
        <Refresh />
        重置
      </el-button>
      <div class="toolbar__right">
        <el-button type="primary" @click="emit('create')">
          <Plus />
          新建号码池
        </el-button>
      </div>
    </div>

    <el-table v-if="!isMobile" :data="pools" v-loading="poolLoading" row-key="id" size="small">
      <el-table-column prop="name" label="号码池名称" show-overflow-tooltip>
      </el-table-column>
      <el-table-column label="取号策略">
        <template #default="{ row }">
          {{ NUMBER_POOL_TYPE_OPTIONS.find((item) => item.value === row.type)?.label || '随机' }}
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" show-overflow-tooltip>
      </el-table-column>
      <el-table-column label="启用">
        <template #default="{ row }">
          <el-switch
            :model-value="row.enabled !== false"
            active-text="启用"
            inactive-text="停用"
            size="small"
            @change="(checked: boolean) => togglePool(row, checked)"
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <div class="action-cell">
            <a @click="emit('edit', row)">编辑</a>
            <el-dropdown trigger="click">
              <a @click.prevent>更多</a>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item key="members" @click="emit('members', row)">
                    <List />
                    号码
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <a class="danger-link" @click="confirmRemovePool(row)">删除</a>
          </div>
        </template>
      </el-table-column>
      <template #empty>
        <EmptyState :description="poolEmptyText">
          <template #action>
            <el-button v-if="poolLoadError" link @click="fetchPools">重新加载</el-button>
            <el-button v-else-if="poolHasFilter" link @click="resetPoolQuery">清空筛选</el-button>
            <el-button v-else type="primary" @click="emit('create')">新建号码池</el-button>
          </template>
        </EmptyState>
      </template>
    </el-table>

    <template v-if="isMobile">
      <MobileCardList
        :items="pools"
        :loading="poolLoading"
        :empty-description="poolEmptyText"
      >
        <template #empty-action>
          <el-button v-if="poolLoadError" size="small" @click="fetchPools">重新加载</el-button>
          <el-button v-else-if="poolHasFilter" size="small" @click="resetPoolQuery">清空筛选</el-button>
        </template>
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div>
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ NUMBER_POOL_TYPE_OPTIONS.find((opt) => opt.value === item.type)?.label || '随机' }}</div>
            </div>
            <el-switch
              :model-value="item.enabled !== false"
              active-text="启用"
              inactive-text="停用"
              size="small"
              inline-prompt
              @change="(checked: boolean) => togglePool(item, checked)"
            />
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row xf-mcard__row--full">
              <label>描述</label>
              <span>{{ item.description || '—' }}</span>
            </div>
          </div>
          <div class="xf-mcard__actions">
            <a @click="emit('edit', item)">编辑</a>
            <el-dropdown trigger="click" placement="top-end">
              <a @click.prevent>更多</a>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item key="members" @click="emit('members', item)">号码</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <a class="danger-link" @click="confirmRemovePool(item)">删除</a>
          </div>
        </template>
      </MobileCardList>
    </template>
      <ListPager
      :page-num="poolPagination.current"
      :page-size="poolPagination.pageSize"
      :total="poolPagination.total"
      @change="onPoolTableChange"
    />
  </el-tab-pane>
</template>

<style scoped lang="less">
@import './number-shared.less';
</style>
