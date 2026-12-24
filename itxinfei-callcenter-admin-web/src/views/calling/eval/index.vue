<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import type { Dayjs } from 'dayjs'
import dayjs from 'dayjs'
import { Refresh, Search } from '@element-plus/icons-vue'
import {
  EVAL_SCORE_BAND_OPTIONS,
  getEvalSetting,
  getEvalSummary,
  pageEvalRecords,
  saveEvalSetting,
  type EvalRecord,
  type EvalSummary
} from '@/apis/evaluation'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()
/** 1200 以下先收「模式/原始键」，保证号码与分值不被挤出视口 */
const { isMobile: isNarrowTable } = useViewport(1200)

/* 评价设置：改模式、提示音、超时、重播次数，下一通电话就生效，不用重启 */
const form = reactive({
  mode: 1 as number,
  promptFile: '',
  keyTimeoutSeconds: 5,
  repeatTimes: 1,
  allowComment: false,
  autoTicketOnLow: 0,
  enabled: true
})
const loading = ref(false)
const saving = ref(false)
const summary = ref<EvalSummary | null>(null)

async function load() {
  loading.value = true
  try {
    const [settingRes, statRes] = await Promise.all([getEvalSetting(), getEvalSummary()])
    const setting = settingRes.data
    if (setting) {
      form.mode = setting.mode ?? 1
      form.promptFile = setting.promptFile ?? ''
      form.keyTimeoutSeconds = setting.keyTimeoutSeconds ?? 5
      form.repeatTimes = setting.repeatTimes ?? 1
      form.allowComment = !!setting.allowComment
      form.autoTicketOnLow = setting.autoTicketOnLow ?? 0
      form.enabled = setting.enabled !== false
    }
    summary.value = statRes.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await saveEvalSetting({ ...form })
    message.success('已保存，下一通电话生效')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    saving.value = false
  }
}

/* ---------------- 评价明细 ---------------- */
const detailLoading = ref(false)
/** 接口失败不当作「还没有评价记录」 */
const detailError = ref('')
const records = ref<EvalRecord[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  phone: '',
  extension: '',
  /** 分值段：undefined 全部 / 0 未评价 / 2 低分 / 3 中分 / 5 高分 */
  band: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})


const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(
  () => Boolean(query.phone.trim()) || Boolean(query.extension.trim())
    || query.band !== undefined || Boolean(dateRange.value)
)

const emptyDescription = computed(() => {
  if (detailError.value) return '评价明细暂时取不到，稍后重试'
  if (hasFilter.value) return '这些条件下没有评价记录，换个条件再试'
  return '还没有评价记录，客户按键打分后会逐条落在这里'
})

function formatTime(value?: string | number) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : String(value)
}

function modeLabel(mode?: number) {
  if (mode === 2) return '两键制'
  if (mode === 1) return '五分制'
  return '—'
}

/** 分值配色：4-5 满意、3 中性、1-2 需跟进；未评价不给颜色 */
function scoreColor(score?: number | null) {
  if (score === undefined || score === null) return 'default'
  if (score >= 4) return 'green'
  if (score === 3) return 'orange'
  return 'red'
}

function scoreText(record: EvalRecord) {
  if (!record.evaluated || record.score === undefined || record.score === null) return '未评价'
  return `${record.score} 分`
}

/** 分值段 → 后端 scoreMin/scoreMax；「未评价」走 evaluated=false */
function buildScoreParams(band?: number) {
  if (band === 2) return { scoreMin: 1, scoreMax: 2, evaluated: undefined }
  if (band === 3) return { scoreMin: 3, scoreMax: 3, evaluated: undefined }
  if (band === 5) return { scoreMin: 4, scoreMax: 5, evaluated: undefined }
  if (band === 0) return { scoreMin: undefined, scoreMax: undefined, evaluated: false }
  return { scoreMin: undefined, scoreMax: undefined, evaluated: undefined }
}

async function fetchRecords() {
  detailLoading.value = true
  detailError.value = ''
  try {
    const score = buildScoreParams(query.band)
    const res = await pageEvalRecords({
      phone: query.phone.trim() || undefined,
      extension: query.extension.trim() || undefined,
      beginTime: dateRange.value?.[0] ?? '',
      endTime: dateRange.value?.[1] ?? '',
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      ...score
    })
    records.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    records.value = []
    total.value = 0
    detailError.value = getErrorMessage(e)
  } finally {
    detailLoading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchRecords()
}

function resetQuery() {
  query.phone = ''
  query.extension = ''
  query.band = undefined
  dateRange.value = null
  query.pageNum = 1
  fetchRecords()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchRecords()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchRecords()
}

onMounted(() => {
  load()
  fetchRecords()
})
</script>

<template>
  <!-- 首屏才整页转圈；已有数据时刷新直接替换，不压暗页面 -->
  <div class="xf-spin-box"  v-loading="loading && !summary">
    <div class="xf-page eval-page">
      <div class="xf-card">
        <div class="eval-card__title">本月评价概览</div>
        <div class="stat-row">
          <div class="stat-item">
            <span class="stat-value">{{ summary?.joinRate ?? 0 }}%</span>
            <span class="stat-label">参评率</span>
          </div>
          <div class="stat-item">
            <span class="stat-value">{{ summary?.satisfyRate ?? 0 }}%</span>
            <span class="stat-label">满意率（4-5 分）</span>
          </div>
          <div class="stat-item">
            <span class="stat-value">{{ summary?.avgScore ?? 0 }}</span>
            <span class="stat-label">均分（1-5）</span>
          </div>
          <div class="stat-item">
            <span class="stat-value">{{ summary?.evaluated ?? 0 }}/{{ summary?.total ?? 0 }}</span>
            <span class="stat-label">已评价 / 有效记录</span>
          </div>
        </div>
      </div>

      <!-- 评价明细：汇总只看趋势，哪一通、谁打的、几分在这里逐条追 -->
      <div class="xf-card">
        <div class="eval-card__title">评价明细</div>

        <div class="toolbar">
          <div class="xf-field">
            <span class="xf-field__label">客户号码</span>
            <el-input v-model="query.phone" class="xf-w-150" clearable placeholder="模糊匹配"
                     @keyup.enter="search" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">坐席/分机</span>
            <el-input v-model="query.extension" class="xf-w-130" clearable placeholder="模糊匹配"
                     @keyup.enter="search" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">分值段</span>
            <el-select v-model="query.band" class="xf-w-150" clearable placeholder="全部">
              <el-option v-for="opt in EVAL_SCORE_BAND_OPTIONS" :key="String(opt.value)"
                               :value="opt.value">
                {{ opt.label }}
              </el-option>
            </el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">评价日期</span>
            <el-date-picker type="daterange" v-model="dateRange" class="xf-w-260" value-format="YYYY-MM-DD" />
          </div>
          <div class="toolbar__actions">
            <el-button type="primary" @click="search">
              <Search />
              查询
            </el-button>
            <el-button @click="resetQuery">
              <Refresh />
              重置
            </el-button>
          </div>
        </div>

        <div class="xf-spin-box"  v-loading="detailLoading">
          <EmptyState v-if="detailError && !detailLoading" compact :description="emptyDescription">
            <template #action>
              <el-button type="link" @click="fetchRecords">重新加载</el-button>
            </template>
          </EmptyState>
          <EmptyState
 v-else-if="!records.length && !detailLoading"
 compact
            :description="emptyDescription"
          />

          <el-table v-else-if="!isMobile" :data="records" v-loading="detailLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" label="评价时间" width="130">
        <template #default="{ row }">
        {{ formatTime((row as EvalRecord).createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="phone" label="客户号码" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="extension" label="分机" width="70" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="分值" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(scoreColor((row as EvalRecord).score))">
        {{ scoreText(row as EvalRecord) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="comment" label="备注" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else label="评价时间" width="160">
        <template #default="{ row }">
        {{ formatTime((row as EvalRecord).createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="phone" label="客户号码" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="extension" label="分机" width="100" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="模式" width="90">
        <template #default="{ row }">
        {{ modeLabel((row as EvalRecord).mode) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="分值" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(scoreColor((row as EvalRecord).score))">
        {{ scoreText(row as EvalRecord) }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="rawKey" label="原始键" width="80">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="comment" label="备注" show-overflow-tooltip>
        </el-table-column>
        <template #empty>
        <EmptyState compact :description="emptyDescription" />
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
            <MobileCardList :items="records" :empty-description="emptyDescription">
              <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div class="xf-mcard__title">{{ item.phone || '未知号码' }}</div>
                  <div class="xf-mcard__sub">{{ formatTime(item.createTime) }}</div>
                </div>
                <div class="xf-mcard__rows">
                  <div class="xf-mcard__row">
                    <span>分值</span>
                    <b>
                      <el-tag :type="xfTagType(scoreColor(item.score))">{{ scoreText(item) }}</el-tag>
                    </b>
                  </div>
                  <div class="xf-mcard__row"><span>模式</span><b>{{ modeLabel(item.mode) }}</b></div>
                  <div class="xf-mcard__row">
                    <span>坐席/分机</span><b>{{ item.extension || '—' }}</b>
                  </div>
                  <div class="xf-mcard__row">
                    <span>备注</span>
                    <b class="sm-text">{{ item.comment || '—' }}</b>
                  </div>
                </div>
              </template>
            </MobileCardList>
            <MobilePager :page-num="query.pageNum" :page-size="query.pageSize" :total="total"
                         @change="handleMobilePage" />
          </template>
        </div></div>

      <div class="xf-card">
        <div class="eval-card__title">评价方式</div>
        <el-form label-position="top">
          <el-form-item label="模式">
            <el-radio-group v-model="form.mode" type="button">
              <el-radio-button :value="1">五分制（按 1-5）</el-radio-button>
              <el-radio-button :value="2">两键制（1 满意 / 2 不满意）</el-radio-button>
              <el-radio-button :value="3">关闭评价</el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-form-item>
            <template #label>
              <span>提示音文件</span>
            </template>
            <el-input
 v-model="form.promptFile"
 placeholder="例如 /data/voice/survey5，填到 Asterisk 所在机器的实际文件，不带 .wav 后缀"
 clearable
            />
            <div class="form-hint">
              提示音是客户听到的那句话（"请为本次服务打分，1 到 5 分"）。留空则不播报、也不收键——
              没有提示音时客户不会按键，收上来的只是噪声。
            </div>
          </el-form-item>

          <div class="form-row">
            <el-form-item label="等按键秒数">
              <el-input-number v-model="form.keyTimeoutSeconds" :min="2" :max="30" />
            </el-form-item>
            <el-form-item label="未按键重播次数">
              <el-input-number v-model="form.repeatTimes" :min="0" :max="3" />
            </el-form-item>
          </div>

          <el-form-item label="再收一段语音留言">
            <el-switch v-model="form.allowComment" />
            <span class="form-hint inline">开启后客户可按 # 留言，用于追问不满意的原因</span>
          </el-form-item>

          <el-form-item label="低分自动建单">
            <el-switch
              :model-value="form.autoTicketOnLow === 1"
              @change="(checked: boolean) => (form.autoTicketOnLow = checked ? 1 : 0)"
            />
            <div class="form-hint">2 分及以下（两键制的"不满意"）自动生成一张高优先级工单，默认关闭</div>
          </el-form-item>
          <el-form-item label="是否启用">
            <el-switch v-model="form.enabled" />
          </el-form-item>

          <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
.eval-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.eval-card__title {
  margin-bottom: var(--xf-gap-md);
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.stat-item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
}

.stat-value {
  font-size: var(--xf-font-xl);
  font-weight: 600;
  color: var(--xf-text-1);
}

.stat-label {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.form-row {
  display: flex;
  gap: var(--xf-gap-lg);
}

.form-hint {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
  color: var(--xf-text-3);
}

.form-hint.inline {
  margin-top: 0;
  margin-left: var(--xf-gap-xs);
}

.sm-text {
  font-weight: normal;
  color: var(--xf-text-2);
  white-space: pre-wrap;
  word-break: break-all;
  text-align: right;
}

@media (max-width: 768px) {
  .stat-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .form-row {
    flex-direction: column;
    gap: 0;
  }
}
</style>
