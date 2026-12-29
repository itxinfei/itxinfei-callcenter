<script setup lang="ts">
import { computed } from 'vue'
import {
  amdLabel,
  amdTag,
  type CdrDetail,
  type CdrRecording,
  type CdrTranscript,
  type CdrTurn
} from '@/apis/cdr'
import { xfTagType } from '@/consts/status'
import EmptyState from '@/components/EmptyState.vue'
import {
  callDuration,
  formatCost,
  formatSeconds,
  formatTime,
  hangupColor,
  hangupLabel,
  messageTypeLabel,
  outTypeLabel,
  protocolLabel,
  stateLabel,
  transcriptStatusColor,
  transcriptStatusLabel,
  typeLabel
} from './cdr-format'

const props = defineProps<{
  /** v-model:open —— 抽屉开关由父页 detailVisible 控制 */
  open: boolean
  detail: CdrDetail | null
  detailLoading: boolean
  recording?: CdrRecording | null
  turns: CdrTurn[]
  turnsLoading: boolean
  turnsError: boolean
  transcripts: CdrTranscript[]
  transcriptLoading: boolean
  transcriptError: boolean
  transcriptRetrying: boolean
  /** 已展开的转写段落 id，父页持有，避免抽屉重开后全部折叠 */
  expanded: Set<string>
  isMobile: boolean
  hasAiInsight: boolean
  hasTokens: boolean
  totalTokens: number
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  play: []
  'retry-turns': []
  'retry-transcripts': []
  'load-transcripts': [id: string]
  'toggle-transcript': [id: string]
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

function onPlay() {
  emit('play')
}

function onRetryTurns() {
  emit('retry-turns')
}

function onRetryTranscripts() {
  emit('retry-transcripts')
}

function onLoadTranscripts(id: string) {
  emit('load-transcripts', id)
}

function onToggleTranscript(id: string) {
  emit('toggle-transcript', id)
}
</script>

<template>
  <el-drawer
    v-model="visible"
    title="通话详情"
    :size="isMobile ? '100%' : 720"
    destroy-on-close
  >
    <div class="xf-spin-box" v-loading="detailLoading">
      <template v-if="detail">
        <el-descriptions border :column="isMobile ? 1 : 2" size="small">
          <el-descriptions-item label="通话时间">{{ formatTime(detail.callTime) }}</el-descriptions-item>
          <el-descriptions-item label="通话类型">
            {{ typeLabel(detail.type) }}
            <span v-if="detail.outType"> / {{ outTypeLabel(detail.outType) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="号码">{{ detail.phone || '—' }}</el-descriptions-item>
          <el-descriptions-item label="坐席/分机">{{ detail.extension || '—' }}</el-descriptions-item>
          <el-descriptions-item label="线路">{{ detail.channelLine || '—' }}</el-descriptions-item>
          <el-descriptions-item label="通话链路">{{ detail.linkedId || '—' }}</el-descriptions-item>
          <el-descriptions-item label="响铃时间">{{ formatTime(detail.ringTime) }}</el-descriptions-item>
          <el-descriptions-item label="接听时间">{{ formatTime(detail.answerTime) }}</el-descriptions-item>
          <el-descriptions-item label="挂断时间">{{ formatTime(detail.hangupTime) }}</el-descriptions-item>
          <el-descriptions-item label="通话时长">{{ callDuration(detail) }}</el-descriptions-item>
          <el-descriptions-item label="挂断状态">
            <el-tag :type="xfTagType(hangupColor(detail.hangupState))">{{ hangupLabel(detail.hangupState) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="应答方">
            <el-tag v-if="detail.amdStatus" :type="xfTagType(amdTag(detail.amdStatus)?.color || 'green')">
              {{ amdLabel(detail.amdStatus) }}
            </el-tag>
            <span v-else class="cdr-ai-hint">未检测（非 AMD 链路或未接通）</span>
          </el-descriptions-item>
          <el-descriptions-item label="挂断原因">{{ detail.hangupCause || '—' }}</el-descriptions-item>
          <el-descriptions-item label="主动挂断方">{{ detail.hangupUser || '—' }}</el-descriptions-item>
          <el-descriptions-item label="是否转人工">{{ detail.isTransfer ? '是' : '否' }}</el-descriptions-item>
          <el-descriptions-item label="录音标识" :span="2">
            <template v-if="recording?.fileId">
              <a v-if="recording.url" @click="onPlay">{{ recording.fileId }}（打开录音）</a>
              <span v-else>{{ recording.fileId }}</span>
            </template>
            <span v-else>无录音</span>
          </el-descriptions-item>
        </el-descriptions>

        <template v-if="hasAiInsight">
          <el-divider content-position="left">AI 通话</el-divider>
          <el-descriptions border :column="isMobile ? 1 : 2" size="small">
            <el-descriptions-item label="智能体">{{ detail.agentName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="模型">{{ detail.modelName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="接入协议">{{ protocolLabel(detail.modelProtocol) }}</el-descriptions-item>
            <el-descriptions-item label="音色">{{ detail.voice || '—' }}</el-descriptions-item>
            <el-descriptions-item label="对话轮次">
              {{ detail.messageCount ?? 0 }} 条
              <span class="cdr-ai-hint">
                客户 {{ detail.userMessageCount ?? 0 }} / 机器人 {{ detail.botMessageCount ?? 0 }}
              </span>
            </el-descriptions-item>
            <el-descriptions-item label="当日用量">
              {{ detail.usageDate || '—' }} 已用 {{ formatSeconds(detail.usageSecondsToday) }}，累计 {{ detail.usageCallCountToday ?? 0 }} 通<template
                v-if="(detail.usageCostToday ?? 0) > 0"
              >，成本 {{ formatCost(detail.usageCostToday) }}</template>
            </el-descriptions-item>
            <el-descriptions-item label="Token">
              <template v-if="hasTokens">
                输入 {{ detail.promptTokens }} / 输出 {{ detail.completionTokens }}，合计 {{ totalTokens }}
              </template>
              <span v-else class="cdr-ai-hint">模型未上报用量</span>
            </el-descriptions-item>
            <el-descriptions-item label="Token 成本">
              <template v-if="hasTokens && (detail.tokenCost ?? 0) > 0">{{ formatCost(detail.tokenCost) }}</template>
              <span v-else class="cdr-ai-hint">{{ hasTokens ? '模型未配置单价' : '—' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="客户打断">{{ detail.interruptCount ?? 0 }} 次</el-descriptions-item>
            <el-descriptions-item label="话术重复">
              <template v-if="(detail.repeatCount ?? 0) > 0">
                <span class="cdr-ai-warn">{{ detail.repeatCount }} 次</span>
                <span class="cdr-ai-hint">模型在念稿循环，建议查提示词与模型能力</span>
              </template>
              <span v-else>0 次</span>
            </el-descriptions-item>
          </el-descriptions>
        </template>

        <template v-if="hasAiInsight">
          <el-divider content-position="left">实时轮次</el-divider>
          <div v-if="turnsLoading" class="xf-spin"></div>
          <EmptyState v-else-if="turnsError" compact description="轮次暂时取不到，稍后重试">
            <template #action>
              <el-button size="small" @click="onRetryTurns">重新加载</el-button>
            </template>
          </EmptyState>
          <div v-else-if="turns.length" class="turn-list">
            <div v-for="item in turns" :key="item.id" class="turn-item">
              <div class="turn-item__head">
                <span class="turn-item__seq">第 {{ item.seq ?? '—' }} 轮</span>
                <span class="turn-item__time">{{ formatTime(item.createTime) }}</span>
                <el-tag v-if="item.interrupted" :type="xfTagType('orange')">已打断</el-tag>
              </div>
              <div class="turn-item__line">
                <span class="turn-item__role">客户</span>
                <span class="turn-item__text">{{ item.userText || '—' }}</span>
              </div>
              <div class="turn-item__line">
                <span class="turn-item__role turn-item__role--bot">机器人</span>
                <span class="turn-item__text turn-item__text--bot">{{ item.botText || '（未应答）' }}</span>
              </div>
            </div>
          </div>
          <EmptyState v-else compact description="还没有实时轮次留档，AI 通话会逐轮记录客户与机器人的对话" />
        </template>

        <el-divider content-position="left">对话明细</el-divider>
        <div v-if="detail.messages?.length" class="message-list">
          <div
            v-for="item in detail.messages"
            :key="item.id"
            class="message-item"
            :class="{ 'message-item--agent': item.type === 1 }"
          >
            <div class="message-item__meta">
              <el-tag :type="xfTagType(item.type === 0 ? 'blue' : item.type === 2 ? 'orange' : 'green')">
                {{ messageTypeLabel(item.type) }}
              </el-tag>
              <span>{{ formatTime(item.createTime) }}</span>
            </div>
            <div class="message-item__text">{{ item.message || '（无文本）' }}</div>
          </div>
        </div>
        <EmptyState v-else compact description="无对话明细" />

        <el-divider content-position="left">转接链路</el-divider>
        <el-table v-if="detail.transfers?.length" :data="detail.transfers" row-key="id" size="small">
          <el-table-column label="时间">
            <template #default="{ row }">
              {{ formatTime(row.readyTime) }}
            </template>
          </el-table-column>
          <el-table-column prop="extension" label="分机">
            <template #default="{ row }">
              {{ row.extension || '—' }}
            </template>
          </el-table-column>
          <el-table-column prop="queue" label="队列">
            <template #default="{ row }">
              {{ row.queue || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="状态">
            <template #default="{ row }">
              {{ stateLabel(row.state) }}
            </template>
          </el-table-column>
          <el-table-column label="挂断状态">
            <template #default="{ row }">
              {{ hangupLabel(row.hangupState) }}
            </template>
          </el-table-column>
        </el-table>
        <EmptyState v-else compact description="无转接记录" />

        <template v-if="detail.fileId">
          <el-divider content-position="left">录音转写</el-divider>
          <div class="transcript-toolbar">
            <el-button size="small" :loading="transcriptRetrying" @click="onRetryTranscripts">重新转写</el-button>
            <span class="cdr-ai-hint">人工坐席通话由录音 ASR 生成全文；一段录音一条</span>
          </div>
          <div v-if="transcriptLoading" class="xf-spin"></div>
          <EmptyState v-else-if="transcriptError" compact description="转写暂时取不到，稍后重试">
            <template #action>
              <el-button size="small" @click="onLoadTranscripts(detail.id)">重新加载</el-button>
            </template>
          </EmptyState>
          <div v-else-if="transcripts.length" class="transcript-list">
            <div v-for="item in transcripts" :key="item.id" class="transcript-item">
              <div class="transcript-item__head">
                <el-tag :type="xfTagType(transcriptStatusColor(item.status))">{{ transcriptStatusLabel(item.status) }}</el-tag>
                <span class="transcript-item__meta">引擎 {{ item.engine || '—' }}</span>
                <span v-if="item.sentenceCount" class="transcript-item__meta">{{ item.sentenceCount }} 句</span>
                <span v-if="item.durationSeconds" class="transcript-item__meta">
                  {{ formatSeconds(item.durationSeconds) }}
                </span>
                <span class="cdr-ai-hint">更新于 {{ formatTime(item.updateTime) }}</span>
              </div>
              <div v-if="item.errorMsg" class="transcript-item__error">{{ item.errorMsg }}</div>
              <div
                class="transcript-item__text"
                :class="{ 'transcript-item__text--collapsed': !expanded.has(item.id) }"
              >
                {{ item.textContent || '（无文本）' }}
              </div>
              <el-button
                v-if="item.textContent"
                type="link"
                size="small"
                class="transcript-item__toggle"
                @click="onToggleTranscript(item.id)"
              >
                {{ expanded.has(item.id) ? '收起' : '展开全部' }}
              </el-button>
            </div>
          </div>
          <EmptyState
            v-else
            compact
            description="暂无转写记录，录音结束后会自动转写；也可以点「重新转写」手动触发"
          />
        </template>
      </template>
      <EmptyState v-else-if="!detailLoading" compact description="未获取到通话详情" />
    </div>
  </el-drawer>
</template>

<style scoped lang="less">
.cdr-ai-hint {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.cdr-ai-warn {
  margin-left: var(--xf-gap-xs);
  font-weight: 600;
  color: var(--xf-danger);
}

.turn-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-sm);
}

.turn-item {
  padding: var(--xf-gap-sm) var(--xf-gap);
  background: var(--xf-fill-2);
  border-radius: var(--xf-radius);

  &__head {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
    margin-bottom: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }

  &__seq {
    font-weight: 600;
    color: var(--xf-text-2);
  }

  &__line {
    display: flex;
    gap: var(--xf-gap-xs);
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-sm);
  }

  &__role {
    flex-shrink: 0;
    width: 48px;
    font-weight: 600;
    color: var(--xf-text-2);
  }

  &__role--bot {
    color: var(--xf-primary);
  }

  &__text {
    color: var(--xf-text-1);
    word-break: break-word;

    &--bot {
      color: var(--xf-text-2);
    }
  }
}

.transcript-toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-sm);
  margin-bottom: var(--xf-gap);
}

.transcript-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-sm);
}

.transcript-item {
  padding: var(--xf-gap-sm) var(--xf-gap);
  background: var(--xf-fill-2);
  border-radius: var(--xf-radius);

  &__head {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }

  &__meta {
    color: var(--xf-text-3);
  }

  &__error {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-danger);
  }

  &__text {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-sm);
    line-height: 1.6;
    color: var(--xf-text-1);
    word-break: break-word;

    &--collapsed {
      display: -webkit-box;
      overflow: hidden;
      -webkit-line-clamp: 3;
      -webkit-box-orient: vertical;
    }
  }

  &__toggle {
    margin-top: var(--xf-gap-xs);
  }
}

.message-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-sm);
}

.message-item {
  padding: var(--xf-gap-sm) var(--xf-gap);
  background: var(--xf-fill-2);
  border-radius: var(--xf-radius);

  &--agent {
    background: var(--xf-fill-3);
  }

  &__meta {
    display: flex;
    align-items: center;
    gap: var(--xf-gap-xs);
    margin-bottom: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }

  &__text {
    font-size: var(--xf-font-sm);
    line-height: 1.6;
    color: var(--xf-text-1);
    white-space: pre-wrap;
    word-break: break-word;
  }
}
</style>
