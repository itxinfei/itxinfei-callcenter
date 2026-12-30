<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh } from '@element-plus/icons-vue'
import {
  BILLING_DIMENSION_OPTIONS,
  changeBillingRateEnabled,
  createBillingRate,
  listBillingRates,
  removeBillingRate,
  updateBillingRate,
  type BillingRate
} from '@/apis/billing'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import ListTable from '@/components/ListTable.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { useBillingTargets } from '@/composables/useBillingTargets'
import { xfTagType } from '@/consts/status'
import type { Id } from '@/apis/types'

type Dimension = 'TRUNK' | 'NUMBER'

interface ListColumn {
  key: string
  label: string
  width?: number | string
  align?: 'left' | 'center' | 'right'
  tooltip?: boolean
}

const rateColumns: ListColumn[] = [
  { key: 'dimension', label: '维度', width: 90 },
  { key: 'target', label: '对象', width: 220, tooltip: true },
  { key: 'connectFeeFen', label: '接通费(分/通)', width: 120, align: 'right' },
  { key: 'perMinuteFeeFen', label: '每分钟(分)', width: 110, align: 'right' },
  { key: 'minSeconds', label: '起收(秒)', width: 90, align: 'right' },
  { key: 'roundSeconds', label: '取整(秒)', width: 90, align: 'right' },
  { key: 'enabled', label: '启用', width: 90 },
  { key: 'actions', label: '操作', width: 150 }
]

const { isMobile } = useViewport()
const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const {
  load: loadTargets,
  loadFailed: targetsLoadFailed,
  trunkOptions,
  poolOptions,
  numberOptions,
  poolIdOfNumber,
  targetLabel
} = useBillingTargets()

/** 列表筛选与表单共用一个维度：切维度即换一批对象，避免筛选项和表单各说一套 */
const dimension = ref<Dimension>('TRUNK')

const loading = ref(false)
/** 接口失败不当作「还没有费率」 */
const loadError = ref(false)
const list = ref<BillingRate[]>([])

const dimensionLabel = computed(
  () => BILLING_DIMENSION_OPTIONS.find((item) => item.value === dimension.value)?.label ?? dimension.value
)

const emptyText = computed(() =>
  loadError.value
    ? '费率配置暂时取不到，稍后重试'
    : `还没有${dimensionLabel.value}维度的费率，先给对象配一条`
)

async function fetchRates() {
  // 费率只有整表接口（/billing/rate/list 无分页参数），数据量小，不做分页；
  // 与预算页的 usePagedList 口径不同是接口形态决定的，不是漏改（2026-12-30）
  loading.value = true
  loadError.value = false
  try {
    const res = await listBillingRates(dimension.value)
    list.value = res.data ?? []
  } catch (e) {
    list.value = []
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

watch(dimension, () => {
  fetchRates()
})

/* ------------------------------- 新增 / 编辑 ------------------------------- */

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  dimension: 'TRUNK' as Dimension,
  poolId: '',
  targetId: '' as string | number,
  connectFeeFen: null as number | null,
  perMinuteFeeFen: null as number | null,
  minSeconds: 6,
  roundSeconds: 60,
  enabled: true
})

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  Object.assign(form, {
    dimension: dimension.value,
    poolId: '',
    targetId: '',
    connectFeeFen: null,
    perMinuteFeeFen: null,
    minSeconds: 6,
    roundSeconds: 60,
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: BillingRate) {
  editingId.value = record.id ?? null
  resetFieldErrors()
  const nextDimension: Dimension = record.dimension === 'NUMBER' ? 'NUMBER' : 'TRUNK'
  Object.assign(form, {
    dimension: nextDimension,
    poolId: nextDimension === 'NUMBER' ? poolIdOfNumber.value.get(String(record.targetId)) ?? '' : '',
    targetId: record.targetId === undefined ? '' : String(record.targetId),
    connectFeeFen: record.connectFeeFen ?? null,
    perMinuteFeeFen: record.perMinuteFeeFen ?? null,
    minSeconds: record.minSeconds ?? 6,
    roundSeconds: record.roundSeconds ?? 60,
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

async function submitForm() {
  if (form.dimension === 'NUMBER' && !form.poolId) return failField('poolId', '请先选择号码池')
  if (!form.targetId) return failField('targetId', '请选择费率对象')
  if (form.connectFeeFen === null || form.connectFeeFen < 0) {
    return failField('connectFeeFen', '接通费不能为负')
  }
  if (form.perMinuteFeeFen === null || form.perMinuteFeeFen < 0) {
    return failField('perMinuteFeeFen', '每分钟费率不能为负')
  }
  if (!(form.minSeconds > 0)) return failField('minSeconds', '起收秒数必须为正')
  if (!(form.roundSeconds > 0)) return failField('roundSeconds', '取整秒数必须为正')
  resetFieldErrors()
  formLoading.value = true
  try {
    const payload = {
      id: editingId.value ?? undefined,
      dimension: form.dimension,
      targetId: form.targetId,
      connectFeeFen: Number(form.connectFeeFen),
      perMinuteFeeFen: Number(form.perMinuteFeeFen),
      minSeconds: Number(form.minSeconds),
      roundSeconds: Number(form.roundSeconds),
      enabled: form.enabled
    }
    if (editingId.value) {
      await updateBillingRate(payload)
    } else {
      await createBillingRate(payload)
    }
    message.success('费率已保存')
    formVisible.value = false
    fetchRates()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

/* ------------------------------- 启用 / 删除 ------------------------------- */

const switchLoading = ref<Id | undefined>(undefined)

async function toggleEnabled(record: BillingRate, enabled: boolean) {
  if (!record.id) return
  const id = record.id
  switchLoading.value = id
  const prev = record.enabled !== false
  record.enabled = enabled
  try {
    const res = await changeBillingRateEnabled(id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchRates()
      return
    }
    message.success(enabled ? '费率已启用' : '费率已停用')
  } catch (e) {
    record.enabled = prev
    message.error(getErrorMessage(e))
  } finally {
    switchLoading.value = undefined
  }
}

function confirmRemove(record: BillingRate) {
  confirmAction({
    title: '删除费率',
    okText: '删除',
    content: `确认删除「${targetLabel(record.dimension, record.targetId)}」的费率？删除后该对象将按无费率统计、金额记 0。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeBillingRate(record.id as Id)
        message.success('费率已删除')
        fetchRates()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  // 名称索引与列表并行取，列表不排在大号号码池加载后面
  void loadTargets()
  fetchRates()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">维度</span>
          <el-radio-group v-model="dimension" type="button">
            <el-radio-button
              v-for="opt in BILLING_DIMENSION_OPTIONS"
              :key="opt.value"
              :value="opt.value"
            >
              {{ opt.label }}
            </el-radio-button>
          </el-radio-group>
        </div>
        <div class="toolbar__right">
          <span class="hint">金额＝接通费＋⌈计费分钟⌉×每分钟费率；未配费率的对象只记实际秒数、金额 0</span>
          <el-button @click="fetchRates">
            <Refresh />
            刷新
          </el-button>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建费率' }}
          </el-button>
        </div>
      </div>

      <el-alert
        v-if="targetsLoadFailed"
        type="warning"
        show-icon
        title="线路与号码池暂时取不到，列表里的对象只能显示编号；其余功能不受影响。"
        class="xf-mb-md"
      />

      <ListTable
        v-if="!isMobile"
        :columns="rateColumns"
        :data="list"
        :loading="loading"
        :row-key="(row: Record<string, unknown>) => String(row.id ?? `${row.dimension}-${row.targetId}`)"
        size="small"
      >
        <template #dimension="{ row }">
          <el-tag size="small" :type="xfTagType(row.dimension === 'NUMBER' ? 'orange' : 'blue')">
            {{ row.dimension === 'NUMBER' ? '号码' : '线路' }}
          </el-tag>
        </template>
        <template #target="{ row }">{{ targetLabel(row.dimension, row.targetId) }}</template>
        <template #enabled="{ row }">
          <el-switch
            :model-value="row.enabled !== false"
            size="small"
            :loading="switchLoading === row.id"
            @change="(value: boolean) => toggleEnabled(row, value)"
          />
        </template>
        <template #actions="{ row }">
          <div class="action-cell">
            <a @click="openEdit(row)">编辑</a>
            <a class="danger-link" @click="confirmRemove(row)">删除</a>
          </div>
        </template>
        <template #empty>
          <EmptyState :description="emptyText">
            <template #action>
              <el-button v-if="loadError" link @click="fetchRates">重新加载</el-button>
              <el-button v-else link @click="openCreate">先建一条</el-button>
            </template>
          </EmptyState>
        </template>
      </ListTable>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <el-button v-if="loadError" link @click="fetchRates">重新加载</el-button>
            <el-button v-else link @click="openCreate">先建一条</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ targetLabel(item.dimension, item.targetId) }}</div>
                <div class="xf-mcard__sub">
                  {{ item.dimension === 'NUMBER' ? '号码维度' : '线路维度' }}
                </div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
                size="small"
                :loading="switchLoading === item.id"
                @change="(value: boolean) => toggleEnabled(item, value)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>接通费</span><b>{{ item.connectFeeFen ?? 0 }} 分/通</b></div>
              <div class="xf-mcard__row"><span>每分钟</span><b>{{ item.perMinuteFeeFen ?? 0 }} 分</b></div>
              <div class="xf-mcard__row"><span>起收</span><b>{{ item.minSeconds ?? 6 }} 秒</b></div>
              <div class="xf-mcard__row"><span>取整</span><b>{{ item.roundSeconds ?? 60 }} 秒</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
      </template>
    </div>

    <el-dialog
      v-model="formVisible"
      :title="editingId ? '编辑费率' : '新建费率'"
      width="560px"
      class="xf-modal-scroll"
    >
      <el-form label-position="top">
        <el-form-item label="计费维度" required>
          <el-radio-group v-model="form.dimension" type="button">
            <el-radio-button
              v-for="opt in BILLING_DIMENSION_OPTIONS"
              :key="opt.value"
              :value="opt.value"
            >
              {{ opt.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.dimension === 'TRUNK'" label="线路" required :error="fieldHelp('targetId')">
          <el-select v-model="form.targetId" placeholder="选择要计费的线路" class="xf-w-full">
            <el-option v-for="opt in trunkOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <template v-else>
          <el-form-item label="号码池" required :error="fieldHelp('poolId')">
            <el-select v-model="form.poolId" placeholder="先选号码池" class="xf-w-full">
              <el-option v-for="opt in poolOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="号码" required :error="fieldHelp('targetId')">
            <el-select
              v-model="form.targetId"
              placeholder="再选池内号码"
              class="xf-w-full"
              :disabled="!form.poolId"
            >
              <el-option
                v-for="opt in numberOptions(form.poolId)"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item label="接通费（分/通）" required :error="fieldHelp('connectFeeFen')">
          <el-input-number v-model="form.connectFeeFen" :min="0" :precision="0" :step="1" class="xf-w-200" />
        </el-form-item>
        <el-form-item label="每分钟费率（分/分钟）" required :error="fieldHelp('perMinuteFeeFen')">
          <el-input-number v-model="form.perMinuteFeeFen" :min="0" :precision="0" :step="1" class="xf-w-200" />
        </el-form-item>
        <el-form-item label="起收秒数">
          <el-input-number v-model="form.minSeconds" :min="0" :precision="0" :step="1" class="xf-w-200" />
          <div class="form-hint">不足这个秒数不计费，留空/0 时后端按默认 6 秒。</div>
        </el-form-item>
        <el-form-item label="取整秒数">
          <el-input-number v-model="form.roundSeconds" :min="1" :precision="0" :step="1" class="xf-w-200" />
          <div class="form-hint">计费时长向上取整到此秒数的整数倍，默认 60 秒。</div>
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <p class="tip">
        同一维度下每个对象只允许一条费率，重复对象后端会拒绝。号码维度的归属键（call_info.number_pool_id）暂无写入来源，
        当前只会生成线路维度账单。
      </p>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
}

.hint {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.danger-link {
  color: var(--xf-danger);
}

.form-hint {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
  color: var(--xf-text-3);
}

.tip {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}
</style>
