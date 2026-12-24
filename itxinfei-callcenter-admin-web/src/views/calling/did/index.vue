<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, Refresh, CircleCheckFilled } from '@element-plus/icons-vue'
import {
  changeDidEnabled,
  checkDid,
  createDid,
  pageDids,
  removeDid,
  updateDid,
  type CallDid,
  type DidCheckResult,
  type LongId
} from '@/apis/did'
import { listTrunks, type CallTrunk } from '@/apis/trunk'
import { pageRoutes, type CallRoute } from '@/apis/route'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { xfTagType } from '@/consts/status'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"DID 库是空" */
const loadError = ref(false)
const list = ref<CallDid[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「绑定路由/说明」，号码与线路各留 170 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出号码列表 */
const filtersOpen = ref(false)
const query = reactive({
  phone: '',
  trunkId: undefined as LongId | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const trunks = ref<CallTrunk[]>([])
const routes = ref<CallRoute[]>([])

const inboundTrunks = computed(() =>
  trunks.value.filter((item) => item.trunkType === 1 || item.trunkType === 3)
)
const trunkOptions = computed(() =>
  inboundTrunks.value.map((item) => ({ label: `${item.name}（${item.endpoint || `trunk_${item.id}`}）`, value: String(item.id) }))
)
const routeOptions = computed(() =>
  routes.value.map((item) => ({ label: `${item.name}（${item.routeNum}）`, value: String(item.id) }))
)


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

/** 是否带了筛选条件 */
const hasFilter = computed(
  () => Boolean(query.phone) || query.trunkId !== undefined || query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? 'DID 列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有 DID 号码，换个条件再试'
      : '还没有 DID 数据，先登记一个对外号码'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageDids({ ...query })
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

async function fetchOptions() {
  try {
    const [trunkRes, routeRes] = await Promise.all([
      listTrunks(),
      pageRoutes({ type: 1, enabled: true, pageNum: 1, pageSize: 100 })
    ])
    trunks.value = trunkRes.data ?? []
    routes.value = routeRes.data?.list ?? []
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.phone = ''
  query.trunkId = undefined
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

function handleTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<LongId | null>(null)
const form = reactive<CallDid>({
  phone: '',
  trunkId: '',
  routeId: null,
  description: '',
  enabled: true
})

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  Object.assign(form, {
    phone: '',
    trunkId: inboundTrunks.value[0]?.id ? String(inboundTrunks.value[0].id) : '',
    routeId: null,
    description: '',
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: CallDid) {
  editingId.value = record.id ?? null
  resetFieldErrors()
  Object.assign(form, {
    phone: record.phone,
    trunkId: String(record.trunkId),
    routeId: record.routeId ? String(record.routeId) : null,
    description: record.description ?? '',
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

async function submitForm() {
  if (!form.phone?.trim()) return failField('phone', '呼入号码不能为空')
  if (!form.trunkId) return failField('trunkId', '请选择所属线路')
  resetFieldErrors()
  formLoading.value = true
  try {
    const payload = {
      ...form,
      phone: form.phone.trim(),
      routeId: form.routeId || null
    }
    if (editingId.value) {
      await updateDid({ ...payload, id: editingId.value })
    } else {
      await createDid(payload)
    }
    message.success('DID 已保存')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const switchLoading = ref<LongId | undefined>(undefined)

async function toggleEnabled(record: CallDid, enabled: boolean) {
  if (!record.id) return
  const id = record.id
  switchLoading.value = id
  const prev = record.enabled !== false
  record.enabled = enabled
  try {
    const res = await changeDidEnabled(id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    message.success(enabled ? 'DID 已启用' : 'DID 已停用')
  } catch (e) {
    record.enabled = prev
    message.error(getErrorMessage(e))
  } finally {
    switchLoading.value = undefined
  }
}

function confirmRemove(record: CallDid) {
  confirmAction({
    title: '删除 DID',
    okText: '删除',
    content: `确认删除「${record.phone}」？删除后该号码呼入会被拒绝。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeDid(record.id as LongId)
        message.success('DID 已删除')
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* 入站预检：不发起真实呼叫，只跑与 AGI 相同的判定 */
const checkVisible = ref(false)
const checkLoading = ref(false)
const checkForm = reactive({ phone: '', endpointId: '', channelTenant: '' })
const checkResult = ref<DidCheckResult | null>(null)

function openCheck(record?: CallDid) {
  checkResult.value = null
  resetFieldErrors()
  checkForm.phone = record?.phone ?? ''
  checkForm.endpointId = record?.trunkId ? `trunk_${record.trunkId}` : ''
  checkForm.channelTenant = ''
  checkVisible.value = true
}

async function submitCheck() {
  if (!checkForm.phone.trim()) return failField('checkPhone', '呼入号码不能为空')
  if (!checkForm.endpointId.trim()) return failField('checkEndpointId', '物理端点ID不能为空')
  resetFieldErrors()
  checkLoading.value = true
  try {
    const res = await checkDid({
      phone: checkForm.phone.trim(),
      endpointId: checkForm.endpointId.trim(),
      channelTenant: checkForm.channelTenant.trim() || undefined
    })
    checkResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    checkLoading.value = false
  }
}

onMounted(() => {
  fetchOptions()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">呼入号码</span>
            <el-input class="xf-w-180" v-model="query.phone" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">所属线路</span>
            <el-select class="xf-w-200"
 v-model="query.trunkId"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in trunkOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-130"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button @click="openCheck()">
            <CircleCheckFilled />
            {{ isMobile ? '预检' : '入站预检' }}
          </el-button>
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建 DID' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="phone" label="呼入号码" width="170">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="trunkName" label="所属线路" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 size="small"
        :loading="switchLoading === row.id"
        @change="(value: boolean) => toggleEnabled(row, value)"
        />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openCheck(row)">预检</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="phone" label="呼入号码" width="180">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="trunkName" label="所属线路" width="180">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="routeName" label="绑定路由" width="180">
        <template #default="{ row }">
        {{ row.routeName || '未绑定（按号码匹配）' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="description" label="说明" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="90">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 size="small"
        :loading="switchLoading === row.id"
        @change="(value: boolean) => toggleEnabled(row, value)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="200">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a @click="openCheck(row)">预检</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="link" @click="openCreate">先建一个</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="handleTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
            <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
            <el-button v-else type="link" @click="openCreate">先建一个</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.phone }}</div>
                <div class="xf-mcard__sub">{{ item.trunkName || '—' }}</div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
 size="small"
                @change="(value: boolean) => toggleEnabled(item, value)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>路由</label>
                <span>{{ item.routeName || '未绑定（按号码匹配）' }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>说明</label>
                <span>{{ item.description || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a @click="openCheck(item)">预检</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑 DID' : '新建 DID'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-form-item
 label="呼入号码"
 required
          
          :error="fieldHelp('phone')"
        >
          <el-input v-model="form.phone" placeholder="运营商分配的 DID，全局唯一" />
        </el-form-item>
        <el-form-item
 label="所属线路"
 required
          
          :error="fieldHelp('trunkId')"
        >
          <el-select v-model="form.trunkId" placeholder="只能选择呼入或双向线路"  >
<el-option v-for="(opt, optIdx) in trunkOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
        <el-form-item label="绑定呼入路由">
          <el-select
 v-model="form.routeId"
 clearable
 placeholder="可选；留空时按号码匹配呼入路由"
            
          >
<el-option v-for="(opt, optIdx) in routeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" placeholder="例如：客服总机 / 上海分机" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <p class="tip">
 DID 全局唯一，一个号码只能属于一个租户和一条线路。非默认租户的呼入必须先在 DID 归属里登记，否则会被拒绝。
      </p>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="checkVisible"
 title="入站判定预检"
 width="480px"
      
      
    >
      <el-form label-position="top">
        <el-form-item
 label="呼入号码"
 required
          
          :error="fieldHelp('checkPhone')"
        >
          <el-input v-model="checkForm.phone" placeholder="被叫 DID" />
        </el-form-item>
        <el-form-item
 label="物理端点ID"
 required
          
          :error="fieldHelp('checkEndpointId')"
        >
          <el-input v-model="checkForm.endpointId" placeholder="如 trunk_114946631672000173" />
        </el-form-item>
        <el-form-item label="通道变量 ITXINFEI_CALLCENTER_TENANT">
          <el-input v-model="checkForm.channelTenant" placeholder="可选；填写后校验是否与端点租户冲突" />
        </el-form-item>
      </el-form>
      <el-descriptions v-if="checkResult" border size="small" :column="1">
        <el-descriptions-item label="判定">
          <el-tag :type="xfTagType(checkResult.allowed ? 'green' : 'red')">
            {{ checkResult.allowed ? '允许呼入' : '拒绝呼入' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="原因码">{{ checkResult.reason }}</el-descriptions-item>
        <el-descriptions-item label="租户">{{ checkResult.tenant || '—' }}</el-descriptions-item>
        <el-descriptions-item label="DID">{{ checkResult.didId || '—' }}</el-descriptions-item>
        <el-descriptions-item label="路由">
          {{ checkResult.routeName || '—' }}
        </el-descriptions-item>
      </el-descriptions>
    <template #footer>
          <el-button @click="checkVisible = false">取消</el-button>
          <el-button type="primary" :loading="checkLoading" @click="submitCheck">执行预检</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  display: flex;
  gap: var(--xf-gap);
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

.tip {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}
</style>
