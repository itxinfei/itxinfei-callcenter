<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  DEFAULT_QUALITY_RULES,
  QUALITY_TEXT_SOURCE_OPTIONS,
  cloneQualityRules,
  getQualitySetting,
  parseQualityRules,
  rulesMaxTotal,
  saveQualitySetting,
  stringifyQualityRules,
  type QualityRules,
  type QualitySetting
} from '@/apis/quality'
import { listModelOptions, type ModelOption } from '@/apis/model'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{
  'update:open': [value: boolean]
  /** 保存成功：把生效后的规则交给父页，人工打分表单跟着更新 */
  saved: [rules: QualityRules]
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const loading = ref(false)
const saving = ref(false)
const modelOptions = ref<ModelOption[]>([])
const form = reactive<QualitySetting>({
  enabled: 0,
  modelId: null,
  source: 'TEXT',
  inspector: 'AI质检',
  prompt: '',
  minSeconds: 10,
  autoSampleEnabled: 0,
  autoSampleRatio: 10
})
/** 设置弹窗里正在编辑的规则副本，点保存才生效，避免改到一半页面上已经变了 */
const rules = ref<QualityRules>(cloneQualityRules(DEFAULT_QUALITY_RULES))

watch(
  () => props.open,
  async (value) => {
    if (!value) return
    loading.value = true
    try {
      const [settingRes, modelRes] = await Promise.all([
        getQualitySetting(),
        listModelOptions().catch(() => null)
      ])
      modelOptions.value = modelRes?.data ?? []
      const setting = settingRes.data
      if (setting) {
        form.enabled = Number(setting.enabled ?? 0)
        form.modelId = setting.modelId ?? null
        form.source = setting.source || 'TEXT'
        form.inspector = setting.inspector || 'AI质检'
        form.prompt = setting.prompt || ''
        form.minSeconds = Number(setting.minSeconds ?? 10)
        form.autoSampleEnabled = Number(setting.autoSampleEnabled ?? 0)
        form.autoSampleRatio = Number(setting.autoSampleRatio ?? 10)
        rules.value = parseQualityRules(setting.rules)
      }
    } catch (e) {
      message.error(getErrorMessage(e))
    } finally {
      loading.value = false
    }
  },
  { immediate: true }
)

function toggleEnabled(checked: boolean) {
  form.enabled = checked ? 1 : 0
}

function toggleAutoSample(checked: boolean) {
  form.autoSampleEnabled = checked ? 1 : 0
}

async function submitSetting() {
  if (Number(form.enabled) === 1 && !form.modelId) {
    message.warning('开启自动质检前先选一个质检模型')
    return
  }
  if (Number(form.autoSampleEnabled) === 1) {
    const ratio = Number(form.autoSampleRatio)
    if (!Number.isInteger(ratio) || ratio < 1 || ratio > 100) {
      message.warning('自动抽检比例需为 1-100 的整数')
      return
    }
  }
  for (const dim of rules.value.dimensions) {
    if (!String(dim.name || '').trim()) {
      message.warning('每个评分维度都要填名称')
      return
    }
  }
  if (rules.value.excellent <= rules.value.pass) {
    message.warning('优秀线必须高于合格线')
    return
  }
  saving.value = true
  try {
    await saveQualitySetting({ ...form, rules: stringifyQualityRules(rules.value) })
    emit('saved', cloneQualityRules(rules.value))
    message.success('质检设置已保存')
    visible.value = false
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    saving.value = false
  }
}
</script>

<template>
<el-dialog
 v-model="visible"
 title="质检设置"
 width="720px"


>
  <div class="xf-spin-box"  v-loading="loading">
    <el-form label-position="top">
      <el-form-item label="挂断后自动质检">
        <el-switch
          :model-value="Number(form.enabled) === 1"
 active-text="开启"
 inactive-text="关闭"
          @change="toggleEnabled"
        inline-prompt />
        <div class="setting-hint">开启后每通电话挂断即按下面的模型打分；已有记录不重复打。</div>
      </el-form-item>
      <el-form-item label="质检模型">
        <el-select
 v-model="form.modelId"
 clearable
 filterable
 placeholder="选择用于质检的文本大模型"

        >
<el-option v-for="(opt, optIdx) in modelOptions.map((item) => ({ label: item.name, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <div class="setting-hint">这里选的是「读对话、写评语」的文本模型，和接电话用的语音模型分开配。</div>
      </el-form-item>
      <el-form-item label="文本来源">
        <el-select v-model="form.source"  >
<el-option v-for="(opt, optIdx) in QUALITY_TEXT_SOURCE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <div class="setting-hint">AI 通话自带逐句对话文本，用 TEXT 即可；人工坐席才需要录音转写。</div>
      </el-form-item>
      <el-form-item label="质检人署名">
        <el-input v-model="form.inspector" :maxlength="64" placeholder="默认 AI质检" />
      </el-form-item>
      <el-form-item label="最短通话时长（秒）">
        <el-input-number v-model="form.minSeconds" :min="0" :max="3600" class="xf-w-130" />
        <div class="setting-hint">低于这个秒数不自动质检，避免接通即挂断的无效通话刷分。</div>
      </el-form-item>
      <el-form-item label="每日自动抽检">
        <el-switch
          :model-value="Number(form.autoSampleEnabled) === 1"
 active-text="开启"
 inactive-text="关闭"
          @change="toggleAutoSample"
        />
        <div class="setting-hint">开启后每天凌晨按下面的比例抽昨天的通话自动质检；同一天不会重复抽，不开不影响手动抽检。</div>
      </el-form-item>
      <el-form-item v-if="Number(form.autoSampleEnabled) === 1" label="自动抽检比例（%）">
        <el-input-number v-model="form.autoSampleRatio" :min="1" :max="100" :precision="0" class="xf-w-130" />
        <div class="setting-hint">从昨天已接通且未质检的通话里随机抽取的比例。</div>
      </el-form-item>
      <el-form-item label="评分规则">
        <div class="setting-hint">五个维度顺序固定，名字、含义、满分都可以改；AI 提示词按这里自动拼，不用改代码。</div>
        <div class="rule-list">
          <div v-for="dim in rules.dimensions" :key="dim.key" class="rule-row">
            <el-input v-model="dim.name" :maxlength="12" class="rule-row__name" placeholder="维度名称" />
            <el-input v-model="dim.hint" :maxlength="60" class="rule-row__hint" placeholder="评分含义，写进 AI 提示词" />
            <span class="rule-row__unit">满分</span>
            <el-input-number v-model="dim.max" :min="1" :max="100" :precision="0" class="rule-row__max" />
          </div>
        </div>
        <div class="rule-level">
          <el-input-number v-model="rules.excellent" :min="0" :max="100" :precision="0" class="xf-w-100" />
          <span class="rule-level__label">分以上优秀</span>
          <el-input-number v-model="rules.pass" :min="0" :max="100" :precision="0" class="xf-w-100" />
          <span class="rule-level__label">分以上合格，其余待改进</span>
        </div>
        <div class="setting-hint">
          等级按百分制判：总分 ÷ 维度满分之和（当前 {{ rulesMaxTotal(rules) }}）× 100，达到优秀线记优秀、达到合格线记合格，都不到记待改进。
        </div>
      </el-form-item>
      <el-form-item label="评分要求">
        <el-input type="textarea"
 v-model="form.prompt"
          :rows="5"
          :maxlength="2000"
 placeholder="留空就按上面的评分规则自动拼提示词；只有想自己写一段完整提示词时才填"
        />
        <div class="setting-hint">填了这段就直接整段发给模型，上面的维度名称/满分只用于校验和判级，不再拼进提示词。</div>
      </el-form-item>
    </el-form>
  </div>
<template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitSetting">保存</el-button>
    </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './quality-overlay.less';

/* 评分规则编辑：名称 + 含义 + 满分三列，窄屏堆成单列 */
.rule-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);
}

.rule-row {
  display: grid;
  grid-template-columns: minmax(0, 108px) minmax(0, 1fr) auto minmax(0, 76px);
  gap: var(--xf-gap-xs);
  align-items: center;
}

.rule-row__unit {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.rule-level {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--xf-gap-xs) var(--xf-gap-md);
  margin-top: var(--xf-gap);
}

.rule-level__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

@media (max-width: 900px) {
  .rule-row {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
