<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, ReloadOutlined, SafetyCertificateOutlined } from '@ant-design/icons-vue'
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

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '呼入号码', dataIndex: 'phone', width: 170 },
        { title: '所属线路', dataIndex: 'trunkName', width: 160, ellipsis: true },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '操作', key: 'action', width: 190 }
      ]
    : [
        { title: '呼入号码', dataIndex: 'phone', width: 180 },
        { title: '所属线路', dataIndex: 'trunkName', width: 180 },
        { title: '绑定路由', dataIndex: 'routeName', width: 180 },
        { title: '说明', dataIndex: 'description', ellipsis: true },
        { title: '启用', key: 'enabled', width: 90 },
        { title: '操作', key: 'action', width: 200 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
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

function handleTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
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
    message.success(editingId.value ? '已更新' : '已新增')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function toggleEnabled(record: CallDid, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeDidEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    record.enabled = enabled
    message.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    message.error(getErrorMessage(e))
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
        message.success('已删除')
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
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">呼入号码</span>
            <a-input class="xf-w-180" v-model:value="query.phone" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">所属线路</span>
            <a-select class="xf-w-200"
              v-model:value="query.trunkId"
              allow-clear
              placeholder="全部"
              :options="trunkOptions"
            />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <a-select class="xf-w-130"
              v-model:value="query.enabled"
              allow-clear
              placeholder="全部"
              :options="[
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">查询</a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button @click="openCheck()">
            <SafetyCertificateOutlined />
            {{ isMobile ? '预检' : '入站预检' }}
          </a-button>
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建 DID' }}
          </a-button>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled !== false"
              size="small"
              @change="(value: boolean) => toggleEnabled(record, value)"
            />
          </template>
          <template v-else-if="column.dataIndex === 'routeName'">
            {{ record.routeName || '未绑定（按号码匹配）' }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="check" @click="openCheck(record)">预检</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(record)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
          </template>
        </template>

        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="link" @click="openCreate">先建一个</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.phone }}</div>
                <div class="xf-mcard__sub">{{ item.trunkName || '—' }}</div>
              </div>
              <a-switch
                :checked="item.enabled !== false"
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
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="check" @click="openCheck(item)">预检</a-menu-item>
                    <a-menu-item key="remove" @click="confirmRemove(item)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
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

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑 DID' : '新建 DID'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submitForm"
    >
      <a-form layout="vertical">
        <a-form-item
          label="呼入号码"
          required
          :validate-status="fieldStatus('phone')"
          :help="fieldHelp('phone')"
        >
          <a-input v-model:value="form.phone" placeholder="运营商分配的 DID，全局唯一" />
        </a-form-item>
        <a-form-item
          label="所属线路"
          required
          :validate-status="fieldStatus('trunkId')"
          :help="fieldHelp('trunkId')"
        >
          <a-select v-model:value="form.trunkId" placeholder="只能选择呼入或双向线路" :options="trunkOptions" />
        </a-form-item>
        <a-form-item label="绑定呼入路由">
          <a-select
            v-model:value="form.routeId"
            allow-clear
            placeholder="可选；留空时按号码匹配呼入路由"
            :options="routeOptions"
          />
        </a-form-item>
        <a-form-item label="说明">
          <a-input v-model:value="form.description" placeholder="例如：客服总机 / 上海分机" />
        </a-form-item>
        <a-form-item label="启用">
          <a-switch v-model:checked="form.enabled" />
        </a-form-item>
      </a-form>
      <p class="tip">
        DID 全局唯一，一个号码只能属于一个租户和一条线路。非默认租户的呼入必须先在 DID 归属里登记，否则会被拒绝。
      </p>
    </a-modal>

    <a-modal
      v-model:open="checkVisible"
      title="入站判定预检"
      :confirm-loading="checkLoading"
      width="640px"
      ok-text="执行预检"
      @ok="submitCheck"
    >
      <a-form layout="vertical">
        <a-form-item
          label="呼入号码"
          required
          :validate-status="fieldStatus('checkPhone')"
          :help="fieldHelp('checkPhone')"
        >
          <a-input v-model:value="checkForm.phone" placeholder="被叫 DID" />
        </a-form-item>
        <a-form-item
          label="物理端点ID"
          required
          :validate-status="fieldStatus('checkEndpointId')"
          :help="fieldHelp('checkEndpointId')"
        >
          <a-input v-model:value="checkForm.endpointId" placeholder="如 trunk_114946631672000173" />
        </a-form-item>
        <a-form-item label="通道变量 XFHJ_TENANT">
          <a-input v-model:value="checkForm.channelTenant" placeholder="可选；填写后校验是否与端点租户冲突" />
        </a-form-item>
      </a-form>
      <a-descriptions v-if="checkResult" bordered size="small" :column="1">
        <a-descriptions-item label="判定">
          <a-tag :color="checkResult.allowed ? 'green' : 'red'">
            {{ checkResult.allowed ? '允许呼入' : '拒绝呼入' }}
          </a-tag>
        </a-descriptions-item>
        <a-descriptions-item label="原因码">{{ checkResult.reason }}</a-descriptions-item>
        <a-descriptions-item label="租户">{{ checkResult.tenant || '—' }}</a-descriptions-item>
        <a-descriptions-item label="DID">{{ checkResult.didId || '—' }}</a-descriptions-item>
        <a-descriptions-item label="路由">
          {{ checkResult.routeName || '—' }}
        </a-descriptions-item>
      </a-descriptions>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
    display: flex;
    gap: var(--xf-gap);
  }
}

.danger,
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
