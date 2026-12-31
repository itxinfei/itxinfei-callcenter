<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { checkInSeat } from '@/apis/seatWorkbench'
import { listTrunks, type CallTrunk } from '@/apis/trunk'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'

/**
 * 签入时选外呼线路。
 *
 * 后端签入接口本来就带 lineId（决定这通外呼走哪条中继），但后台之前没有入口，
 * 只能走系统兜底线路。这里补上：不选就是兜底，选了就把该线路记到坐席在线表上。
 * 线路值用后端派生的 endpoint（trunk_xxx）——签入时校验的是 Asterisk 端点，不是中继数字 ID。
 */
const props = defineProps<{
  open: boolean
  seat: { id?: Id; seatNo?: string; name?: string; extension?: string } | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'checked-in', payload: { id: Id; lineName: string }): void
}>()

const loading = ref(false)
const submitting = ref(false)
const trunks = ref<CallTrunk[]>([])
const lineId = ref('')

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

/** 只有能呼出的线路才有意义：用途 2 呼出、3 双向，且未停用 */
const callableTrunks = computed(() =>
  trunks.value.filter((trunk) => {
    const type = Number(trunk.trunkType)
    return trunk.enabled !== false && Number.isFinite(type) && type !== 1 && !!trunk.endpoint
  })
)

const lineLabel = computed(() => {
  const hit = callableTrunks.value.find((trunk) => trunk.endpoint === lineId.value)
  return hit ? `${hit.name}（${hit.lineNumber || hit.host}）` : '系统兜底线路'
})

async function loadTrunks() {
  loading.value = true
  try {
    const res = await listTrunks()
    trunks.value = res.data ?? []
  } catch (e) {
    message.error(getErrorMessage(e))
    trunks.value = []
  } finally {
    loading.value = false
  }
}

watch(
  () => props.open,
  (open) => {
    if (!open) return
    lineId.value = ''
    void loadTrunks()
  }
)

async function submit() {
  const seat = props.seat
  const seatId = seat?.id
  if (!seat || !seatId) return
  submitting.value = true
  try {
    await checkInSeat(seatId, lineId.value || undefined)
    message.success(`坐席 ${seat.seatNo ?? ''} 已签入，呼出线路：${lineLabel.value}`)
    emit('update:open', false)
    emit('checked-in', { id: seatId, lineName: lineLabel.value })
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" width="480px" title="签入并选择外呼线路">
    <p class="tip">坐席：{{ seat?.seatNo }} {{ seat?.name }}（分机 {{ seat?.extension }}）</p>
    <p class="tip">选了线路，这通外呼就走这条中继；不选就走系统兜底线路。已签入的坐席要换线路，需先签出再签入。</p>
    <el-form v-loading="loading" label-position="top">
      <el-form-item label="外呼线路">
        <el-select v-model="lineId" placeholder="系统兜底线路" clearable class="line-select">
          <el-option label="系统兜底线路（不指定）" value="" />
          <el-option
            v-for="trunk in callableTrunks"
            :key="trunk.endpoint"
            :label="`${trunk.name}（${trunk.lineNumber || trunk.host}）`"
            :value="trunk.endpoint as string"
          />
        </el-select>
      </el-form-item>
    </el-form>
    <p v-if="!loading && callableTrunks.length === 0" class="tip warn">
      还没有可呼出的线路，先去「线路中继」建一条用途为呼出或双向、并启用的中继。
    </p>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">签入</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';

.line-select {
  width: 100%;
}

.tip.warn {
  color: var(--el-color-warning);
}
</style>
