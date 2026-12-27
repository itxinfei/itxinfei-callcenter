<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, QuestionFilled, Refresh } from '@element-plus/icons-vue'
import {
  TRUNK_CONNECT_OPTIONS,
  TRUNK_TRANSPORT_OPTIONS,
  TRUNK_TYPE_OPTIONS,
  changeTrunkEnabled,
  createTrunk,
  pageTrunks,
  removeTrunk,
  syncTrunk,
  updateTrunk,
  type CallTrunk
} from '@/apis/trunk'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const loading = ref(false)
/** 接口失败不当作"还没有线路" */
const loadError = ref(false)
const showMore = ref(false)
const list = ref<CallTrunk[]>([])
const total = ref(0)
const { isMobile } = useViewport()
/** 1200 以下内容区不到 960，八列塞不下；收掉「对接方式/线路号码/端点标识」，编辑弹窗里都有 */
const { isMobile: isNarrowTable } = useViewport(1200)
/* 手机端筛选默认收起，首屏优先露出线路列表 */
const filtersOpen = ref(false)
const query = reactive({
  name: '',
  host: '',
  trunkType: undefined as number | undefined,
  connectType: undefined as number | undefined,
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})


/**
 * 端点标识由后端 CallTrunkDO.getEndpoint() 派生成 trunk_<id>。
 * 接口没返回时前端按同一规则兜底，避免这一列整列空白、被误判成字段没接。
 */
function endpointLabel(record: { id?: string | number; endpoint?: string }) {
  return record.endpoint || `trunk_${record.id}`
}

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

/** 是否带了筛选条件 */
const hasFilter = computed(
  () =>
    Boolean(query.name) ||
    Boolean(query.host) ||
    query.trunkType !== undefined ||
    query.connectType !== undefined ||
    query.enabled !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '线路列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有线路，换个条件再试'
      : '还没有线路，SIP 中继接上才能收发电话'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageTrunks({ ...query })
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
  query.name = ''
  query.host = ''
  query.trunkType = undefined
  query.connectType = undefined
  query.enabled = undefined
  query.pageNum = 1
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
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
const editingId = ref<Id | null>(null)
const originalConnectType = ref<number | null>(null)
const form = reactive<CallTrunk>({
  name: '',
  trunkType: 3,
  connectType: 1,
  host: '',
  port: 5060,
  transport: 'udp',
  lineNumber: '',
  authUsername: '',
  authPassword: '',
  fromUser: '',
  fromDomain: '',
  prefix: '',
  addZero: false,
  maxContacts: 1,
  waitAnswerSeconds: 30,
  description: '',
  enabled: true
})

const isAuthMode = computed(() => form.connectType === 2)
const canOutbound = computed(() => form.trunkType === 2 || form.trunkType === 3)

function openCreate() {
  editingId.value = null
  originalConnectType.value = null
  resetFieldErrors()
  Object.assign(form, {
    name: '',
    trunkType: 3,
    connectType: 1,
    host: '',
    port: 5060,
    transport: 'udp',
    lineNumber: '',
    authUsername: '',
    authPassword: '',
    fromUser: '',
    fromDomain: '',
    prefix: '',
    addZero: false,
    maxContacts: 1,
    waitAnswerSeconds: 30,
    description: '',
    enabled: true
  })
  formVisible.value = true
}

function openEdit(record: CallTrunk) {
  editingId.value = record.id ?? null
  originalConnectType.value = record.connectType ?? 1
  resetFieldErrors()
  Object.assign(form, {
    name: record.name,
    trunkType: record.trunkType ?? 3,
    connectType: record.connectType ?? 1,
    host: record.host,
    port: record.port ?? 5060,
    transport: record.transport ?? 'udp',
    lineNumber: record.lineNumber ?? '',
    authUsername: record.authUsername ?? '',
    // 密码只写不读，编辑时留空沿用原密码
    authPassword: '',
    fromUser: record.fromUser ?? '',
    fromDomain: record.fromDomain ?? '',
    prefix: record.prefix ?? '',
    addZero: record.addZero === true,
    maxContacts: record.maxContacts ?? 1,
    waitAnswerSeconds: record.waitAnswerSeconds ?? 30,
    description: record.description ?? '',
    enabled: record.enabled !== false
  })
  formVisible.value = true
}

function validateHost(): boolean {
  const host = form.host.trim()
  if (!host) {
    failField('host', '对端地址不能为空')
    return false
  }
  const ipv4 = /^((25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)$/
  if (form.connectType === 1) {
    const cidr = /^((25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d{2}|[1-9]?\d)\/(3[0-2]|[12]?\d)$/
    if (!ipv4.test(host) && !cidr.test(host)) {
      failField('host', 'IP 对接的对端地址必须填 IPv4 或 IPv4/CIDR')
      return false
    }
    if (canOutbound.value && host.includes('/')) {
      failField('host', '需要外呼的线路不能用 CIDR 网段，请填具体对端 IP')
      return false
    }
    return true
  }
  if (host.includes('/')) {
    failField('host', '账号认证的对端地址不能是 CIDR')
    return false
  }
  return true
}

async function submit() {
  resetFieldErrors()
  if (!form.name.trim()) return failField('name', '线路名称不能为空')
  if (!validateHost()) return
  if (!form.port || form.port < 1 || form.port > 65535) {
    return failField('port', '端口需在 1-65535 之间')
  }
  if (isAuthMode.value) {
    if (!form.authUsername?.trim()) return failField('authUsername', '账号认证方式必须填写认证账号')
    if (!editingId.value || originalConnectType.value !== 2) {
      if (!form.authPassword) return failField('authPassword', '新增账号认证线路必须填写认证密码')
    }
  }

  formLoading.value = true
  try {
    if (editingId.value) {
      await updateTrunk({ ...form, id: editingId.value })
    } else {
      await createTrunk({ ...form })
    }
    message.success(editingId.value ? '已更新并同步到 Asterisk' : '已新增并同步到 Asterisk')
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function toggle(record: CallTrunk, enabled: boolean) {
  if (!record.id) return
  try {
    const res = await changeTrunkEnabled(record.id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchList()
      return
    }
    record.enabled = enabled
    message.success(`${enabled ? '已启用' : '已停用'}线路 ${record.name}`)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

async function resync(record: CallTrunk) {
  if (!record.id) return
  try {
    await syncTrunk(record.id)
    message.success(`已重新下发线路 ${record.name} 到 Asterisk`)
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmRemove(record: CallTrunk) {
  confirmAction({
    title: '删除线路',
    okText: '删除',
    content: `确认删除线路「${record.name}」？Asterisk 端点会一并回收；被路由或未结束外呼任务引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeTrunk(record.id as number)
        message.success(`已删除线路 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function typeLabel(value?: number) {
  return TRUNK_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '双向'
}

function connectLabel(value?: number) {
  return TRUNK_CONNECT_OPTIONS.find((item) => item.value === value)?.label ?? 'IP 对接'
}

function transportLabel(value?: string) {
  return TRUNK_TRANSPORT_OPTIONS.find((item) => item.value === value)?.label ?? value ?? 'UDP'
}

onMounted(fetchList)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <el-tooltip content="线路直接对应 Asterisk PJSIP 端点，端点标识为 trunk_<ID>，外呼拨号串为 PJSIP/被叫号码@trunk_<ID>。IP 对接按对端 IP/CIDR 识别；账号认证可承接对端注册并用于出局鉴权。停用即回收端点，删除前会检查是否仍被路由引用。">
            <el-button type="text" circle aria-label="线路说明">
              <QuestionFilled />
            </el-button>
          </el-tooltip>
        </span>
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">线路</span>
            <el-input class="xf-w-150" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">对端</span>
            <el-input class="xf-w-150" v-model="query.host" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">用途</span>
            <el-select class="xf-w-110"
 v-model="query.trunkType"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in TRUNK_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <el-button v-if="!isMobile" type="link" @click="showMore = !showMore">
          {{ showMore ? '收起筛选' : '更多筛选' }}
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            新建线路
          </el-button>
        </div>
      </div>

      <div v-if="showMore" class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">对接</span>
          <el-select class="xf-w-120"
 v-model="query.connectType"
 clearable
 placeholder="全部"
            
          >
<el-option v-for="(opt, optIdx) in TRUNK_CONNECT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </div>
        <div class="xf-field">
          <span class="xf-field__label">状态</span>
          <el-select class="xf-w-105"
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
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="线路名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="用途" width="88">
        <template #default="{ row }">
        <!-- 用途是分类而非状态，不套状态语义色；统一中性灰靠文字区分 -->
        <el-tag>{{ typeLabel(row.trunkType) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="对端地址" width="150">
        <template #default="{ row }">
        {{ row.host }}:{{ row.port || 5060 }}
        <span class="muted">/ {{ transportLabel(row.transport) }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="80">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggle(row, checked)"
        inline-prompt />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="resync" @click="resync(row)">重新下发</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="线路名称" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="用途" width="80">
        <template #default="{ row }">
        <!-- 用途是分类而非状态，不套状态语义色；统一中性灰靠文字区分 -->
        <el-tag>{{ typeLabel(row.trunkType) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="对接方式" width="84">
        <template #default="{ row }">
        <el-tag>{{ connectLabel(row.connectType) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="对端地址" width="132">
        <template #default="{ row }">
        {{ row.host }}:{{ row.port || 5060 }}
        <span class="muted">/ {{ transportLabel(row.transport) }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="lineNumber" label="线路号码" width="110">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="端点标识" width="140" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip :content="endpointLabel(row)"><span class="endpoint">{{ endpointLabel(row) }}</span></el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="72">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
        @change="(checked: boolean) => toggle(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="176">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="resync" @click="resync(row)">重新下发</el-dropdown-item>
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
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建线路</el-button>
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
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ endpointLabel(item) }}</div>
              </div>
              <el-switch
                :model-value="item.enabled !== false"
 active-text="启用"
 inactive-text="停用"
 size="small"
                @change="(checked: boolean) => toggle(item, checked)"
              />
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>用途</label>
                <span>{{ typeLabel(item.trunkType) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>对接</label>
                <span>{{ connectLabel(item.connectType) }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>对端</label>
                <span>{{ item.host }}:{{ item.port || 5060 }} / {{ transportLabel(item.transport) }}</span>
              </div>
              <div class="xf-mcard__row xf-mcard__row--full">
                <label>线路号</label>
                <span>{{ item.lineNumber || '—' }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="resync" @click="resync(item)">重新下发</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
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

    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑线路' : '新建线路'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="线路名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" placeholder="如 电信主线路" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="用途">
              <el-select v-model="form.trunkType"  >
<el-option v-for="(opt, optIdx) in TRUNK_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="对接方式">
              <el-select v-model="form.connectType"  >
<el-option v-for="(opt, optIdx) in TRUNK_CONNECT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item
              :label="isAuthMode ? '对端地址（IP 或域名）' : '对端地址（IPv4 或 CIDR）'"
 required
              
              :error="fieldHelp('host')"
            >
              <el-input v-model="form.host" placeholder="如 202.96.1.10 或 sip.example.com" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item
 label="端口"
              
              :error="fieldHelp('port')"
            >
              <el-input-number class="xf-w-full" v-model="form.port" :min="1" :max="65535" :precision="0" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="传输协议">
              <el-select v-model="form.transport"  >
<el-option v-for="(opt, optIdx) in TRUNK_TRANSPORT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="线路号码" >
              <el-input v-model="form.lineNumber" placeholder="如 4008001234" />
            <div class="form-hint">写入 endpoint.callerid，用作外呼显示号码</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="被叫号码前缀" >
              <el-input v-model="form.prefix" placeholder="如 0，没有可留空" />
            <div class="form-hint">外呼时自动加在号码前</div>
</el-form-item>
          </el-col>

          <el-col v-if="isAuthMode" :span="12">
            <el-form-item
 label="认证账号"
 required
              
              :error="fieldHelp('authUsername')"
            >
              <el-input v-model="form.authUsername" placeholder="对端分配的 SIP 账号" />
            </el-form-item>
          </el-col>
          <el-col v-if="isAuthMode" :span="12">
            <el-form-item
 label="认证密码"
              :required="!editingId"
 
              
              :error="fieldHelp('authPassword')"
            >
              <el-input v-model="form.authPassword" type="password" show-password placeholder="新增必填" autocomplete="new-password" />
            <div class="form-hint">编辑时留空表示沿用原密码</div>
</el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="出局 From 用户" >
              <el-input v-model="form.fromUser" placeholder="可选" />
            <div class="form-hint">留空由对端决定</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="出局 From 域" >
              <el-input v-model="form.fromDomain" placeholder="可选" />
            <div class="form-hint">留空使用对端地址</div>
</el-form-item>
          </el-col>

          <el-col :span="6">
            <el-form-item label="外地号码补 0">
              <el-switch v-model="form.addZero" />
            </el-form-item>
          </el-col>
          <el-col v-if="isAuthMode" :span="6">
            <el-form-item label="最大注册数">
              <el-input-number class="xf-w-full" v-model="form.maxContacts" :min="1" :max="10" :precision="0" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="等待接听（秒）">
              <el-input-number class="xf-w-full" v-model="form.waitAnswerSeconds" :min="5" :max="120" :precision="0" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>

          <el-col :span="24">
            <el-form-item label="描述">
              <el-input type="textarea" v-model="form.description" :rows="2" placeholder="运营商、合同或对接人信息" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存并下发</el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
  }
}

.endpoint {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
  color: var(--xf-text-2);
  font-family: 'SFMono-Regular', Consolas, monospace;
  font-size: var(--xf-font-xs);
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

.muted {
  color: var(--xf-text-2, #8c8c8c);
}
</style>