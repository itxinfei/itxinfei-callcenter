<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import {
  AudioOutlined,
  PhoneOutlined,
  TeamOutlined,
  ThunderboltOutlined
} from '@ant-design/icons-vue'
import { getCdrStats } from '@/apis/cdr'
import { pageSeats } from '@/apis/seat'
import { getUser } from '@/utils/auth'
import { getErrorMessage } from '@/utils/error'

const router = useRouter()
const user = getUser()
const loading = ref(false)

const values = ref({
  todayCall: '--',
  aiRate: '--',
  agentOnline: '--',
  avgDuration: '--'
})

const stats = computed(() => [
  { key: 'todayCall', label: '今日通话', value: values.value.todayCall, icon: PhoneOutlined },
  { key: 'aiRate', label: 'AI 完成率', value: values.value.aiRate, icon: ThunderboltOutlined },
  { key: 'agentOnline', label: '在线坐席', value: values.value.agentOnline, icon: TeamOutlined },
  { key: 'avgDuration', label: '平均通话时长', value: values.value.avgDuration, icon: AudioOutlined }
])

const shortcuts = [
  { label: '坐席管理', path: '/calling/seat' },
  { label: '通话记录', path: '/calling/cdr' },
  { label: 'IVR 流程', path: '/ivr/flow' },
  { label: '外呼任务', path: '/calling/outbound' },
  { label: '线路管理', path: '/calling/trunk' },
  { label: '知识库', path: '/ivr/knowledge' }
]

function formatDuration(seconds?: number) {
  if (!seconds || seconds < 0) return '00:00'
  const minute = Math.floor(seconds / 60)
  const second = Math.floor(seconds % 60)
  return `${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
}

async function loadDashboard() {
  loading.value = true
  const today = dayjs().format('YYYY-MM-DD')
  const [cdr, seats] = await Promise.allSettled([
    getCdrStats(today),
    pageSeats({ status: 1, enabled: true, pageNum: 1, pageSize: 1 })
  ])
  if (cdr.status === 'fulfilled') {
    const data = cdr.value.data
    values.value.todayCall = String(data?.totalCalls ?? 0)
    values.value.aiRate = `${data?.aiRate ?? 0}%`
    values.value.avgDuration = formatDuration(data?.avgDurationSeconds)
  }
  if (seats.status === 'fulfilled') {
    values.value.agentOnline = String(seats.value.data?.total ?? 0)
  }
  if (cdr.status === 'rejected' || seats.status === 'rejected') {
    const reason = cdr.status === 'rejected' ? cdr.reason : seats.status === 'rejected' ? seats.reason : null
    message.warning(`部分统计加载失败：${getErrorMessage(reason)}`)
  }
  loading.value = false
}

onMounted(loadDashboard)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid welcome">
      <div>
        <h2 class="welcome__title">你好，{{ user?.userName || user?.loginId || '管理员' }}</h2>
        <p class="welcome__desc">这里是心飞呼叫管理端，统计来自今日通话记录与当前在线坐席。</p>
      </div>
      <a-tag color="blue">{{ dayjs().format('MM-DD') }} 实时概览</a-tag>
    </div>

    <a-spin :spinning="loading">
      <div class="stats">
        <div v-for="item in stats" :key="item.key" class="xf-card stat">
          <div class="stat__icon"><component :is="item.icon" /></div>
          <div>
            <div class="stat__label">{{ item.label }}</div>
            <div class="stat__value">{{ item.value }}</div>
          </div>
        </div>
      </div>
    </a-spin>

    <div class="xf-card xf-card--solid">
      <h3 class="section__title">快捷入口</h3>
      <div class="shortcuts">
        <button
          v-for="item in shortcuts"
          :key="item.path"
          class="shortcut"
          type="button"
          @click="router.push(item.path)"
        >
          {{ item.label }}
        </button>
      </div>
    </div>

    <div class="xf-card xf-card--solid note">
      <h3 class="section__title">数据说明</h3>
      <p>
        今日通话、AI 完成率和平均通话时长来自当日 CDR 统计；在线坐席只统计状态为「空闲」且已启用的坐席。
        接口字段与统计口径见
        <code>docs/02-管理端接口清单.md</code>，底座与模块边界见
        <code>docs/01-管理端前端脚手架.md</code>。
      </p>
    </div>
  </div>
</template>

<style scoped lang="less">
.welcome {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.welcome__title {
  font-size: 20px;
}

.welcome__desc {
  margin-top: 6px;
  font-size: 13px;
  color: var(--xf-text-3);
}

.stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.stat {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px;
}

.stat__icon {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: rgba(47, 107, 255, 0.1);
  color: var(--xf-primary);
  font-size: 18px;
}

.stat__label {
  font-size: 12px;
  color: var(--xf-text-3);
}

.stat__value {
  margin-top: 2px;
  font-size: 24px;
  font-weight: 600;
  color: var(--xf-text-1);
}

.section__title {
  font-size: 15px;
  color: var(--xf-text-1);
}

.shortcuts {
  margin-top: 16px;
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.shortcut {
  height: 64px;
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: #fbfcff;
  color: var(--xf-text-2);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s ease;

  &:hover {
    border-color: rgba(47, 107, 255, 0.4);
    color: var(--xf-primary);
    background: rgba(47, 107, 255, 0.06);
  }
}

.note p {
  margin-top: 8px;
  font-size: 13px;
  line-height: 1.9;
  color: var(--xf-text-2);
}

.note code {
  padding: 1px 6px;
  border-radius: 4px;
  background: rgba(15, 23, 42, 0.05);
  font-size: 12px;
}

@media (max-width: 1200px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .shortcuts {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
