<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import dayjs from 'dayjs'
import { CircleCheckFilled } from '@element-plus/icons-vue'
import {
  changeTenantStatus,
  createCoreTenant,
  deleteCoreTenant,
  enterTenant,
  getCurrentTenant,
  pagePlatformAudits,
  pageTenants,
  updateTenantQuota,
  type PlatformAudit,
  type PlatformTenant
} from '@/apis/platform'
import { enterTenantScope } from '@/utils/auth'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import TenantListPanel from './components/TenantListPanel.vue'
import AuditListPanel from './components/AuditListPanel.vue'
import TenantStatusDialog from './components/TenantStatusDialog.vue'
import TenantQuotaDialog from './components/TenantQuotaDialog.vue'
import TenantCreateDialog from './components/TenantCreateDialog.vue'
import TenantEnterDialog from './components/TenantEnterDialog.vue'

const router = useRouter()
const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出租户列表 */
const filtersOpen = ref(false)

const checking = ref(true)
const allowed = ref(false)
const activeTab = ref('tenant')

const tenantLoading = ref(false)
/** 接口失败不当作「还没有租户」 */
const tenantLoadError = ref(false)
const tenants = ref<PlatformTenant[]>([])
const tenantTotal = ref(0)
const tenantQuery = reactive({
  tenantCode: '',
  tenantName: '',
  enabled: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const auditLoading = ref(false)
const audits = ref<PlatformAudit[]>([])
const auditTotal = ref(0)
const auditQuery = reactive({
  targetTenant: '',
  action: undefined as string | undefined,
  pageNum: 1,
  pageSize: 20
})

/** 1200 以下内容区不到 960：租户表收掉「账号额度/资源用量」，审计表收掉「原因/令牌指纹」，都不挂表格内滚动 */
const { isMobile: isNarrowTable } = useViewport(1200)



/** 按断点裁列之后两张表都放得下，不再挂表格内横向滚动（空表格出现滚动条最难看） */
const tenantPagination = computed(() => ({
  current: tenantQuery.pageNum,
  pageSize: tenantQuery.pageSize,
  total: tenantTotal.value,

}))

const auditPagination = computed(() => ({
  current: auditQuery.pageNum,
  pageSize: auditQuery.pageSize,
  total: auditTotal.value,

}))

const actionOptions = [
  { label: '进入租户', value: 'ENTER_TENANT' },
  { label: '启用租户', value: 'ENABLE_TENANT' },
  { label: '停用租户', value: 'DISABLE_TENANT' },
  { label: '调整配额', value: 'UPDATE_QUOTA' }
]

const tenantHasFilter = computed(
  () =>
    Boolean(tenantQuery.tenantCode.trim()) ||
    Boolean(tenantQuery.tenantName.trim()) ||
    tenantQuery.enabled !== undefined
)

const tenantEmptyText = computed(() =>
  tenantLoadError.value
    ? '租户列表暂时取不到，稍后重试'
    : tenantHasFilter.value
      ? '这些条件下没有租户，换个条件再试'
      : '还没有租户，新建一个开始做多租户管理'
)

function formatTime(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : '—'
}

function formatDate(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD') : '—'
}

function isEnabled(record: PlatformTenant) {
  return record.enabled === 1 || record.enabled === true
}

async function fetchTenants() {
  tenantLoading.value = true
  tenantLoadError.value = false
  try {
    const res = await pageTenants({ ...tenantQuery })
    tenants.value = res.data?.list ?? []
    tenantTotal.value = res.data?.total ?? 0
  } catch (error) {
    tenants.value = []
    tenantTotal.value = 0
    tenantLoadError.value = true
    message.error(getErrorMessage(error))
  } finally {
    tenantLoading.value = false
  }
}

async function fetchAudits() {
  auditLoading.value = true
  try {
    const res = await pagePlatformAudits({ ...auditQuery })
    audits.value = res.data?.list ?? []
    auditTotal.value = res.data?.total ?? 0
  } catch (error) {
    audits.value = []
    auditTotal.value = 0
    message.error(getErrorMessage(error))
  } finally {
    auditLoading.value = false
  }
}

function searchTenants() {
  tenantQuery.pageNum = 1
  fetchTenants()
}

function resetTenants() {
  tenantQuery.tenantCode = ''
  tenantQuery.tenantName = ''
  tenantQuery.enabled = undefined
  tenantQuery.pageNum = 1
  tenantQuery.pageSize = 20
  fetchTenants()
}

function searchAudits() {
  auditQuery.pageNum = 1
  fetchAudits()
}

function resetAudits() {
  auditQuery.targetTenant = ''
  auditQuery.action = undefined
  auditQuery.pageNum = 1
  auditQuery.pageSize = 20
  fetchAudits()
}

function handleTenantChange(current = 1, pageSize = 20){
  tenantQuery.pageNum = current ?? 1
  tenantQuery.pageSize = pageSize ?? 20
  fetchTenants()
}

function handleAuditChange(current = 1, pageSize = 20){
  auditQuery.pageNum = current ?? 1
  auditQuery.pageSize = pageSize ?? 20
  fetchAudits()
}

function onTabChange(key: string | number) {
  if (key === 'audit') fetchAudits()
}

const statusVisible = ref(false)
const statusLoading = ref(false)
const statusTarget = ref<PlatformTenant | null>(null)
const statusReason = ref('')

function openStatus(record: PlatformTenant) {
  statusTarget.value = record
  statusReason.value = ''
  statusVisible.value = true
}

async function submitStatus() {
  const target = statusTarget.value
  if (!target) return
  if (!statusReason.value.trim()) {
    message.warning('请填写操作原因，原因会写入平台审计')
    return
  }
  const enabled = !isEnabled(target)
  statusLoading.value = true
  try {
    await changeTenantStatus(target.tenantCode, enabled, statusReason.value.trim())
    message.success(enabled ? '租户已启用' : '租户已停用，业务接口将立即返回 403')
    statusVisible.value = false
    fetchTenants()
  } catch (error) {
    message.error(getErrorMessage(error))
  } finally {
    statusLoading.value = false
  }
}

const quotaVisible = ref(false)
const quotaLoading = ref(false)
const quotaTarget = ref<PlatformTenant | null>(null)
const quotaForm = reactive({
  accountNumber: -1,
  expireTime: null as string | null,
  reason: ''
})

function openQuota(record: PlatformTenant) {
  quotaTarget.value = record
  quotaForm.accountNumber = record.accountNumber ?? -1
  quotaForm.expireTime = null
  quotaForm.reason = ''
  quotaVisible.value = true
}

async function submitQuota() {
  const target = quotaTarget.value
  if (!target) return
  if (!quotaForm.reason.trim()) {
    message.warning('请填写调整原因，原因会写入平台审计')
    return
  }
  quotaLoading.value = true
  try {
    await updateTenantQuota(target.tenantCode, {
      accountNumber: quotaForm.accountNumber,
      expireTime: quotaForm.expireTime ?? undefined,
      reason: quotaForm.reason.trim()
    })
    message.success('配额已更新')
    quotaVisible.value = false
    fetchTenants()
  } catch (error) {
    message.error(getErrorMessage(error))
  } finally {
    quotaLoading.value = false
  }
}

const enterVisible = ref(false)
const enterLoading = ref(false)
const enterTarget = ref<PlatformTenant | null>(null)
const enterReason = ref('')
const enterMinutes = ref(30)

function openEnter(record: PlatformTenant) {
  if (!isEnabled(record)) {
    message.warning('租户已停用，不能进入')
    return
  }
  enterTarget.value = record
  enterReason.value = ''
  enterMinutes.value = 30
  enterVisible.value = true
}

async function submitEnter() {
  const target = enterTarget.value
  if (!target) return
  if (!enterReason.value.trim()) {
    message.warning('进入租户必须填写原因，原因会写入平台审计')
    return
  }
  enterLoading.value = true
  try {
    const res = await enterTenant(target.tenantCode, {
      reason: enterReason.value.trim(),
      minutes: enterMinutes.value
    })
    enterTenantScope(res.data.accessToken, res.data.tenantCode)
    message.success(`已进入 ${target.tenantName}，作用域令牌 ${res.data.expiresIn / 60} 分钟后失效`)
    enterVisible.value = false
    await router.push('/dashboard')
    // 整页刷新后 BasicLayout 重新挂载，菜单权限按新作用域令牌重新拉取
    window.location.reload()
  } catch (error) {
    message.error(getErrorMessage(error))
  } finally {
    enterLoading.value = false
  }
}

function confirmEnter(record: PlatformTenant) {
  confirmAction({
    title: `以平台管理员身份进入「${record.tenantName}」`,
    content: '将签发一个只属于该租户的短期令牌。令牌有效期内看不到其他租户，也不能操作平台后台。',
    okText: '继续',
    cancelText: '取消',
    onOk: () => openEnter(record)
  })
}

const createVisible = ref(false)
const createLoading = ref(false)
const createForm = reactive({
  tenantName: '',
  contactName: '',
  contactPhone: '',
  domain: '',
  accountNumber: -1,
  expireTime: null as string | null
})

function openCreate() {
  createForm.tenantName = ''
  createForm.contactName = ''
  createForm.contactPhone = ''
  createForm.domain = ''
  createForm.accountNumber = -1
  createForm.expireTime = null
  createVisible.value = true
}

async function submitCreate() {
  const name = createForm.tenantName.trim()
  if (!name) {
    message.warning('请填写租户名称')
    return
  }
  if (createForm.contactPhone && !/^1[3-9]\d{9}$/.test(createForm.contactPhone)) {
    message.warning('联系人手机号格式不正确')
    return
  }
  createLoading.value = true
  try {
    await createCoreTenant({
      tenantName: name,
      functionCode: ['CALL_CENTER'],
      accountNumber: createForm.accountNumber,
      ...(createForm.contactName.trim() ? { contactName: createForm.contactName.trim() } : {}),
      ...(createForm.contactPhone.trim() ? { contactPhone: createForm.contactPhone.trim() } : {}),
      ...(createForm.domain.trim() ? { domain: createForm.domain.trim() } : {}),
      ...(createForm.expireTime ? { expireTime: createForm.expireTime } : {})
    })
    message.success('租户已创建，底座同时生成了默认部门、管理员角色与 admin 账号')
    createVisible.value = false
    await fetchTenants()
  } catch (error) {
    message.error(getErrorMessage(error))
  } finally {
    createLoading.value = false
  }
}

function confirmDelete(record: PlatformTenant) {
  if (record.tenantCode === '000000') {
    message.warning('平台默认租户不能删除')
    return
  }
  if (isEnabled(record)) {
    message.warning('请先停用租户，确认没有在途业务后再删除')
    return
  }
  const usage = (record.seatCount ?? 0) + (record.skillCount ?? 0) + (record.didCount ?? 0) + (record.trunkCount ?? 0)
  if (usage > 0) {
    message.warning(`该租户仍有 ${usage} 项业务数据（坐席/技能组/DID/线路），请先清理再删除`)
    return
  }
  if (record.id === undefined || record.id === null) {
    message.error('租户主键缺失，无法删除')
    return
  }
  confirmAction({
    title: `删除「${record.tenantName}」`,
    content: '将删除租户记录、默认部门、管理员角色、字典和租户用户。此操作不可恢复。',
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    onOk: async () => {
      try {
        await deleteCoreTenant(String(record.id))
        message.success('租户已删除')
        await fetchTenants()
      } catch (error) {
        message.error(getErrorMessage(error))
      }
    }
  })
}

onMounted(async () => {
  try {
    const res = await getCurrentTenant()
    allowed.value = !!res.data?.platform
    if (allowed.value) {
      await Promise.all([fetchTenants(), fetchAudits()])
    }
  } catch (error) {
    message.error(getErrorMessage(error))
  } finally {
    checking.value = false
  }
})
</script>

<template>
  <div class="xf-page">
    <div v-if="checking" class="xf-card xf-card--solid state">
      <div class="xf-spin" ></div>
      <p>正在校验平台权限…</p>
    </div>

    <div v-else-if="!allowed" class="xf-card xf-card--solid state">
      <CircleCheckFilled class="state__icon" />
      <h2>仅平台管理员可访问</h2>
      <p>租户后台只允许平台根角色操作。租户账号可以查看自己的租户信息，但不能管理其他租户。</p>
      <el-button type="primary" @click="router.push('/dashboard')">返回工作台</el-button>
    </div>

    <template v-else>
      <div class="xf-card xf-card--solid">
        <el-tabs v-model="activeTab" @change="onTabChange">
          <TenantListPanel
            v-model:filters-open="filtersOpen"
            :is-mobile="isMobile"
            :is-narrow-table="isNarrowTable"
            :tenant-query="tenantQuery"
            :tenants="tenants"
            :tenant-loading="tenantLoading"
            :tenant-load-error="tenantLoadError"
            :tenant-has-filter="tenantHasFilter"
            :tenant-empty-text="tenantEmptyText"
            :tenant-pagination="tenantPagination"
            :format-time="formatTime"
            :format-date="formatDate"
            :is-enabled="isEnabled"
            :search-tenants="searchTenants"
            :reset-tenants="resetTenants"
            :fetch-tenants="fetchTenants"
            :fetch-audits="fetchAudits"
            :open-create="openCreate"
            :confirm-enter="confirmEnter"
            :open-quota="openQuota"
            :open-status="openStatus"
            :confirm-delete="confirmDelete"
            :handle-tenant-change="handleTenantChange"
          />

          <AuditListPanel
            :is-mobile="isMobile"
            :is-narrow-table="isNarrowTable"
            :audit-query="auditQuery"
            :audits="audits"
            :audit-loading="auditLoading"
            :audit-pagination="auditPagination"
            :action-options="actionOptions"
            :format-time="formatTime"
            :search-audits="searchAudits"
            :reset-audits="resetAudits"
            :handle-audit-change="handleAuditChange"
          />
        </el-tabs>
      </div>

      <TenantStatusDialog
        :open="statusVisible"
        :status-target="statusTarget"
        :status-loading="statusLoading"
        :status-reason="statusReason"
        :is-enabled="isEnabled"
        :submit-status="submitStatus"
        @update:open="statusVisible = $event"
        @update:status-reason="statusReason = $event"
      />

      <TenantQuotaDialog
        :open="quotaVisible"
        :quota-target="quotaTarget"
        :quota-loading="quotaLoading"
        :quota-form="quotaForm"
        :submit-quota="submitQuota"
        @update:open="quotaVisible = $event"
      />

      <TenantCreateDialog
        :open="createVisible"
        :create-loading="createLoading"
        :create-form="createForm"
        :submit-create="submitCreate"
        @update:open="createVisible = $event"
      />

      <TenantEnterDialog
        :open="enterVisible"
        :enter-target="enterTarget"
        :enter-loading="enterLoading"
        :enter-reason="enterReason"
        :enter-minutes="enterMinutes"
        :submit-enter="submitEnter"
        @update:open="enterVisible = $event"
        @update:enter-reason="enterReason = $event"
        @update:enter-minutes="enterMinutes = $event"
      />
    </template>
  </div>
</template>

<style scoped lang="less">
.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 360px;
  gap: var(--xf-gap);
  text-align: center;

  &__icon {
    font-size: var(--xf-font-2xl);
    color: var(--xf-primary);
  }

  h2 {
    margin: 0;
    font-size: var(--xf-font-lg);
    color: var(--xf-text-1);
  }

  p {
    max-width: 520px;
    margin: 0;
    font-size: var(--xf-font-sm);
    line-height: 1.8;
    color: var(--xf-text-3);
  }
}
</style>
