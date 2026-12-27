<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Refresh, MagicStick, Download, Phone } from '@element-plus/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  getLineProviderCatalog,
  getLineProviderStatus,
  listLineNumbers,
  provisionLine,
  deprovisionLine,
  reserveLineNumber,
  releaseLineNumber,
  queryLineUsage,
  testLineProvider,
  LINE_TEST_MODE_OPTIONS,
  type LineProviderCatalog,
  type LineProviderDescriptor,
  type LineProviderStatus,
  type LineProviderTestResult,
  type LineProvisionResult,
  type LineNumberInfo,
  type LineNumberResult,
  type LineUsageResult
} from '@/apis/lineProvider'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 窄屏：目录列合并，避免 1280 以下挤爆 */
const { isMobile: isNarrow } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作「供应商还没配置」 */
const loadError = ref(false)
const catalog = ref<LineProviderCatalog | null>(null)
const providers = ref<LineProviderDescriptor[]>([])
const activeProvider = ref<string>('')
const status = ref<LineProviderStatus | null>(null)
const numbers = ref<LineNumberInfo[]>([])

const providerOptions = computed(() =>
  providers.value.map((item) => ({ label: item.name || item.code, value: item.code }))
)



const capabilityText = (row: LineProviderDescriptor) => {
  const caps = row.capabilities ?? {}
  const names: string[] = []
  if (caps.provision) names.push('开通')
  if (caps.deprovision) names.push('回收')
  if (caps.test) names.push('测试')
  if (caps.listNumbers) names.push('号码')
  if (caps.reserveNumber) names.push('预留')
  if (caps.releaseNumber) names.push('释放')
  if (caps.usage) names.push('话单')
  return names.length ? names.join(' / ') : '—'
}

async function fetchAll() {
  loading.value = true
  loadError.value = false
  try {
    const [cat, st, nums] = await Promise.all([
      getLineProviderCatalog(),
      getLineProviderStatus(activeProvider.value || undefined),
      listLineNumbers(activeProvider.value || undefined)
    ])
    catalog.value = cat.data ?? null
    providers.value = cat.data?.providers ?? []
    if (!activeProvider.value && cat.data?.activeProvider) {
      activeProvider.value = cat.data.activeProvider
    }
    status.value = st.data ?? null
    numbers.value = nums.data ?? []
  } catch (e) {
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

async function fetchNumbers() {
  try {
    const res = await listLineNumbers(activeProvider.value || undefined)
    numbers.value = res.data ?? []
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

async function refreshStatus() {
  try {
    const res = await getLineProviderStatus(activeProvider.value || undefined)
    status.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function switchProvider() {
  refreshStatus()
  fetchNumbers()
}

/* ---- 线路测试（默认干跑） ---- */
const testVisible = ref(false)
const testLoading = ref(false)
const testForm = reactive<{ mode: string; phone: string; did: string; dryRun: boolean }>({
  mode: 'connectivity',
  phone: '',
  did: '',
  dryRun: true
})
const testResult = ref<LineProviderTestResult | null>(null)

function openTest() {
  testResult.value = null
  resetFieldErrors()
  testForm.mode = 'connectivity'
  testForm.phone = ''
  testForm.did = ''
  testForm.dryRun = true
  testVisible.value = true
}

async function submitTest() {
  testLoading.value = true
  try {
    const res = await testLineProvider({
      provider: activeProvider.value || undefined,
      mode: testForm.mode,
      phone: testForm.phone.trim() || undefined,
      did: testForm.did.trim() || undefined,
      dryRun: testForm.dryRun
    })
    testResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    testLoading.value = false
  }
}

/* ---- 开通 / 回收 ---- */
const provisionVisible = ref(false)
const provisionLoading = ref(false)
const provisionMode = ref<'create' | 'remove'>('create')
const provisionForm = reactive<{
  trunkId: number | undefined
  trunkName: string
  lineNumber: string
  connectType: string
  host: string
  port: number | undefined
  authUsername: string
  authPassword: string
  providerRef: string
  dryRun: boolean
}>({
  trunkId: undefined,
  trunkName: '',
  lineNumber: '',
  connectType: 'sip-trunk',
  host: '',
  port: undefined,
  authUsername: '',
  authPassword: '',
  providerRef: '',
  dryRun: true
})
const provisionResult = ref<LineProvisionResult | null>(null)

function openProvision(mode: 'create' | 'remove') {
  provisionMode.value = mode
  provisionResult.value = null
  resetFieldErrors()
  Object.assign(provisionForm, {
    trunkId: undefined,
    trunkName: '',
    lineNumber: '',
    connectType: 'sip-trunk',
    host: '',
    port: undefined,
    authUsername: '',
    authPassword: '',
    providerRef: '',
    dryRun: true
  })
  provisionVisible.value = true
}

async function submitProvision() {
  if (provisionMode.value === 'create') {
    if (!provisionForm.trunkName.trim()) return failField('trunkName', '中继名称不能为空')
    if (!provisionForm.host.trim()) return failField('host', '对接地址不能为空')
  } else if (!provisionForm.trunkId && !provisionForm.providerRef.trim()) {
    return failField('providerRef', '回收需要中继ID或供应商引用')
  }
  resetFieldErrors()
  provisionLoading.value = true
  try {
    const payload = {
      provider: activeProvider.value || undefined,
      trunkId: provisionForm.trunkId,
      dryRun: provisionForm.dryRun
    }
    const res =
      provisionMode.value === 'create'
        ? await provisionLine({
            ...payload,
            trunkName: provisionForm.trunkName.trim(),
            lineNumber: provisionForm.lineNumber.trim() || undefined,
            connectType: provisionForm.connectType,
            host: provisionForm.host.trim(),
            port: provisionForm.port,
            authUsername: provisionForm.authUsername.trim() || undefined,
            authPassword: provisionForm.authPassword || undefined
          })
        : await deprovisionLine({
            ...payload,
            providerRef: provisionForm.providerRef.trim() || undefined
          })
    provisionResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    provisionLoading.value = false
  }
}

/* ---- 号码预留 / 释放 ---- */
const numberVisible = ref(false)
const numberLoading = ref(false)
const numberMode = ref<'reserve' | 'release'>('reserve')
const numberForm = reactive<{ number: string; region: string; numberType: string; providerRef: string; dryRun: boolean }>({
  number: '',
  region: '',
  numberType: '',
  providerRef: '',
  dryRun: true
})
const numberResult = ref<LineNumberResult | null>(null)

function openNumber(mode: 'reserve' | 'release', record?: LineNumberInfo) {
  numberMode.value = mode
  numberResult.value = null
  resetFieldErrors()
  numberForm.number = record?.number ?? ''
  numberForm.region = record?.region ?? ''
  numberForm.numberType = record?.numberType ?? ''
  numberForm.providerRef = record?.providerRef ?? ''
  numberForm.dryRun = true
  numberVisible.value = true
}

async function submitNumber() {
  if (!numberForm.number.trim()) return failField('number', '号码不能为空')
  if (numberMode.value === 'release' && !numberForm.providerRef.trim()) {
    return failField('providerRef', '释放需要供应商引用')
  }
  resetFieldErrors()
  numberLoading.value = true
  try {
    const payload = {
      provider: activeProvider.value || undefined,
      number: numberForm.number.trim(),
      dryRun: numberForm.dryRun
    }
    const res =
      numberMode.value === 'reserve'
        ? await reserveLineNumber({
            ...payload,
            region: numberForm.region.trim() || undefined,
            numberType: numberForm.numberType.trim() || undefined
          })
        : await releaseLineNumber({
            ...payload,
            providerRef: numberForm.providerRef.trim()
          })
    numberResult.value = res.data ?? null
    if (res.data?.success !== false) fetchNumbers()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    numberLoading.value = false
  }
}

function confirmNumberAction(record: LineNumberInfo, mode: 'reserve' | 'release') {
  confirmAction({
    title: mode === 'reserve' ? '预留号码' : '释放号码',
    okText: mode === 'reserve' ? '预留' : '释放',
    content:
      mode === 'reserve'
        ? `确认预留「${record.number}」？真实预留会产生运营商侧费用。`
        : `确认释放「${record.number}」？释放前需先解除本地 DID、路由与外呼任务引用。`,
    onOk: async () => {
      try {
        const res =
          mode === 'reserve'
            ? await reserveLineNumber({ provider: activeProvider.value || undefined, number: record.number, dryRun: true })
            : await releaseLineNumber({
                provider: activeProvider.value || undefined,
                number: record.number,
                providerRef: record.providerRef,
                dryRun: true
              })
        if (res.data?.success === false) {
          message.warning(res.data.message || '操作未生效')
        } else {
          message.success(mode === 'reserve' ? '号码已预留（干跑）' : '号码已释放（干跑）')
        }
        fetchNumbers()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ---- 用量/话单汇总（默认干跑） ---- */
const usage = ref<LineUsageResult | null>(null)
const usageLoading = ref(false)

async function submitUsage() {
  usageLoading.value = true
  try {
    const res = await queryLineUsage({
      provider: activeProvider.value || undefined,
      dryRun: true
    })
    usage.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    usageLoading.value = false
  }
}

onMounted(fetchAll)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">供应商</span>
          <el-select
 class="xf-w-200"
 v-model="activeProvider"
            
 clearable
 placeholder="当前激活项"
            @change="switchProvider"
          >
<el-option v-for="(opt, optIdx) in providerOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </div>
        <el-button :loading="loading" @click="fetchAll">
          <Refresh />
          刷新
        </el-button>
        <el-button type="primary" @click="openTest">
          <MagicStick />
          线路测试
        </el-button>
        <el-button @click="openProvision('create')">
          <Download />
          开通线路
        </el-button>
        <el-button @click="openProvision('remove')">回收线路</el-button>
        <span v-if="status" class="status-text">
          状态：{{ status.configured === false ? '未配置' : status.healthy ? '正常' : '异常' }}
          <template v-if="status.latencyMs !== undefined"> · {{ status.latencyMs }}ms</template>
        </span>
      </div>
      <div v-if="loadError" class="alert alert--error">
        供应商信息加载失败，请检查服务后重试。
        <el-button size="small" @click="fetchAll">重试</el-button>
      </div>
    </div>

    <div class="xf-card xf-card--solid">
      <h3 class="block-title">供应商目录</h3>
      <el-table v-if="!isMobile" :data="providers" v-loading="loading" row-key="code" size="small"
          :class="{ 'xf-table-scroll': isNarrow, 'xf-table-scroll--x340': isNarrow }">
<el-table-column v-if="isNarrow" prop="name" label="供应商" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrow" prop="code" label="编码" width="150" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tag v-if="row.code === catalog?.activeProvider" type="success">激活</el-tag>
        {{ row.code }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="description" label="说明" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" label="能力" width="220">
        <template #default="{ row }">
        {{ capabilityText(row as LineProviderDescriptor) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="接入模式" width="110">
        <template #default="{ row }">
        {{ (row as LineProviderDescriptor).implemented === false ? '预留' : (row as LineProviderDescriptor).testMode ? '测试' : '正式' }}
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="没有已装配的线路供应商" />
        </template>
      </el-table>
      <template v-else>
        <MobileCardList
          :items="providers"
          :loading="loading"
 empty-description="没有已装配的线路供应商"
        >
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">
                  {{ item.name || item.code }}
                  <el-tag v-if="item.code === catalog?.activeProvider" type="success">激活</el-tag>
                </div>
                <div class="xf-mcard__sub">{{ item.code }}</div>
              </div>
              <el-button size="small" @click="openTest">测试</el-button>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>能力</label>
                <span>{{ capabilityText(item) }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>模式</label>
                <span>{{ item.implemented === false ? '预留' : item.testMode ? '测试' : '正式' }}</span>
              </div>
              <div v-if="item.description" class="xf-mcard__row">
                <label>说明</label>
                <span>{{ item.description }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openProvision('create')">开通</a>
              <a class="danger-link" @click="openProvision('remove')">回收</a>
            </div>
          </template>
        </MobileCardList>
      </template>
      <p v-if="catalog?.testMode" class="tip">当前为测试模式，开通/回收默认干跑，不会产生真实副作用。</p>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar toolbar--between">
        <h3 class="block-title">号码资源</h3>
        <el-button size="small" @click="openNumber('reserve')">
          <Phone />
          预留号码
        </el-button>
      </div>
      <el-table v-if="!isMobile" :data="numbers" v-loading="loading" row-key="number" size="small"
          :class="isNarrow ? 'xf-table-scroll xf-table-scroll--x420' : 'xf-table-scroll xf-table-scroll--x940'">
<el-table-column v-if="isNarrow" prop="number" label="号码" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrow" prop="status" label="状态" width="90">
        </el-table-column>
        <el-table-column v-if="isNarrow" label="操作" width="120">
        <template #default="{ row }">
        <el-button size="small" type="link" @click="confirmNumberAction(row as LineNumberInfo, 'reserve')">预留</el-button>
        <el-button size="small" type="link" @click="confirmNumberAction(row as LineNumberInfo, 'release')">释放</el-button>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="number" label="号码" width="170">
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="providerRef" label="供应商引用" width="180" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="status" label="状态" width="100">
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="numberType" label="类型" width="100">
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="region" label="地区" width="110">
        </el-table-column>
        <el-table-column v-if="!(isNarrow)" prop="monthlyFeeFen" label="月租(分)" width="100">
        </el-table-column>
        <el-table-column v-else label="操作" width="150">
        <template #default="{ row }">
        <el-button size="small" type="link" @click="confirmNumberAction(row as LineNumberInfo, 'reserve')">预留</el-button>
        <el-button size="small" type="link" @click="confirmNumberAction(row as LineNumberInfo, 'release')">释放</el-button>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="供应商侧暂无可开号码" />
        </template>
      </el-table>
      <MobileCardList
 v-else
        :items="numbers"
        :loading="loading"
 empty-description="供应商侧暂无可开号码"
      >
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div>
              <div class="xf-mcard__title">{{ item.number }}</div>
              <div class="xf-mcard__sub">{{ item.providerRef || '—' }}</div>
            </div>
            <el-tag>{{ item.status || '未知' }}</el-tag>
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row">
              <label>类型</label>
              <span>{{ item.numberType || '—' }}</span>
            </div>
            <div class="xf-mcard__row">
              <label>地区</label>
              <span>{{ item.region || '—' }}</span>
            </div>
            <div class="xf-mcard__row">
              <label>月租</label>
              <span>{{ item.monthlyFeeFen ?? 0 }} 分</span>
            </div>
          </div>
          <div class="xf-mcard__actions">
            <a @click="confirmNumberAction(item, 'reserve')">预留</a>
            <a class="danger" @click="confirmNumberAction(item, 'release')">释放</a>
          </div>
        </template>
      </MobileCardList>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar toolbar--between">
        <h3 class="block-title">用量 / 话单汇总</h3>
        <el-button size="small" :loading="usageLoading" @click="submitUsage">查询</el-button>
      </div>
      <template v-if="usage">
        <div class="stats-grid">
          <div class="xf-card stat-card">
            <div class="stat-card__label">总呼叫</div>
            <div class="stat-card__value">{{ usage.totalCalls ?? 0 }}</div>
            <div class="stat-card__foot">接通 {{ usage.connectedCalls ?? 0 }} 通</div>
          </div>
          <div class="xf-card stat-card">
            <div class="stat-card__label">总时长</div>
            <div class="stat-card__value">{{ usage.totalDurationSeconds ?? 0 }}<span>秒</span></div>
          </div>
          <div class="xf-card stat-card">
            <div class="stat-card__label">费用</div>
            <div class="stat-card__value">{{ usage.totalFeeFen ?? 0 }}<span>分</span></div>
            <div class="stat-card__foot">{{ usage.currency || '' }}</div>
          </div>
          <div class="xf-card stat-card">
            <div class="stat-card__label">数据来源</div>
            <div class="stat-card__value">{{ usage.simulated ? '模拟' : '真实' }}</div>
            <div class="stat-card__foot">{{ usage.message || '—' }}</div>
          </div>
        </div>
      </template>
      <EmptyState v-else description="点击「查询」获取用量汇总" />
    </div>

    <!-- 线路测试 -->
    <el-dialog
 v-model="testVisible"
 title="线路测试（默认干跑）"
 width="480px"
      
      
    >
      <el-form label-position="top">
        <el-form-item label="测试模式">
          <el-select v-model="testForm.mode"  >
<el-option v-for="(opt, optIdx) in LINE_TEST_MODE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
        <el-form-item label="被叫号码">
          <el-input v-model="testForm.phone" placeholder="可选" clearable />
        </el-form-item>
        <el-form-item label="DID">
          <el-input v-model="testForm.did" placeholder="可选" clearable />
        </el-form-item>
        <el-form-item label="干跑">
          <el-switch v-model="testForm.dryRun" active-text="是" inactive-text="否" inline-prompt />
        </el-form-item>
      </el-form>
      <div v-if="testResult" class="alert" :class="testResult.success ? 'alert--success' : 'alert--error'">
        {{ testResult.success ? '通过' : '未通过' }} · {{ testResult.message }}
        <template v-if="testResult.simulated">（模拟结果）</template>
      </div>
    <template #footer>
          <el-button @click="testVisible = false">取消</el-button>
          <el-button type="primary" :loading="testLoading" @click="submitTest">保存</el-button>
        </template>
</el-dialog>

    <!-- 开通 / 回收 -->
    <el-dialog
 v-model        ="provisionVisible"
      :title="provisionMode === 'create' ? '开通线路（默认干跑）' : '回收线路（默认干跑）'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <template v-if="provisionMode === 'create'">
          <el-form-item label="中继名称" required  :error="fieldHelp('trunkName')">
            <el-input v-model="provisionForm.trunkName" placeholder="如 移动 SIP 中继" clearable />
          </el-form-item>
          <el-form-item label="对接方式">
            <el-select
 v-model="provisionForm.connectType"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: 'SIP 中继', value: 'sip-trunk' },
                { label: 'API', value: 'api' }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </el-form-item>
          <el-form-item label="对接地址" required  :error="fieldHelp('host')">
            <el-input v-model="provisionForm.host" placeholder="host 或 IP" clearable />
          </el-form-item>
          <el-form-item label="端口">
            <el-input-number v-model="provisionForm.port" class="xf-w-160" :min="1" :max="65535" placeholder="可选" />
          </el-form-item>
          <el-form-item label="线路号码">
            <el-input v-model="provisionForm.lineNumber" placeholder="可选" clearable />
          </el-form-item>
          <el-form-item label="认证账号">
            <el-input v-model="provisionForm.authUsername" placeholder="可选" clearable />
          </el-form-item>
          <el-form-item label="认证密码">
            <el-input v-model="provisionForm.authPassword" type="password" show-password placeholder="可选" clearable autocomplete="new-password" />
          </el-form-item>
        </template>
        <template v-else>
          <el-form-item label="中继ID">
            <el-input-number v-model="provisionForm.trunkId" class="xf-w-200" :min="1" placeholder="可选" />
          </el-form-item>
          <el-form-item
 label="供应商引用"
            
            :error="fieldHelp('providerRef')"
          >
            <el-input v-model="provisionForm.providerRef" placeholder="可选" clearable />
          </el-form-item>
        </template>
        <el-form-item label="干跑">
          <el-switch v-model="provisionForm.dryRun" active-text="是" inactive-text="否" />
        </el-form-item>
      </el-form>
      <div
 v-if="provisionResult"
 class="alert"
        :class="provisionResult.success ? 'alert--success' : 'alert--error'"
      >
        {{ provisionResult.success ? '成功' : '失败' }} · {{ provisionResult.message }}
        <template v-if="provisionResult.providerRef"> · 引用 {{ provisionResult.providerRef }}</template>
        <template v-if="provisionResult.simulated">（模拟结果）</template>
      </div>
    <template #footer>
          <el-button @click="provisionVisible = false">取消</el-button>
          <el-button type="primary" :loading="provisionLoading" @click="submitProvision">保存</el-button>
        </template>
</el-dialog>

    <!-- 号码预留 / 释放 -->
    <el-dialog
 v-model="numberVisible"
      :title="numberMode === 'reserve' ? '预留号码（默认干跑）' : '释放号码（默认干跑）'"
 width="480px"
      
      
    >
      <el-form label-position="top">
        <el-form-item label="号码" required  :error="fieldHelp('number')">
          <el-input v-model="numberForm.number" placeholder="如 95xxx" clearable />
        </el-form-item>
        <template v-if="numberMode === 'reserve'">
          <el-form-item label="地区">
            <el-input v-model="numberForm.region" placeholder="可选" clearable />
          </el-form-item>
          <el-form-item label="号码类型">
            <el-input v-model="numberForm.numberType" placeholder="可选" clearable />
          </el-form-item>
        </template>
        <div v-else class="xf-field">
          <span class="xf-field__label">供应商引用</span>
          <el-input v-model="numberForm.providerRef" placeholder="释放需要供应商引用" clearable />
          <span v-if="fieldStatus('providerRef')" class="xf-field__help">{{ fieldHelp('providerRef') }}</span>
        </div>
        <el-form-item label="干跑">
          <el-switch v-model="numberForm.dryRun" active-text="是" inactive-text="否" />
        </el-form-item>
      </el-form>
      <div
 v-if="numberResult"
 class="alert"
        :class="numberResult.success === false ? 'alert--error' : 'alert--success'"
      >
        {{ numberResult.message }}
        <template v-if="numberResult.simulated">（模拟结果）</template>
      </div>
    <template #footer>
          <el-button @click="numberVisible = false">取消</el-button>
          <el-button type="primary" :loading="numberLoading" @click="submitNumber">保存</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar--between {
  align-items: center;
  justify-content: space-between;
}

.block-title {
  margin: 0;
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.status-text {
  margin-left: auto;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.alert {
  margin-top: var(--xf-gap-xs);
  padding: var(--xf-gap-xs) var(--xf-gap-sm);
  border-radius: var(--xf-radius-sm);
  font-size: var(--xf-font-sm);
  line-height: 1.7;

  &--error {
    background: var(--xf-danger-tint);
    color: var(--xf-danger);
  }

  &--success {
    background: var(--xf-primary-tint);
    color: var(--xf-primary-ink);
  }
}

.tip {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap-md);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--xf-gap);
  }
}

.stat-card {
  padding: var(--xf-gap-md);
}

.stat-card__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.stat-card__value {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-2xs);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;

  span {
    margin-left: var(--xf-gap-2xs);
    font-size: var(--xf-font-sm);
    font-weight: 400;
    color: var(--xf-text-2);
  }
}

.stat-card__foot {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}
</style> inline-prompt 