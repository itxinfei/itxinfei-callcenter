<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import dayjs from 'dayjs'
import { Filter, Plus, Refresh, CircleCheckFilled } from '@element-plus/icons-vue'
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
import MobileCardList from '@/components/MobileCardList.vue'
import EmptyState from '@/components/EmptyState.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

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
  fetchAudits()
}

function handleTenantChange(current = 1, pageSize = 20){
  tenantQuery.pageNum = current ?? 1
  tenantQuery.pageSize = pageSize ?? 20
  fetchTenants()
}

function handleMobileTenantPage(page: number) {
  tenantQuery.pageNum = page
  fetchTenants()
}

function handleAuditChange(current = 1, pageSize = 20){
  auditQuery.pageNum = current ?? 1
  auditQuery.pageSize = pageSize ?? 20
  fetchAudits()
}

function handleMobileAuditPage(page: number) {
  auditQuery.pageNum = page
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
          <el-tab-pane name="tenant" label="租户列表">
            <div class="toolbar">
              <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
                <Filter />
                {{ filtersOpen ? '收起' : '筛选' }}
              </el-button>
              <template v-if="!isMobile || filtersOpen">
                <div class="xf-field">
                  <span class="xf-field__label">编码</span>
                  <el-input class="xf-w-130"
 v-model="tenantQuery.tenantCode"
 clearable
 placeholder="全部"
                    @keyup.enter
                  />
                </div>
                <div class="xf-field">
                  <span class="xf-field__label">名称</span>
                  <el-input class="xf-w-160"
 v-model="tenantQuery.tenantName"
 clearable
 placeholder="全部"
                    @keyup.enter
                  />
                </div>
                <div class="xf-field">
                  <span class="xf-field__label">状态</span>
                  <el-select class="xf-w-110"
 v-model="tenantQuery.enabled"
 clearable
 placeholder="全部"
                    
                  >
<el-option v-for="(opt, optIdx) in [
                      { label: '启用', value: 1 },
                      { label: '停用', value: 0 }
                    ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
                </div>
              </template>
              <el-button type="primary" @click="searchTenants">查询</el-button>
              <el-button v-if="!isMobile || filtersOpen" @click="resetTenants">重置</el-button>
              <div class="toolbar__right">
                <el-button :aria-label="isMobile ? '刷新' : undefined" @click="fetchTenants(); fetchAudits()">
                  <Refresh />
                  <span v-if="!isMobile">刷新</span>
                </el-button>
                <el-button type="primary" @click="openCreate">
                  <Plus />
                  {{ isMobile ? '新建' : '新建租户' }}
                </el-button>
              </div>
            </div>

            <el-table v-if="!isMobile" :data="tenants" v-loading="tenantLoading" row-key="tenantCode" size="small">
<el-table-column v-if="isNarrowTable" label="租户" width="150">
        <template #default="{ row }">
        <div class="tenant-name">{{ row.tenantName }}</div>
        <div class="tenant-code">{{ row.tenantCode }}</div>
        <div class="tenant-created" :title="formatTime(row.createTime)">
        创建 {{ formatDate(row.createTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="联系人" width="110">
        <template #default="{ row }">
        <div>{{ row.contactName || '—' }}</div>
        <div class="muted">{{ row.contactPhone || '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(isEnabled(row) ? 'green' : 'default')">
        {{ isEnabled(row) ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="到期时间" width="110">
        <template #default="{ row }">
        {{ formatTime(row.expireTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="confirmEnter(row)">进入</a>
        <a @click="openQuota(row)">配额</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 key="status"
        :disabled="row.tenantCode === '000000' && isEnabled(row)"
        @click="row.tenantCode !== '000000' && openStatus(row)"
        >
        {{ isEnabled(row) ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmDelete(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-else label="租户">
        <template #default="{ row }">
        <div class="tenant-name">{{ row.tenantName }}</div>
        <div class="tenant-code">{{ row.tenantCode }}</div>
        <div class="tenant-created" :title="formatTime(row.createTime)">
        创建 {{ formatDate(row.createTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="联系人">
        <template #default="{ row }">
        <div>{{ row.contactName || '—' }}</div>
        <div class="muted">{{ row.contactPhone || '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(isEnabled(row) ? 'green' : 'default')">
        {{ isEnabled(row) ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="accountNumber" label="账号额度" align="right">
        <template #default="{ row }">
        <span>{{ row.accountNumber === -1 ? '不限' : (row.accountNumber ?? '—') }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="资源用量" align="right">
        <template #default="{ row }">
        <div class="usage">
        <span>坐席 {{ row.seatCount ?? 0 }}</span>
        <span>技能组 {{ row.skillCount ?? 0 }}</span>
        <span>DID {{ row.didCount ?? 0 }}</span>
        <span>线路 {{ row.trunkCount ?? 0 }}</span>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="到期时间">
        <template #default="{ row }">
        {{ formatTime(row.expireTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="195">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="confirmEnter(row)">进入</a>
        <a @click="openQuota(row)">配额</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 key="status"
        :disabled="row.tenantCode === '000000' && isEnabled(row)"
        @click="row.tenantCode !== '000000' && openStatus(row)"
        >
        {{ isEnabled(row) ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmDelete(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="tenantEmptyText">
        <template #action>
        <el-button v-if="tenantLoadError" type="link" @click="fetchTenants">重新加载</el-button>
        <el-button v-else-if="tenantHasFilter" type="link" @click="resetTenants">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建租户</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
            <el-pagination
              :current-page="tenantPagination.current"
              :page-size="tenantPagination.pageSize"
              :total="tenantPagination.total"
              :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
              @change="handleTenantChange"
            />

            <template v-if="isMobile">
              <MobileCardList :items="tenants" :loading="tenantLoading" :empty-description="tenantEmptyText">
                <template #empty-action>
                  <el-button v-if="tenantLoadError" type="link" @click="fetchTenants">重新加载</el-button>
                  <el-button v-else-if="tenantHasFilter" type="link" @click="resetTenants">清空筛选</el-button>
                  <el-button v-else type="primary" @click="openCreate">新建租户</el-button>
                </template>
                <template #item="{ item }">
                  <div class="xf-mcard__head">
                    <div>
                      <div class="xf-mcard__title">{{ item.tenantName }}</div>
                      <div class="xf-mcard__sub">{{ item.tenantCode }}</div>
                    </div>
                    <el-tag :type="xfTagType(isEnabled(item) ? 'green' : 'default')">
                      {{ isEnabled(item) ? '启用' : '停用' }}
                    </el-tag>
                  </div>
                  <div class="xf-mcard__rows">
                    <div class="xf-mcard__row">
                      <label>联系人</label>
                      <span>{{ item.contactName || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>电话</label>
                      <span>{{ item.contactPhone || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>账号额度</label>
                      <span>{{ item.accountNumber === -1 ? '不限' : (item.accountNumber ?? '—') }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>到期</label>
                      <span>{{ formatTime(item.expireTime) }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>用量</label>
                      <span>坐席 {{ item.seatCount ?? 0 }} · 技能组 {{ item.skillCount ?? 0 }} · DID {{ item.didCount ?? 0 }} · 线路 {{ item.trunkCount ?? 0 }}</span>
                    </div>
                  </div>
                  <div class="xf-mcard__actions">
                    <a @click="confirmEnter(item)">进入</a>
                    <a @click="openQuota(item)">配额</a>
                    <el-dropdown trigger="click" placement="top-end">
                      <a @click.prevent>更多</a>
                      <template #dropdown>
                        <el-dropdown-menu>
                          <el-dropdown-item
 key="status"
                            :disabled="item.tenantCode === '000000' && isEnabled(item)"
                            @click="item.tenantCode !== '000000' && openStatus(item)"
                          >
                            {{ isEnabled(item) ? '停用' : '启用' }}
                          </el-dropdown-item>
                        </el-dropdown-menu>
                      </template>
                    </el-dropdown>
                    <a class="danger-link" @click="confirmDelete(item)">删除</a>
                  </div>
                </template>
              </MobileCardList>
              <MobilePager
                :page-num="tenantQuery.pageNum"
                :page-size="tenantQuery.pageSize"
                :total="tenantTotal"
 unit="个租户"
                @change="handleMobileTenantPage"
              />
            </template>
          </el-tab-pane>

          <el-tab-pane name="audit" label="操作审计">
            <div class="toolbar">
              <el-input class="xf-w-150"
 v-model="auditQuery.targetTenant"
 clearable
 placeholder="目标租户编码"

                @keyup.enter
              />
              <el-select class="xf-w-150"
 v-model="auditQuery.action"
 clearable
 placeholder="动作"

                
              >
<el-option v-for="(opt, optIdx) in actionOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              <el-button type="primary" @click="searchAudits">查询</el-button>
              <el-button @click="resetAudits">重置</el-button>
            </div>

            <el-table v-if="!isMobile" :data="audits" v-loading="auditLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" label="时间" width="150">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作人" width="100">
        <template #default="{ row }">
        <div>{{ row.operatorLogin || '—' }}</div>
        <div class="muted">ID {{ row.operatorId ?? '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="来源 → 目标" width="150">
        <template #default="{ row }">
        {{ row.sourceTenant || '—' }} → {{ row.targetTenant || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="动作" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.action === 'DISABLE_TENANT' ? 'red' : 'blue')">
        {{ row.action || '—' }}
        </el-tag>
        <div v-if="row.expireTime" class="muted">
        至 {{ formatTime(row.expireTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="detail" label="说明" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else label="时间">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作人">
        <template #default="{ row }">
        <div>{{ row.operatorLogin || '—' }}</div>
        <div class="muted">ID {{ row.operatorId ?? '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="来源 → 目标">
        <template #default="{ row }">
        {{ row.sourceTenant || '—' }} → {{ row.targetTenant || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="动作">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.action === 'DISABLE_TENANT' ? 'red' : 'blue')">
        {{ row.action || '—' }}
        </el-tag>
        <div v-if="row.expireTime" class="muted">
        至 {{ formatTime(row.expireTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="reason" label="原因" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="detail" label="说明" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="tokenFingerprint" label="令牌指纹" show-overflow-tooltip>
        </el-table-column>
      </el-table>
            <el-pagination
              :current-page="auditPagination.current"
              :page-size="auditPagination.pageSize"
              :total="auditPagination.total"
              :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
              @change="handleAuditChange"
            />

            <template v-if="isMobile">
              <MobileCardList :items="audits" :loading="auditLoading" empty-description="还没有审计记录">
                <template #item="{ item }">
                  <div class="xf-mcard__head">
                    <div>
                      <div class="xf-mcard__title">{{ item.action || '—' }}</div>
                      <div class="xf-mcard__sub">{{ formatTime(item.createTime) }}</div>
                    </div>
                    <el-tag :type="xfTagType(item.action === 'DISABLE_TENANT' ? 'red' : 'blue')">
                      {{ item.sourceTenant || '—' }} → {{ item.targetTenant || '—' }}
                    </el-tag>
                  </div>
                  <div class="xf-mcard__rows">
                    <div class="xf-mcard__row">
                      <label>操作人</label>
                      <span>{{ item.operatorLogin || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>失效</label>
                      <span>{{ item.expireTime ? formatTime(item.expireTime) : '—' }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>原因</label>
                      <span>{{ item.reason || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>说明</label>
                      <span>{{ item.detail || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>指纹</label>
                      <span>{{ item.tokenFingerprint || '—' }}</span>
                    </div>
                  </div>
                </template>
              </MobileCardList>
              <MobilePager
                :page-num="auditQuery.pageNum"
                :page-size="auditQuery.pageSize"
                :total="auditTotal"
                @change="handleMobileAuditPage"
              />
            </template>
          </el-tab-pane>
        </el-tabs>
      </div>

      <el-dialog
 width="480px"
 v-model="statusVisible"
        :title="statusTarget && isEnabled(statusTarget) ? '停用租户' : '启用租户'"
        
        
        
      >
        <el-form label-position="top">
          <el-form-item label="目标租户">
            <el-input :value="statusTarget ? `${statusTarget.tenantName}（${statusTarget.tenantCode}）` : ''" disabled />
          </el-form-item>
          <el-form-item label="操作原因" required>
            <el-input type="textarea" v-model="statusReason" :rows="3" placeholder="例如：客户欠费 / 合同结束 / 恢复服务" />
          </el-form-item>
        </el-form>
        <p class="tip">停用后该租户的业务接口立即返回 403，已签发的普通令牌也会被挡住；平台审计会记录操作人、原因和时间。</p>
      <template #footer>
          <el-button @click="statusVisible = false">取消</el-button>
          <el-button type="primary" :loading="statusLoading" @click="submitStatus">{{ statusTarget && isEnabled(statusTarget) ? '停用' : '启用' }}</el-button>
        </template>
</el-dialog>

      <el-dialog
 width="640px"
 v-model="quotaVisible"
 title="调整租户配额"
        
             
   
        
      >
        <el-form label-position="top">
          <el-form-item label="目标租户">
            <el-input :value="quotaTarget ? `${quotaTarget.tenantName}（${quotaTarget.tenantCode}）` : ''" disabled />
          </el-form-item>
          <el-form-item label="账号额度">
            <el-input-number class="xf-w-full" v-model="quotaForm.accountNumber" :min="-1" />
            <div class="muted">-1 表示不限；只影响租户账号额度展示，不直接删除已有坐席。</div>
          </el-form-item>
          <el-form-item label="到期时间">
            <el-date-picker
              class="xf-w-full"
              v-model="quotaForm.expireTime"
              type="datetime"
              format="YYYY-MM-DD HH:mm:ss"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="留空表示不修改"
            />
          </el-form-item>
          <el-form-item label="调整原因" required>
            <el-input type="textarea" v-model="quotaForm.reason" :rows="3" placeholder="例如：续费 / 临时扩容" />
          </el-form-item>
        </el-form>
      <template #footer>
          <el-button @click="quotaVisible = false">取消</el-button>
          <el-button type="primary" :loading="quotaLoading" @click="submitQuota">保存</el-button>
        </template>
</el-dialog>

      <el-dialog
 width="640px"
 v-model="createVisible"
 title="新建租户"
        
        
        
      >
        <el-alert
 type="info"
 show-icon
 title="租户生命周期仍由底座负责"
 description="创建时底座会生成租户编码、默认部门、管理员角色、默认字典和 admin 用户；本页只做入口与审计，不复制一套租户模型。"
        />
        <el-form label-position="top" class="enter-form">
          <el-form-item label="租户名称" required>
            <el-input v-model="createForm.tenantName" :maxlength="50" placeholder="例如：华东客服中心" />
          </el-form-item>
          <el-form-item label="联系人">
            <el-input v-model="createForm.contactName" :maxlength="20" placeholder="选填" />
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="createForm.contactPhone" :maxlength="11" placeholder="选填，11 位手机号" />
          </el-form-item>
          <el-form-item label="域名">
            <el-input v-model="createForm.domain" :maxlength="40" placeholder="选填，租户独立域名" />
          </el-form-item>
          <el-form-item label="账号额度">
            <el-input-number class="xf-w-full" v-model="createForm.accountNumber" :min="-1" />
            <div class="muted">-1 表示不限；后续可在租户列表继续调整。</div>
          </el-form-item>
          <el-form-item label="到期时间">
            <el-date-picker
              class="xf-w-full"
              v-model="createForm.expireTime"
              type="datetime"
              format="YYYY-MM-DD HH:mm:ss"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="留空表示长期有效"
            />
          </el-form-item>
        </el-form>
      <template #footer>
          <el-button @click="createVisible = false">取消</el-button>
          <el-button type="primary" :loading="createLoading" @click="submitCreate">创建</el-button>
        </template>
</el-dialog>

      <el-dialog
 width="640px"
 v-model="enterVisible"
 title="进入租户"
        
        
        
      >
        <el-alert
 type="warning"
 show-icon
 title="进入租户会切换当前登录令牌"
 description="新令牌只允许访问目标租户，不能操作平台后台；有效期内可随时从顶栏退出并恢复平台身份。"
        />
        <el-form label-position="top" class="enter-form">
          <el-form-item label="目标租户">
            <el-input :value="enterTarget ? `${enterTarget.tenantName}（${enterTarget.tenantCode}）` : ''" disabled />
          </el-form-item>
          <el-form-item label="进入原因" required>
            <el-input type="textarea" v-model="enterReason" :rows="3" placeholder="例如：客户工单 20261123-001，排查呼入未进队列" />
          </el-form-item>
          <el-form-item label="有效期（分钟）">
            <el-input-number class="xf-w-full" v-model="enterMinutes" :min="5" :max="120" />
            <div class="muted">5–120 分钟，默认 30 分钟；到期后令牌自动失效。</div>
          </el-form-item>
        </el-form>
      <template #footer>
          <el-button @click="enterVisible = false">取消</el-button>
          <el-button type="primary" :loading="enterLoading" @click="submitEnter">签发作用域令牌</el-button>
        </template>
</el-dialog>
    </template>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  flex-wrap: wrap;
  margin-bottom: var(--xf-gap);

  &__right {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
    margin-left: auto;
  }
}

.tenant-name {
  font-weight: 600;
  color: var(--xf-text-1);
}

.tenant-code,
.muted {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.tenant-created {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.usage {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap-2xs) var(--xf-gap);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.danger,
.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.disabled {
  color: var(--xf-text-3);
  cursor: not-allowed;
}

.tip {
  margin: 0;
  font-size: var(--xf-font-xs);
  line-height: 1.7;
  color: var(--xf-text-3);
}

.enter-form {
  margin-top: var(--xf-gap-md);
}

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