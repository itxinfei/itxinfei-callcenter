<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  createQuietPeriod,
  getQuietNow,
  isCrossDay,
  listQuietPeriods,
  quietDurationLabel,
  removeQuietPeriod,
  setQuietPeriodEnabled,
  updateQuietPeriod,
  type QuietPeriodRecord
} from '@/apis/quietPeriod'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListTable from '@/components/ListTable.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()
const { fail, reset: resetFieldErrors, help } = useFieldErrors()

/* 列宽预算：1024 视口侧栏展开时内容区约 688px；720 略超，靠空余列吃掉，不做横向滚动 */
const columns = [
  { key: 'time', label: '时段', width: 180 },
  { key: 'kind', label: '类型', width: 100 },
  { key: 'duration', label: '时长', width: 130 },
  { key: 'enabled', label: '状态', width: 88 },
  { key: 'updateTime', label: '更新时间', width: 150 },
  { key: 'actions', label: '操作', width: 108, align: 'right' as const }
]

const loading = ref(false)
const loadError = ref(false)
const list = ref<QuietPeriodRecord[]>([])

/** 当前是否正在禁呼：顶部一行提示，避免用户以为外呼坏了 */
const nowQuiet = ref(false)
const nowPeriod = ref<QuietPeriodRecord | null>(null)

const hasEnabled = computed(() => list.value.some((item) => item.enabled))

const emptyText = computed(() =>
  loadError.value ? '禁呼时段暂时取不到，稍后重试' : '还没有禁呼时段，外呼全天不限制'
)

async function fetchNow() {
  try {
    const res = await getQuietNow()
    nowQuiet.value = Boolean(res.data?.quiet)
    nowPeriod.value = res.data?.period ?? null
  } catch {
    // 提示位取不到不影响列表，静默降级
    nowQuiet.value = false
    nowPeriod.value = null
  }
}

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await listQuietPeriods()
    list.value = res.data ?? []
  } catch (e) {
    list.value = []
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function refresh() {
  fetchList()
  fetchNow()
}

// ── 启用/停用：失败回滚 ──
const switchLoading = ref<string | number | undefined>(undefined)

async function changeEnabled(record: QuietPeriodRecord, enabled: boolean) {
  switchLoading.value = record.id
  const prev = record.enabled
  record.enabled = enabled
  try {
    await setQuietPeriodEnabled(record.id as Id, enabled)
    message.success(enabled ? '已启用时段，命中会拦截外呼' : '已停用时段，外呼不再拦')
    fetchNow()
  } catch (e) {
    record.enabled = prev
    message.error(getErrorMessage(e))
  } finally {
    switchLoading.value = undefined
  }
}

// ── 新增 / 编辑 ──
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | undefined>(undefined)
const form = reactive({
  startTime: '21:00:00',
  endTime: '09:00:00',
  enabled: true
})

const crossDay = computed(() => isCrossDay(form.startTime, form.endTime))
const durationText = computed(() => quietDurationLabel(form.startTime, form.endTime))

function openCreate() {
  resetFieldErrors()
  editingId.value = undefined
  form.startTime = '21:00:00'
  form.endTime = '09:00:00'
  form.enabled = true
  formVisible.value = true
}

function openEdit(record: QuietPeriodRecord) {
  resetFieldErrors()
  editingId.value = record.id
  form.startTime = record.startTime
  form.endTime = record.endTime
  form.enabled = Boolean(record.enabled)
  formVisible.value = true
}

function validateForm() {
  if (!form.startTime || !form.endTime) return fail('startTime', '请选择起止时间')
  if (form.startTime === form.endTime) return fail('endTime', '起止时间不能相同，否则等于全天或零时段的歧义')
  return false
}

async function submit() {
  if (validateForm()) return
  formLoading.value = true
  try {
    const payload = { startTime: form.startTime, endTime: form.endTime, enabled: form.enabled }
    if (editingId.value === undefined) {
      await createQuietPeriod(payload)
      message.success('已新增禁呼时段')
    } else {
      await updateQuietPeriod({ ...payload, id: editingId.value })
      message.success('已更新禁呼时段')
    }
    formVisible.value = false
    refresh()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: QuietPeriodRecord) {
  confirmAction({
    title: '删除禁呼时段',
    content: `确认删除 ${record.startTime}~${record.endTime} 这个时段？删除后该时间段外呼不再被拦截。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await removeQuietPeriod(record.id as Id)
        message.success('已删除禁呼时段')
        refresh()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function shortTime(value?: string) {
  return value ? String(value).slice(0, 5) : '—'
}

onMounted(() => {
  fetchList()
  fetchNow()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="now-note" :class="nowQuiet ? 'is-quiet' : 'is-open'">
          <el-tag class="now-tag" :type="xfTagType(nowQuiet ? 'orange' : 'green')" size="small">
            {{ nowQuiet ? '正在禁呼' : '当前可外呼' }}
          </el-tag>
          <span class="now-note__text">
            <template v-if="nowQuiet && nowPeriod">
              命中 {{ shortTime(nowPeriod.startTime) }}~{{ shortTime(nowPeriod.endTime) }}，期间外呼会被拦截并记账
            </template>
            <template v-else-if="hasEnabled">当前时间不在任何已启用的禁呼时段内</template>
            <template v-else>未配置启用的时段，外呼全天不受时段限制</template>
          </span>
        </div>
        <div class="toolbar__right">
          <el-button @click="refresh">刷新</el-button>
          <el-button type="primary" @click="openCreate">
            {{ isMobile ? '新增' : '新增时段' }}
          </el-button>
        </div>
      </div>

      <ListTable v-if="!isMobile" :columns="columns" :data="list" :loading="loading" row-key="id" size="small">
        <template #time="{ row }">
          <span class="tabular">{{ shortTime(row.startTime) }} ~ {{ shortTime(row.endTime) }}</span>
        </template>
        <template #kind="{ row }">
          <span :class="isCrossDay(row.startTime, row.endTime) ? 'kind-cross' : 'kind-same'">
            {{ isCrossDay(row.startTime, row.endTime) ? '跨零点' : '当日' }}
          </span>
        </template>
        <template #duration="{ row }">
          {{ quietDurationLabel(row.startTime, row.endTime) }}
        </template>
        <template #enabled="{ row }">
          <el-switch
            size="small"
            :model-value="Boolean(row.enabled)"
            :loading="switchLoading === row.id"
            @change="(val: boolean) => changeEnabled(row, val)"
          />
        </template>
        <template #updateTime="{ row }">
          {{ row.updateTime ? String(row.updateTime).slice(0, 16) : row.createTime ? String(row.createTime).slice(0, 16) : '—' }}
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
              <el-button v-if="loadError" link @click="refresh">重新加载</el-button>
              <el-button v-else type="primary" @click="openCreate">新增时段</el-button>
            </template>
          </EmptyState>
        </template>
      </ListTable>

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ shortTime(item.startTime) }} ~ {{ shortTime(item.endTime) }}</div>
              <div class="xf-mcard__sub">
                {{ isCrossDay(item.startTime, item.endTime) ? '跨零点' : '当日' }} ·
                {{ quietDurationLabel(item.startTime, item.endTime) }}
              </div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>拦截</span>
                <b>
                  <el-switch
                    size="small"
                    :model-value="Boolean(item.enabled)"
                    :loading="switchLoading === item.id"
                    @change="(val: boolean) => changeEnabled(item, val)"
                  />
                </b>
              </div>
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
      :title="editingId === undefined ? '新增禁呼时段' : '编辑禁呼时段'"
      width="480px"
      destroy-on-close
    >
      <el-form label-position="top">
        <el-form-item label="开始时间" required :error="help('startTime')">
          <el-time-picker
            v-model="form.startTime"
            format="HH:mm"
            value-format="HH:mm:ss"
            placeholder="如 21:00"
            class="xf-w-full"
          />
        </el-form-item>
        <el-form-item label="结束时间" required :error="help('endTime')">
          <el-time-picker
            v-model="form.endTime"
            format="HH:mm"
            value-format="HH:mm:ss"
            placeholder="如 09:00"
            class="xf-w-full"
          />
          <div class="form-hint">
            起点晚于终点按跨零点算（如 21:00~09:00），本时段共 {{ durationText }}
            <template v-if="crossDay"> · 跨零点</template>
          </div>
        </el-form-item>
        <el-form-item label="启用拦截">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" inline-prompt />
          <div class="form-hint">停用后该时段不拦截，记录保留；命中会写进「拦截记录」</div>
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
.toolbar__right {
  margin-left: auto;
}

.now-note {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

/* 窄屏提示独占一行，按钮落到下一行，避免说明被挤成一小截 */
@media (max-width: 900px) {
  .now-note {
    flex: 1 1 100%;
  }
}

.now-note__text {
  overflow: hidden;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.now-tag {
  flex: none;
}

.tabular {
  font-variant-numeric: tabular-nums;
}

.kind-cross {
  color: var(--xf-primary);
}

.kind-same {
  color: var(--xf-text-3);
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
