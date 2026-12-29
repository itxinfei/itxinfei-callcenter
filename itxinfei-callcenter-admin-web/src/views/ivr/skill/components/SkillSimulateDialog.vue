<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  simulateAgentSkill,
  type SkillRow,
  type SkillSimulateResult
} from '@/apis/agentSkill'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  simTarget: SkillRow | null
  isMobile: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const simLoading = ref(false)
const simResult = ref<SkillSimulateResult | null>(null)
const simForm = reactive({
  userText: '',
  botText: '',
  turnSeq: 1,
  durationMinutes: 0,
  varsText: ''
})

const VAR_SAMPLE = '{"level": 1, "member": true}'

const simVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value),
})

watch(
  () => props.open,
  (open) => {
    if (!open) return
    simResult.value = null
    simForm.userText = ''
    simForm.botText = ''
    simForm.turnSeq = 1
    simForm.durationMinutes = 0
    simForm.varsText = ''
  }
)

async function submitSimulate() {
  if (!props.simTarget) return
  let variables: Record<string, unknown> | undefined
  if (simForm.varsText.trim()) {
    try {
      const parsed = JSON.parse(simForm.varsText)
      if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
        message.warning('会话变量需是 JSON 对象，例如 {"level": 1}')
        return
      }
      variables = parsed as Record<string, unknown>
    } catch {
      message.warning('会话变量不是合法 JSON，请检查格式')
      return
    }
  }
  simLoading.value = true
  try {
    const res = await simulateAgentSkill(props.simTarget.id, {
      userText: simForm.userText.trim() || undefined,
      botText: simForm.botText.trim() || undefined,
      turnSeq: simForm.turnSeq,
      durationMinutes: simForm.durationMinutes,
      variables
    })
    simResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    simLoading.value = false
  }
}
</script>

<template>
    <el-dialog
 v-model="simVisible"
      :title="`技能试跑 · ${simTarget?.skillName ?? ''}`"
      
      :width="isMobile ? '100%' : 640"
      
      
      
    >
      <div class="section-tip">
        用样例会话数据评估触发条件，不执行动作、不发起呼叫。含「模型理解」规则的技能按未命中处理，最终以真实通话为准。
      </div>
      <el-form label-position="top">
        <el-form-item label="模拟用户说的话">
          <el-input type="textarea" v-model="simForm.userText" :rows="3" placeholder="如 我要退订这个套餐" />
        </el-form-item>
        <el-form-item label="模拟 AI 上一轮回复（关键词识别 AI 时用）">
          <el-input type="textarea" v-model="simForm.botText" :rows="2" placeholder="留空表示当前轮没有 AI 文本" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="当前轮次">
              <el-input-number class="xf-w-full" v-model="simForm.turnSeq" :min="1" :max="999" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="已通话分钟数">
              <el-input-number class="xf-w-full" v-model="simForm.durationMinutes" :min="0" :max="1440" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="会话变量（JSON 对象，可选）">
          <el-input type="textarea" v-model="simForm.varsText" :rows="3" :placeholder="VAR_SAMPLE" />
        </el-form-item>
      </el-form>

      <el-alert
 v-if="simResult"
        :type="simResult.matched ? 'success' : 'warning'"
 show-icon
 :title="simResult.matched ? '条件命中：真实通话到这一步会执行该技能动作' : '条件未命中：真实通话到这一步不会触发'"
      >
        <template>
          <div class="sim-desc">
            <div v-if="simResult.ruleSummary.length">
              <b>规则：</b>
              <div v-for="(line, index) in simResult.ruleSummary" :key="index">· {{ line }}</div>
            </div>
            <div v-else>该技能没有配置触发条件。</div>
            <div v-if="simResult.note" class="sim-note">{{ simResult.note }}</div>
          </div>
        </template>
      </el-alert>
    <template #footer>
          <el-button @click="simVisible = false">关闭</el-button>
          <el-button type="primary" :loading="simLoading" @click="submitSimulate">开始试跑</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './skill-shared.less';

.sim-desc {
  font-size: var(--xf-font-xs);
  line-height: 20px;
}

.sim-note {
  margin-top: var(--xf-gap-xs);
  color: var(--xf-warn);
}
</style>
