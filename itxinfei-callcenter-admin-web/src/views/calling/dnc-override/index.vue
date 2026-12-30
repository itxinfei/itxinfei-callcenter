<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createDncOverride,
  DNC_OVERRIDE_EFFECT_OPTIONS,
  DNC_OVERRIDE_MODE_OPTIONS,
  dncOverrideEffectLabel,
  dncOverrideModeLabel,
  normalizeDncPhone,
  pageDncOverrides,
  removeDncOverride,
  updateDncOverride,
  type DncOverrideRecord
} from '@/apis/dnc'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import ListTable from '@/components/ListTable.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()
const { fail, reset: resetFieldErrors, help } = useFieldErrors()
/* 手机端筛选默认收起，首屏优先露出列表 */
const filtersOpen = ref(false)

const loading = ref(false)
/** 接口失败不当作「还没有覆盖」 */
const loadError = ref(false)
const list = ref<DncOverrideRecord[]>([])
const total = ref(0)
const query = reactive({
  phone: '',
  mode: undefined as string | undefined,
  effect: undefined as string | undefined,
  pageNum: 1,
  pageSize: 20
})

const MODE_OPTIONS = DNC_OVERRIDE_MODE_OPTIONS
const EFFECT_OPTIONS = DNC_OVERRIDE_EFFECT_OPTIONS

/* 主列只放号码/模式/效力/失效/操作；创建时间下沉为号码列副行，避免 1024 视口横向滚动 */
const columns = [
  { key: 'phone', label: '号码', width: 200 },
  { key: 'mode', label: '模式', width: 84 },
  { key: 'effect', label: '效力', width: 130 },
  { key: 'expireTime', label: '失效时间', width: 150 },
  { key: 'actions', label: '操作', width: 100, align: 'right' as const }
]

const pagination = computed(() => ({
  pageNum: query.pageNum,
  pageSize: query.pageSize,
  total: total.value
}))

function formatTime(value?: string) {
  if (!value) return '—'
  return String(value).slice(0, 16)
}

/** 单次/长期没有绝对时刻，用文字说明更准确 */
const expireText = computed(() => (record: DncOverrideRecord) => {
  if (record.effect === 'single') return '命中即失效'
  if (record.effect === 'permanent') return '长期有效'
  return formatTime(record.expireTime)
})

const hasFilter = computed(
  () => Boolean(query.phone.trim()) || Boolean(query.mode) || Boolean(query.effect)
)

const emptyText = computed(() =>
  loadError.value
    ? '覆盖记录暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有覆盖记录，换个条件再试'
      : '还没有人工覆盖，需要临时放行或拉黑时加一条'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageDncOverrides({
      ...query,
      phone: query.phone.trim() || undefined,
      mode: query.mode || undefined,
      effect: query.effect || undefined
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
  query.phone = ''
  query.mode = undefined
  query.effect = undefined
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onPageChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

// ── 新增 / 编辑 ──
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | undefined>(undefined)
const form = reactive({
  phone: '',
  mode: 'allow',
  effect: 'single'
})

/** 输入时实时显示规范化结果，口径与后端一致（只留数字、剥 86 前缀） */
const normalizedPreview = computed(() => {
  const digits = normalizeDncPhone(form.phone)
  return form.phone.trim() && digits ? digits : ''
})

const effectHint = computed(() => dncOverrideEffectLabel(form.effect))

function openCreate() {
  resetFieldErrors()
  editingId.value = undefined
  form.phone = ''
  form.mode = 'allow'
  form.effect = 'single'
  formVisible.value = true
}

function openEdit(record: DncOverrideRecord) {
  resetFieldErrors()
  editingId.value = record.id
  form.phone = record.phone
  form.mode = record.mode
  form.effect = record.effect
  formVisible.value = true
}

function validateForm() {
  const digits = normalizeDncPhone(form.phone)
  if (!digits) return fail('phone', '请填写被叫号码（至少包含数字）')
  if (digits.length < 5) return fail('phone', '号码至少 5 位数字，请确认是否输入完整')
  return false
}

async function submit() {
  if (validateForm()) return
  formLoading.value = true
  try {
    const payload = {
      // 提交规范化后的号码，和后端入库口径一致
      phone: normalizeDncPhone(form.phone),
      mode: form.mode,
      effect: form.effect
    }
    if (editingId.value === undefined) {
      await createDncOverride(payload)
      message.success('已新增覆盖，外呼时按它裁决')
    } else {
      await updateDncOverride({ ...payload, id: editingId.value })
      message.success('覆盖已更新')
    }
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: DncOverrideRecord) {
  const meaning = record.mode === 'block' ? '拉黑' : '放行'
  confirmAction({
    title: '删除覆盖',
    content: `确认删除对 ${record.phone} 的「${meaning}」覆盖？之后该号码按全局/租户名单判定。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeDncOverride(record.id as Id)
        message.success('已删除覆盖')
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

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <template v-if="!isMobile || filtersOpen">
          <el-input
            v-model="query.phone"
            placeholder="号码，模糊匹配"
            clearable
            class="filter-input"
            @keyup.enter="search"
          />
          <el-select v-model="query.mode" placeholder="模式" clearable class="filter-select">
            <el-option
              v-for="item in MODE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <el-select v-model="query.effect" placeholder="效力" clearable class="filter-select">
            <el-option
              v-for="item in EFFECT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <el-button @click="search">
            <Search />
            {{ isMobile ? '查询' : '查询' }}
          </el-button>
          <el-button link @click="resetQuery">重置</el-button>
        </template>
        <div class="toolbar__right">
          <el-button v-if="isMobile" link @click="filtersOpen = !filtersOpen">
            {{ filtersOpen ? '收起筛选' : '筛选' }}
          </el-button>
          <el-button aria-label="刷新" @click="fetchList">
            <Refresh />
            <template v-if="!isMobile">刷新</template>
          </el-button>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新增' : '新增覆盖' }}
          </el-button>
        </div>
      </div>

      <ListTable v-if="!isMobile" :columns="columns" :data="list" :loading="loading" row-key="id" size="small">
        <template #phone="{ row }">
          <div class="phone-cell">
            <span class="tabular">{{ row.phone }}</span>
            <span class="phone-cell__sub">{{ formatTime(row.createTime) }}</span>
          </div>
        </template>
        <template #mode="{ row }">
          <el-tag :type="xfTagType(row.mode === 'block' ? 'red' : 'green')" size="small">
            {{ dncOverrideModeLabel(row.mode) }}
          </el-tag>
        </template>
        <template #effect="{ row }">
          <el-tag :type="xfTagType(row.effect === 'single' ? 'orange' : row.effect === 'day' ? 'blue' : 'default')" size="small">
            {{ dncOverrideEffectLabel(row.effect) }}
          </el-tag>
        </template>
        <template #expireTime="{ row }">
          <span class="tabular">{{ expireText(row) }}</span>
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
              <el-button v-if="loadError" link @click="fetchList">重新加载</el-button>
              <el-button v-else type="primary" @click="openCreate">新增覆盖</el-button>
            </template>
          </EmptyState>
        </template>
      </ListTable>

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title tabular">{{ item.phone }}</div>
              <div class="xf-mcard__sub">
                <el-tag :type="xfTagType(item.mode === 'block' ? 'red' : 'green')" size="small">
                  {{ dncOverrideModeLabel(item.mode) }}
                </el-tag>
                <el-tag
                  :type="xfTagType(item.effect === 'single' ? 'orange' : item.effect === 'day' ? 'blue' : 'default')"
                  size="small"
                >
                  {{ dncOverrideEffectLabel(item.effect) }}
                </el-tag>
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>失效</span>
                <b class="tabular">{{ expireText(item) }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>创建</span>
                <b>{{ formatTime(item.createTime) }}</b>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
      </template>

      <ListPager
        v-if="total > 0"
        :page-num="pagination.pageNum"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onPageChange"
      />
    </div>

    <el-dialog
      v-model="formVisible"
      :title="editingId === undefined ? '新增人工覆盖' : '编辑人工覆盖'"
      width="480px"
      destroy-on-close
    >
      <el-form label-position="top">
        <el-form-item label="被叫号码" required :error="help('phone')">
          <el-input v-model="form.phone" placeholder="如 13800001234，可带 +86 / 横线" clearable />
          <div v-if="normalizedPreview" class="form-hint">按 {{ normalizedPreview }} 判定（与名单同一套规范化）</div>
        </el-form-item>
        <el-form-item label="模式" required>
          <el-radio-group v-model="form.mode">
            <el-radio v-for="item in MODE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio>
          </el-radio-group>
          <div class="form-hint">覆盖优先于全局/租户名单；放行用于名单误伤，拉黑用于临时禁呼</div>
        </el-form-item>
        <el-form-item label="效力" required>
          <el-select v-model="form.effect" class="xf-w-full">
            <el-option
              v-for="item in EFFECT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <div class="form-hint">
            {{ effectHint }}；失效时间由系统按效力推导，不用手填
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--xf-gap-sm);
}

.filter-input {
  width: 180px;
}

.filter-select {
  width: 140px;
}

.toolbar__right {
  margin-left: auto;
}

.tabular {
  font-variant-numeric: tabular-nums;
}

.phone-cell {
  display: flex;
  flex-direction: column;
  line-height: 1.4;

  &__sub {
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }
}

.danger-link {
  color: var(--xf-danger, #dc2626);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.form-hint {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}
</style>
