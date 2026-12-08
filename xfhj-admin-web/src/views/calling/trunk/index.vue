<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SyncOutlined } from '@ant-design/icons-vue'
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

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '线路名称', dataIndex: 'name', width: 150, ellipsis: true },
        { title: '用途', key: 'trunkType', width: 88 },
        { title: '对端地址', key: 'host', width: 150 },
        { title: '启用', key: 'enabled', width: 80 },
        { title: '操作', key: 'action', width: 160 }
      ]
    : [
        // 八个列全给显式宽度，合计 934 ≤ 1280 档内容宽 958：原先三个自适应列分到 ~63px，
        // 「对接方式/端点标识」这类四字标题必换行
        { title: '线路名称', dataIndex: 'name', width: 140, ellipsis: true },
        { title: '用途', key: 'trunkType', width: 80 },
        { title: '对接方式', key: 'connectType', width: 84 },
        { title: '对端地址', key: 'host', width: 132 },
        { title: '线路号码', dataIndex: 'lineNumber', width: 110 },
        { title: '端点标识', key: 'endpoint', width: 140, ellipsis: true },
        { title: '启用', key: 'enabled', width: 72 },
        { title: '操作', key: 'action', width: 176 }
      ]
)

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
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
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

function onTableChange(page: { current?: number; pageSize?: number }) {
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
          <a-tooltip title="线路直接对应 Asterisk PJSIP 端点，端点标识为 trunk_<ID>，外呼拨号串为 PJSIP/被叫号码@trunk_<ID>。IP 对接按对端 IP/CIDR 识别；账号认证可承接对端注册并用于出局鉴权。停用即回收端点，删除前会检查是否仍被路由引用。">
            <a-button type="text" shape="circle" aria-label="线路说明">
              <QuestionCircleOutlined />
            </a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">线路</span>
            <a-input class="xf-w-150" v-model:value="query.name" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">对端</span>
            <a-input class="xf-w-150" v-model:value="query.host" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">用途</span>
            <a-select class="xf-w-110"
              v-model:value="query.trunkType"
              allow-clear
              placeholder="全部"
              :options="TRUNK_TYPE_OPTIONS"
            />
          </div>
        </template>
        <a-button type="primary" @click="search">查询</a-button>
        <a-button v-if="!isMobile" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <a-button v-if="!isMobile" type="link" @click="showMore = !showMore">
          {{ showMore ? '收起筛选' : '更多筛选' }}
        </a-button>
        <div class="toolbar__right">
          <a-button type="primary" @click="openCreate">
            <PlusOutlined />
            新建线路
          </a-button>
        </div>
      </div>

      <div v-if="showMore" class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">对接</span>
          <a-select class="xf-w-120"
            v-model:value="query.connectType"
            allow-clear
            placeholder="全部"
            :options="TRUNK_CONNECT_OPTIONS"
          />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">状态</span>
          <a-select class="xf-w-105"
            v-model:value="query.enabled"
            allow-clear
            placeholder="全部"
            :options="[
              { label: '启用', value: true },
              { label: '停用', value: false }
            ]"
          />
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
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'trunkType'">
            <!-- 用途是分类而非状态，不套状态语义色；统一中性灰靠文字区分 -->
            <a-tag>{{ typeLabel(record.trunkType) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'connectType'">
            <a-tag>{{ connectLabel(record.connectType) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'host'">
            {{ record.host }}:{{ record.port || 5060 }}
            <span class="muted">/ {{ transportLabel(record.transport) }}</span>
          </template>
          <template v-else-if="column.key === 'endpoint'">
            <a-tooltip :title="endpointLabel(record)"><span class="endpoint">{{ endpointLabel(record) }}</span></a-tooltip>
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled !== false"
              checked-children="启用"
              un-checked-children="停用"
              size="small"
              @change="(checked: boolean) => toggle(record, checked)"
            />
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="resync" @click="resync(record)">重新下发</a-menu-item>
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
              <a-button v-else type="primary" @click="openCreate">新建线路</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ endpointLabel(item) }}</div>
              </div>
              <a-switch
                :checked="item.enabled !== false"
                checked-children="启用"
                un-checked-children="停用"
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
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item key="resync" @click="resync(item)">重新下发</a-menu-item>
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

    <a-drawer
      v-model:open="formVisible"
      :title="editingId ? '编辑线路' : '新建线路'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="线路名称"
              required
              :validate-status="fieldStatus('name')"
              :help="fieldHelp('name')"
            >
              <a-input v-model:value="form.name" placeholder="如 电信主线路" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="用途">
              <a-select v-model:value="form.trunkType" :options="TRUNK_TYPE_OPTIONS" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="对接方式">
              <a-select v-model:value="form.connectType" :options="TRUNK_CONNECT_OPTIONS" />
            </a-form-item>
          </a-col>

          <a-col :span="12">
            <a-form-item
              :label="isAuthMode ? '对端地址（IP 或域名）' : '对端地址（IPv4 或 CIDR）'"
              required
              :validate-status="fieldStatus('host')"
              :help="fieldHelp('host')"
            >
              <a-input v-model:value="form.host" placeholder="如 202.96.1.10 或 sip.example.com" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item
              label="端口"
              :validate-status="fieldStatus('port')"
              :help="fieldHelp('port')"
            >
              <a-input-number class="xf-w-full" v-model:value="form.port" :min="1" :max="65535" :precision="0" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="传输协议">
              <a-select v-model:value="form.transport" :options="TRUNK_TRANSPORT_OPTIONS" />
            </a-form-item>
          </a-col>

          <a-col :span="12">
            <a-form-item label="线路号码" extra="写入 endpoint.callerid，用作外呼显示号码">
              <a-input v-model:value="form.lineNumber" placeholder="如 4008001234" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="被叫号码前缀" extra="外呼时自动加在号码前">
              <a-input v-model:value="form.prefix" placeholder="如 0，没有可留空" />
            </a-form-item>
          </a-col>

          <a-col v-if="isAuthMode" :span="12">
            <a-form-item
              label="认证账号"
              required
              :validate-status="fieldStatus('authUsername')"
              :help="fieldHelp('authUsername')"
            >
              <a-input v-model:value="form.authUsername" placeholder="对端分配的 SIP 账号" />
            </a-form-item>
          </a-col>
          <a-col v-if="isAuthMode" :span="12">
            <a-form-item
              label="认证密码"
              :required="!editingId"
              extra="编辑时留空表示沿用原密码"
              :validate-status="fieldStatus('authPassword')"
              :help="fieldHelp('authPassword')"
            >
              <a-input-password v-model:value="form.authPassword" placeholder="新增必填" />
            </a-form-item>
          </a-col>

          <a-col :span="12">
            <a-form-item label="出局 From 用户" extra="留空由对端决定">
              <a-input v-model:value="form.fromUser" placeholder="可选" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="出局 From 域" extra="留空使用对端地址">
              <a-input v-model:value="form.fromDomain" placeholder="可选" />
            </a-form-item>
          </a-col>

          <a-col :span="6">
            <a-form-item label="外地号码补 0">
              <a-switch v-model:checked="form.addZero" />
            </a-form-item>
          </a-col>
          <a-col v-if="isAuthMode" :span="6">
            <a-form-item label="最大注册数">
              <a-input-number class="xf-w-full" v-model:value="form.maxContacts" :min="1" :max="10" :precision="0" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="等待接听（秒）">
              <a-input-number class="xf-w-full" v-model:value="form.waitAnswerSeconds" :min="5" :max="120" :precision="0" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="启用">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>

          <a-col :span="24">
            <a-form-item label="描述">
              <a-textarea v-model:value="form.description" :rows="2" placeholder="运营商、合同或对接人信息" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submit">保存并下发</a-button>
        </div>
      </template>
    </a-drawer>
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

.muted {
  color: var(--xf-text-2, #8c8c8c);
}
</style>