<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import dayjs from 'dayjs'
import {
  CUSTOMER_LEVEL_COLORS,
  CUSTOMER_LEVEL_LABELS,
  dialCustomer,
  pageCustomer,
  removeCustomer,
  saveCustomer,
  updateCustomer,
  type Customer
} from '@/apis/customer'
import { pageSeats, type Seat } from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 1320 以下内容区不足 1080：收掉「公司/标签/备注」，都留在编辑弹窗里；实测 1280 宽列超容器 32px */
const { isMobile: isNarrowTable } = useViewport(1320)

const loading = ref(false)
/** 接口失败不当作"还没有客户档案" */
const loadError = ref(false)
const list = ref<Customer[]>([])
const total = ref(0)
const query = reactive({
  keyword: '',
  level: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})


const hasFilter = computed(() => Boolean(query.keyword.trim()) || query.level !== undefined)

function resetFilter() {
  query.keyword = ''
  query.level = undefined
  query.pageNum = 1
  query.pageSize = 20
  load()
}

const emptyText = computed(() =>
  loadError.value
    ? '客户档案暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有客户档案，换个关键词再试'
      : '还没有客户档案，接完电话顺手记一条'
)

async function load() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageCustomer({
      keyword: query.keyword.trim() || undefined,
      level: query.level,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    message.error(getErrorMessage(e))
    list.value = []
    total.value = 0
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function reload() {
  query.pageNum = 1
  load()
}

/** 其它列表页都有重置，这里补上：清掉关键词与等级再回到第一页 */
function resetQuery() {
  query.keyword = ''
  query.level = undefined
  query.pageNum = 1
  load()
}

function onPageChange(page: number, size: number) {
  query.pageNum = page
  query.pageSize = size
  load()
}

function tagList(tags?: string) {
  if (!tags) return []
  return tags
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item)
}

function formatTime(value?: string) {
  return value ? dayjs(value).format('MM-DD HH:mm') : '—'
}

/* ── 建档 / 编辑 ── */
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | string | null>(null)
const form = reactive({
  phone: '',
  name: '',
  company: '',
  tags: '',
  level: 1,
  remark: ''
})

function resetForm() {
  form.phone = ''
  form.name = ''
  form.company = ''
  form.tags = ''
  form.level = 1
  form.remark = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

function openEdit(row: Customer) {
  editingId.value = row.id
  resetFieldErrors()
  form.phone = ''
  form.name = row.name ?? ''
  form.company = row.company ?? ''
  form.tags = row.tags ?? ''
  form.level = row.level ?? 1
  form.remark = row.remark ?? ''
  formVisible.value = true
}

async function submitForm() {
  if (!editingId.value && !form.phone.trim()) return failField('phone', '号码不能为空')
  resetFieldErrors()
  saving.value = true
  const payload = {
    phone: form.phone.trim(),
    name: form.name.trim(),
    company: form.company.trim(),
    tags: form.tags.trim(),
    level: form.level,
    remark: form.remark.trim()
  }
  try {
    if (editingId.value) {
      await updateCustomer({ id: editingId.value, ...payload })
      message.success('客户档案已保存')
    } else {
      await saveCustomer(payload)
      message.success('客户档案已创建')
    }
    formVisible.value = false
    reload()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    saving.value = false
  }
}

function confirmRemove(row: Customer) {
  confirmAction({
    title: '删除客户档案',
    content: `确定删除 ${row.maskedPhone} 的档案？删除后弹屏不再显示姓名和标签。`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    onOk: async () => {
      try {
        await removeCustomer(row.id)
        message.success('客户档案已删除')
        load()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ── 回拨 ── */
const SEAT_STATUS_LABELS: Record<number, string> = {
  0: '离线',
  1: '空闲',
  2: '通话中',
  3: '小休',
  4: '话后处理'
}

const dialVisible = ref(false)
const dialing = ref(false)
const dialRow = ref<Customer | null>(null)
const dialSeatId = ref<number | string | undefined>(undefined)
const seatOptions = ref<Seat[]>([])
const seatLoading = ref(false)

/** 号码不进浏览器：只把客户 id 交给后端，由后端取全号再拨 */
async function openDial(row: Customer) {
  dialRow.value = row
  dialVisible.value = true
  dialSeatId.value = undefined
  seatLoading.value = true
  try {
    const res = await pageSeats({ pageNum: 1, pageSize: 100, enabled: true })
    seatOptions.value = res.data?.list ?? []
    // 优先落到空闲坐席，省掉每次手选
    dialSeatId.value = seatOptions.value.find((seat) => seat.status === 1)?.id
  } catch (e) {
    message.error(getErrorMessage(e))
    seatOptions.value = []
  } finally {
    seatLoading.value = false
  }
}

async function submitDial() {
  if (!dialRow.value) return
  if (dialSeatId.value === undefined || dialSeatId.value === null) {
    return failField('seatId', '请先选择坐席')
  }
  resetFieldErrors()
  dialing.value = true
  try {
    await dialCustomer(dialRow.value.id, dialSeatId.value)
    message.success('已呼起坐席话机，接听后自动拨客户')
    dialVisible.value = false
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    dialing.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="customer-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          class="xf-w-240"
          placeholder="姓名 / 公司 / 号码片段 / 标签"
          clearable
          @keyup.enter="reload"
        />
        <el-select v-model="query.level" class="xf-w-130" placeholder="全部等级" clearable>
          <el-option :value="1">普通</el-option>
          <el-option :value="2">重点</el-option>
          <el-option :value="3">VIP</el-option>
        </el-select>
        <!-- 主操作贴右，与工单、线路、号码等列表页保持同一位置 -->
        <div class="toolbar__right">
          <el-button type="primary" @click="reload">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
          <el-button type="primary" plain @click="openCreate">新建档案</el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="maskedPhone" label="客户号码" width="140">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="姓名" width="110" show-overflow-tooltip>
        <template #default="{ row }">
        <span :class="{ muted: !row.name }">{{ row.name || '—' }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="等级" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(CUSTOMER_LEVEL_COLORS[row.level ?? 1])">
        {{ CUSTOMER_LEVEL_LABELS[row.level ?? 1] }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="通话" width="100" align="right">
        <template #default="{ row }">
        <span>{{ row.totalCalls ?? 0 }} 次</span>
        <span class="muted"> · 接 {{ row.connectedCalls ?? 0 }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <el-button link size="small" @click="openDial(row)">回拨</el-button>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="edit" @click="openEdit(row)">编辑</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="maskedPhone" label="客户号码" width="140">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="姓名" width="100">
        <template #default="{ row }">
        <span :class="{ muted: !row.name }">{{ row.name || '—' }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="公司" show-overflow-tooltip>
        <template #default="{ row }">
        <span :class="{ muted: !row.company }">{{ row.company || '—' }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="标签" width="160">
        <template #default="{ row }">
        <el-space v-if="tagList(row.tags).length" wrap size="small">
        <el-tag v-for="tag in tagList(row.tags)" :key="tag">{{ tag }}</el-tag>
        </el-space>
        <span v-else class="muted">—</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="等级" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(CUSTOMER_LEVEL_COLORS[row.level ?? 1])">
        {{ CUSTOMER_LEVEL_LABELS[row.level ?? 1] }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="备注" show-overflow-tooltip>
        <template #default="{ row }">
        <span :class="{ muted: !row.remark }">{{ row.remark || '—' }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="通话" width="120" align="right">
        <template #default="{ row }">
        <span>{{ row.totalCalls ?? 0 }} 次</span>
        <span class="muted"> · 接 {{ row.connectedCalls ?? 0 }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="更新时间" width="130">
        <template #default="{ row }">
        <span class="muted">{{ formatTime(row.updateTime) }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="150">
        <template #default="{ row }">
        <div class="action-cell">
        <el-button link size="small" @click="openDial(row)">回拨</el-button>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="edit" @click="openEdit(row)">编辑</el-dropdown-item>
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
        <el-button v-if="loadError" link @click="load">重新加载</el-button>
        <el-button v-else-if="hasFilter" link @click="resetFilter">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建档案</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <el-button v-if="loadError" link @click="load">重新加载</el-button>
            <el-button v-else-if="hasFilter" link @click="resetFilter">清空筛选</el-button>
            <el-button v-else type="primary" @click="openCreate">新建档案</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.maskedPhone || '—' }}</div>
                <div class="xf-mcard__sub">{{ item.name || '未填姓名' }}{{ item.company ? ` · ${item.company}` : '' }}</div>
              </div>
              <el-tag :type="xfTagType(CUSTOMER_LEVEL_COLORS[item.level ?? 1])">
                {{ CUSTOMER_LEVEL_LABELS[item.level ?? 1] }}
              </el-tag>
            </div>
            <div class="xf-mcard__rows">
              <!-- 空值行不占位置：移动端一屏能多看两条，标签/备注没填就不必留一行「—」 -->
              <div v-if="tagList(item.tags).length" class="xf-mcard__row xf-mcard__row--full">
                <label>标签</label>
                <span>{{ tagList(item.tags).join(' / ') }}</span>
              </div>
              <div v-if="item.remark" class="xf-mcard__row xf-mcard__row--full">
                <label>备注</label>
                <span>{{ item.remark }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>更新时间</label>
                <span>{{ formatTime(item.updateTime) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>通话</label>
                <span>{{ item.totalCalls ?? 0 }} 次 · 接通 {{ item.connectedCalls ?? 0 }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openDial(item)">回拨</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="edit" @click="openEdit(item)">编辑</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
      </template>

      <!-- 分页放在列表之后：移动端不压到卡片上方，桌面端仍在表格下方 -->
      <ListPager
        :page-num="query.pageNum"
        :page-size="query.pageSize"
        :total="total"
        @change="onPageChange"
      />
    </div>

    <el-dialog
 v-model="dialVisible"
 title="回拨客户"
 width="480px"
      
      
      
    >
      <el-form label-position="top">
        <el-form-item label="客户">
          <span class="muted">
            {{ dialRow?.maskedPhone || '—' }}{{ dialRow?.name ? ` · ${dialRow.name}` : '' }}
          </span>
        </el-form-item>
        <el-form-item label="用哪个坐席的话机拨" required  :error="fieldHelp('seatId')">
          <el-select
 v-model="dialSeatId"
            :loading="seatLoading"
 placeholder="先选坐席，优先空闲"
 filterable
            
          >
            <el-option
 v-for="seat in seatOptions"
              :key="seat.id"
              :value="seat.id"
              :label="`${seat.seatNo} ${seat.name}`"
            >
              {{ seat.seatNo }} · {{ seat.name }}（{{ SEAT_STATUS_LABELS[seat.status ?? 0] }}）
            </el-option>
          </el-select>
        </el-form-item>
        <div class="muted">坐席话机接听后自动拨客户，全程号码不出服务端。</div>
      </el-form>
    <template #footer>
          <el-button @click="dialVisible = false">取消</el-button>
          <el-button type="primary" :loading="dialing" @click="submitDial">呼叫</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="formVisible"
          
    :title="editingId ? '编辑档案' : '新建档案'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-form-item :label="editingId ? '号码（留空表示不改）' : '号码'" :required="!editingId"  :error="fieldHelp('phone')">
          <el-input v-model="form.phone" placeholder="客户完整号码，档案里存全号，页面只显示脱敏值" />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.name" placeholder="可留空" />
        </el-form-item>
        <el-form-item label="公司">
          <el-input v-model="form.company" placeholder="可留空" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tags" placeholder="逗号分隔，例如：老客户,售后,催发票" />
        </el-form-item>
        <el-form-item label="等级">
          <el-radio-group v-model="form.level">
            <el-radio :value="1">普通</el-radio>
            <el-radio :value="2">重点</el-radio>
            <el-radio :value="3">VIP</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input type="textarea" v-model="form.remark" :rows="3" placeholder="上次聊了什么、有什么忌讳" />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="submitForm">确定</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.customer-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.muted {
  color: var(--xf-text-3);
}

.danger-link {
  color: var(--xf-danger);
}
</style>
