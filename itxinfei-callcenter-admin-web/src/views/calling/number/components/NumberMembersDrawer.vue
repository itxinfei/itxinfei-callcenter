<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  NUMBER_TYPE_OPTIONS,
  assignNumberPoolNumbers,
  listNumberPoolNumbers,
  nextNumberFromPool,
  pageNumbers,
  removeNumberPoolNumber,
  type CallNumber,
  type NumberPool,
  type NumberPoolRel
} from '@/apis/number'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'

const props = defineProps<{
  open: boolean
  pool: NumberPool | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const { isMobile } = useViewport()

/* ---------------------------- 号码池成员 ---------------------------- */
const membersLoading = ref(false)
const members = ref<NumberPoolRel[]>([])
const options = ref<CallNumber[]>([])
const selectedIds = ref<Id[]>([])
/** 号码 -> 权重。重新打开抽屉时从已有分配回填，保存时按勾选顺序提交，避免覆盖掉用户设过的权重 */
const weightMap = reactive<Record<Id, number>>({})

async function loadMembers() {
  if (!props.pool?.id) return
  const poolId = props.pool.id
  membersLoading.value = true
  try {
    const res = await listNumberPoolNumbers(poolId)
    members.value = res.data ?? []
    selectedIds.value = members.value.map((item) => item.numberId)
    members.value.forEach((item) => {
      weightMap[item.numberId] = normalizeWeight(item.weight)
    })
  } catch (e) {
    members.value = []
    message.error(getErrorMessage(e))
  } finally {
    membersLoading.value = false
  }
}

/** 权重只允许 1-100 的整数，后端同样会校验 */
function normalizeWeight(value?: number | null) {
  if (!value || value < 1) return 1
  if (value > 100) return 100
  return Math.floor(value)
}

/** 分页拉全量启用号码：单页 200 条会漏号，这里按 total 翻页直到取完 */
async function loadNumberOptions() {
  const pageSize = 200
  const maxPages = 50
  const all: CallNumber[] = []
  try {
    for (let pageNum = 1; pageNum <= maxPages; pageNum++) {
      const res = await pageNumbers({ pageNum, pageSize, enabled: true })
      const list = res.data?.list ?? []
      all.push(...list)
      const total = res.data?.total ?? all.length
      if (list.length < pageSize || all.length >= total) break
    }
    options.value = all
  } catch (e) {
    options.value = []
    message.error(getErrorMessage(e))
  }
}

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    selectedIds.value = []
    await Promise.all([loadMembers(), loadNumberOptions()])
  }
)

async function saveMembers() {
  if (!props.pool?.id) return
  try {
    await assignNumberPoolNumbers(
      props.pool.id,
      selectedIds.value.map((numberId) => ({ numberId, weight: normalizeWeight(weightMap[numberId]) }))
    )
    message.success('已保存号码分配')
    await loadMembers()
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function deleteMember(item: NumberPoolRel) {
  const pool = props.pool
  const poolId = pool?.id
  if (!pool || poolId === undefined) return
  confirmAction({
    title: '移出号码池',
    content: `确认把 ${item.phone || '该号码'} 移出「${pool.name}」？移出后不再参与这个池的分配。`,
    okText: '移出',
    onOk: async () => {
      try {
        await removeNumberPoolNumber(poolId, item.numberId)
        delete weightMap[item.numberId]
        message.success('已移出号码池')
        await loadMembers()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/** 按池策略取一个号，验证随机/轮询是否按预期轮转 */
async function tryNextNumber() {
  if (!props.pool?.id) return
  try {
    const res = await nextNumberFromPool(props.pool.id)
    message.success(`取到号码：${res.data?.phone ?? '—'}`)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-drawer
    v-model="visible"
    :title="`号码分配 · ${pool?.name || ''}`"
    :size="isMobile ? '100%' : 640"
  >
    <div class="members">
      <div class="members__hint">
        勾选即加入该池，权重可在下表逐条调整（1-100，越大被抽中概率越高）；保存按覆盖式写入，取消勾选会被移出。
      </div>
      <el-select
        class="xf-w-full"
        v-model="selectedIds"
        multiple
        clearable
        placeholder="选择号码"
      >
        <el-option
          v-for="(opt, optIdx) in options
            .filter((item) => item.id != null)
            .map((item) => ({
              label: `${item.phone}${item.area ? ' · ' + item.area : ''}`,
              value: item.id as Id
            }))
          "
          :key="optIdx"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <div class="members__actions">
        <el-button type="primary" @click="saveMembers">保存分配</el-button>
        <el-button :loading="membersLoading" @click="loadMembers">刷新</el-button>
        <el-button @click="tryNextNumber">测试取号</el-button>
      </div>

      <el-table :data="members" v-loading="membersLoading" row-key="numberId" size="small">
        <el-table-column prop="phone" label="号码">
        </el-table-column>
        <el-table-column label="类型">
          <template #default="{ row }">
            {{ NUMBER_TYPE_OPTIONS.find((item) => item.value === row.type)?.label || '主叫显号' }}
          </template>
        </el-table-column>
        <el-table-column label="权重">
          <template #default="{ row }">
            <el-input-number
              class="xf-w-90"
              v-model="weightMap[row.numberId]"
              :min="1"
              :max="100"
              :precision="0"
              size="small"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <a class="danger" @click="deleteMember(row)">移出</a>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState description="该号码池还没有号码" />
        </template>
      </el-table>
    </div>
  </el-drawer>
</template>

<style scoped lang="less">
@import './number-shared.less';

.members__hint {
  margin-bottom: var(--xf-gap);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.members__actions {
  display: flex;
  gap: var(--xf-gap);
  margin: var(--xf-gap-md) 0;
}
</style>
