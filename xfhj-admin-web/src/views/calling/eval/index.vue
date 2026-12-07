<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { getEvalSetting, getEvalSummary, saveEvalSetting, type EvalSummary } from '@/apis/evaluation'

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
    message.error(e instanceof Error ? e.message : '读取评价设置失败')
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
    message.error(e instanceof Error ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <!-- 首屏才整页转圈；已有数据时刷新直接替换，不压暗页面 -->
  <a-spin :spinning="loading && !summary">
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

      <div class="xf-card">
        <div class="eval-card__title">评价方式</div>
        <a-form layout="vertical">
          <a-form-item label="模式">
            <a-radio-group v-model:value="form.mode" button-style="solid">
              <a-radio-button :value="1">五分制（按 1-5）</a-radio-button>
              <a-radio-button :value="2">两键制（1 满意 / 2 不满意）</a-radio-button>
              <a-radio-button :value="3">关闭评价</a-radio-button>
            </a-radio-group>
          </a-form-item>

          <a-form-item>
            <template #label>
              <span>提示音文件</span>
            </template>
            <a-input
              v-model:value="form.promptFile"
              placeholder="例如 /data/voice/survey5，填到 Asterisk 所在机器的实际文件，不带 .wav 后缀"
              allow-clear
            />
            <div class="form-hint">
              提示音是客户听到的那句话（"请为本次服务打分，1 到 5 分"）。留空则不播报、也不收键——
              没有提示音时客户不会按键，收上来的只是噪声。
            </div>
          </a-form-item>

          <div class="form-row">
            <a-form-item label="等按键秒数">
              <a-input-number v-model:value="form.keyTimeoutSeconds" :min="2" :max="30" />
            </a-form-item>
            <a-form-item label="未按键重播次数">
              <a-input-number v-model:value="form.repeatTimes" :min="0" :max="3" />
            </a-form-item>
          </div>

          <a-form-item label="再收一段语音留言">
            <a-switch v-model:checked="form.allowComment" />
            <span class="form-hint inline">开启后客户可按 # 留言，用于追问不满意的原因</span>
          </a-form-item>

          <a-form-item label="低分自动建单">
            <a-switch
              :checked="form.autoTicketOnLow === 1"
              @change="(checked: boolean) => (form.autoTicketOnLow = checked ? 1 : 0)"
            />
            <div class="form-hint">2 分及以下（两键制的"不满意"）自动生成一张高优先级工单，默认关闭</div>
          </a-form-item>
          <a-form-item label="是否启用">
            <a-switch v-model:checked="form.enabled" />
          </a-form-item>

          <a-button type="primary" :loading="saving" @click="save">保存</a-button>
        </a-form>
      </div>
    </div>
  </a-spin>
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
