<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  getLineProviderCatalog,
  getLineProviderStatus,
  listLineNumbers,
  reserveLineNumber,
  releaseLineNumber,
  queryLineUsage,
  type LineProviderCatalog,
  type LineProviderDescriptor,
  type LineProviderStatus,
  type LineNumberInfo,
  type LineUsageResult
} from '@/apis/lineProvider'
import { getErrorMessage } from '@/utils/error'
import ProviderToolbarCard from './components/ProviderToolbarCard.vue'
import ProviderCatalogCard from './components/ProviderCatalogCard.vue'
import LineNumberCard from './components/LineNumberCard.vue'
import UsageSummaryCard from './components/UsageSummaryCard.vue'
import LineTestDialog from './components/LineTestDialog.vue'
import ProvisionDialog from './components/ProvisionDialog.vue'
import NumberActionDialog from './components/NumberActionDialog.vue'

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

/* ---- 弹层开关：状态仍在父页，打开前调用子组件暴露的 reset 保持原复位顺序 ---- */
const testVisible = ref(false)
const provisionVisible = ref(false)
const numberVisible = ref(false)
const provisionMode = ref<'create' | 'remove'>('create')
const numberMode = ref<'reserve' | 'release'>('reserve')

const testDialogRef = ref<InstanceType<typeof LineTestDialog> | null>(null)
const provisionDialogRef = ref<InstanceType<typeof ProvisionDialog> | null>(null)
const numberDialogRef = ref<InstanceType<typeof NumberActionDialog> | null>(null)

function openTest() {
  testDialogRef.value?.reset()
  testVisible.value = true
}

function openProvision(mode: 'create' | 'remove') {
  provisionMode.value = mode
  provisionDialogRef.value?.reset()
  provisionVisible.value = true
}

function openNumber(mode: 'reserve' | 'release', record?: LineNumberInfo) {
  numberMode.value = mode
  numberDialogRef.value?.reset(record)
  numberVisible.value = true
}

function confirmNumberAction(record: LineNumberInfo, mode: 'reserve' | 'release') {
  confirmAction({
    title: mode === 'reserve' ? '预留号码' : '释放号码',
    okText: mode === 'reserve' ? '预留' : '释放',
    content:
      mode === 'reserve'
        ? `确认预留「${record.number}」？真实预留会产生运营商侧费用。`
        : record.status?.toUpperCase() === 'IN_USE'
          ? `号码「${record.number}」当前使用中，释放前需先解除本地 DID、路由与外呼任务引用。确认继续？`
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

async function submitUsage(silent = false) {
  usageLoading.value = true
  try {
    const res = await queryLineUsage({
      provider: activeProvider.value || undefined,
      dryRun: true
    })
    usage.value = res.data ?? null
  } catch (e) {
    // 进页面自动取一次时静默：拿不到就让卡片停在空态给「查询用量」，不弹错
    if (!silent) message.error(getErrorMessage(e))
  } finally {
    usageLoading.value = false
  }
}

onMounted(async () => {
  await fetchAll()
  // 页面自带一次干跑查询，省掉用户点一下才知道这卡是干什么的；失败不打扰
  if (!loadError.value) await submitUsage(true)
})
</script>

<template>
  <div class="xf-page">
    <p class="page-desc">
      选供应商后可以测连通性、开通或回收号码、看用量；当前是测试模式，开通/回收只干跑，不会写入运营商数据。
    </p>
    <ProviderToolbarCard
      v-model="activeProvider"
      :provider-options="providerOptions"
      :loading="loading"
      :status="status"
      :load-error="loadError"
      @change="switchProvider"
      @refresh="fetchAll"
      @test="openTest"
      @provision="openProvision"
    />

    <ProviderCatalogCard
      :providers="providers"
      :loading="loading"
      :catalog="catalog"
      @test="openTest"
      @provision="openProvision"
    />

    <LineNumberCard
      :numbers="numbers"
      :loading="loading"
      @reserve="openNumber('reserve')"
      @confirm="confirmNumberAction"
    />

    <UsageSummaryCard :usage="usage" :loading="usageLoading" @query="submitUsage" />

    <!-- 线路测试 -->
    <LineTestDialog
      ref="testDialogRef"
      :open="testVisible"
      :provider="activeProvider"
      @update:open="testVisible = $event"
    />

    <!-- 开通 / 回收 -->
    <ProvisionDialog
      ref="provisionDialogRef"
      :open="provisionVisible"
      :provision-mode="provisionMode"
      :provider="activeProvider"
      @update:open="provisionVisible = $event"
    />

    <!-- 号码预留 / 释放 -->
    <NumberActionDialog
      ref="numberDialogRef"
      :open="numberVisible"
      :number-mode="numberMode"
      :provider="activeProvider"
      @update:open="numberVisible = $event"
      @submitted="fetchNumbers"
    />
  </div>
</template>

<style scoped lang="less">
/* 一句话交代这页干什么、当前处于什么模式，省得用户靠三张卡片自己拼语境 */
.page-desc {
  margin: 0;
  font-size: var(--xf-font-sm);
  line-height: 1.7;
  color: var(--xf-text-2);
}
</style>
