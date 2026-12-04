<script setup lang="ts">
import { computed, h, ref, watch } from 'vue'
import { ReloadOutlined } from '@ant-design/icons-vue'
import { openAssistantStream, type SeatAssistantEvent } from '@/apis/seatAssistant'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()

const props = defineProps<{
  open: boolean
  linkedId: string
  title: string
}>()

const emit = defineEmits<{ close: [] }>()

interface TurnLine {
  key: string
  role: 'user' | 'bot'
  text: string
  interrupted?: boolean
}

const demoMode = import.meta.env.VITE_DEMO === 'true'

const connected = ref(false)
const errorText = ref('')
const lines = ref<TurnLine[]>([])
const alerts = ref<string[]>([])
const seqCounter = ref(0)

let source: EventSource | null = null
let retryTimer: number | undefined

const empty = computed(() => !demoMode && lines.value.length === 0 && alerts.value.length === 0)

function reset() {
  lines.value = []
  alerts.value = []
  errorText.value = ''
  seqCounter.value = 0
}

function close() {
  emit('close')
}

function teardown() {
  if (retryTimer) window.clearTimeout(retryTimer)
  retryTimer = undefined
  if (source) {
    source.close()
    source = null
  }
  connected.value = false
}

function connect() {
  teardown()
  errorText.value = ''
  try {
    source = openAssistantStream(
      props.linkedId,
      (event) => applyEvent(event),
      () => {
        connected.value = false
        // SSE 断线自动重连：EventSource 自身会重试，这里只更新状态提示
      }
    )
    source.onopen = () => {
      connected.value = true
    }
  } catch (e) {
    errorText.value = e instanceof Error ? e.message : '实时助手连接失败'
  }
}

function applyEvent(event: SeatAssistantEvent) {
  seqCounter.value += 1
  const key = `${event.timestamp}-${seqCounter.value}`
  if (event.type === 'USER_TEXT') {
    pushLine({ key, role: 'user', text: event.text ?? '' })
  } else if (event.type === 'BOT_TEXT') {
    pushLine({ key, role: 'bot', text: event.text ?? '', interrupted: event.interrupted })
  } else if (event.type === 'ALERT') {
    const text = event.message || '客户状态变化'
    alerts.value = [...alerts.value.slice(-2), text]
  }
}

/** 同角色连续消息合并成一段，转写碎片不逐条弹出来 */
function pushLine(line: TurnLine) {
  const last = lines.value[lines.value.length - 1]
  if (last && last.role === line.role && line.role === 'user') {
    last.text = line.text
    return
  }
  lines.value.push(line)
}

watch(
  () => [props.open, props.linkedId],
  ([open, linkedId]) => {
    if (open && linkedId && !demoMode) {
      reset()
      connect()
    } else {
      teardown()
      if (open && demoMode) {
        reset()
        errorText.value = '演示模式不提供实时推送，请启动后端服务查看真实事件。'
      }
    }
  },
  { immediate: true }
)

watch(
  () => props.open,
  (open) => {
    if (!open) teardown()
  }
)
</script>

<template>
  <a-drawer :open="open" :title="`AI 助手 · ${title}`" placement="right" :width="isMobile ? '100%' : 480" @close="close">
    <template #extra>
      <a-button v-if="!demoMode && linkedId" size="small" :icon="h(ReloadOutlined)" :disabled="connected" @click="connect">
        重连
      </a-button>
    </template>

    <div class="assistant">
      <div v-if="demoMode" class="assistant__note">演示模式不提供实时推送，请启动后端服务查看真实事件。</div>

      <template v-else>
        <div v-if="errorText" class="assistant__alert">
          <span>{{ errorText }}</span>
          <a-button type="link" size="small" @click="connect">重新加载</a-button>
        </div>
        <div v-else-if="connected" class="assistant__status">已连接 · 转写与预警实时推送中</div>
        <div v-else class="assistant__status">连接中…</div>

        <div v-if="empty && connected" class="assistant__empty">还没有转写内容，通话开始后这里会实时显示客户说的话。</div>

        <div v-for="alert in alerts" :key="alert" class="assistant__warn">{{ alert }}</div>

        <div class="assistant__thread">
          <div v-for="line in lines" :key="line.key" class="assistant__line" :class="`assistant__line--${line.role}`">
            <div class="assistant__role">{{ line.role === 'user' ? '客户' : 'AI' }}</div>
            <div class="assistant__bubble">
              {{ line.text || '—' }}
              <span v-if="line.interrupted" class="assistant__flag">被打断</span>
            </div>
          </div>
        </div>
      </template>
    </div>
  </a-drawer>
</template>

<style scoped>
.assistant {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  min-height: 0;
}

.assistant__note,
.assistant__status,
.assistant__empty {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  line-height: var(--xf-line-xs);
}

.assistant__alert {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap-xs) var(--xf-gap);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-danger-tint);
  color: var(--xf-danger);
  font-size: var(--xf-font-xs);
}

.assistant__warn {
  padding: var(--xf-gap-xs) var(--xf-gap);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-warn-tint);
  color: var(--xf-warn);
  font-size: var(--xf-font-xs);
  line-height: var(--xf-line-xs);
}

.assistant__thread {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  overflow-y: auto;
  min-height: 0;
}

.assistant__line {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  max-width: 100%;
}

.assistant__line--user {
  align-items: flex-end;
}

.assistant__role {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.assistant__bubble {
  max-width: 100%;
  padding: var(--xf-gap-xs) var(--xf-gap);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  color: var(--xf-text-1);
  font-size: var(--xf-font);
  line-height: var(--xf-line);
  word-break: break-word;
}

.assistant__line--user .assistant__bubble {
  background: var(--xf-primary-tint);
  color: var(--xf-primary-ink);
}

.assistant__flag {
  margin-left: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-warn);
}
</style>
