<script setup lang="ts">
import { useRouter } from 'vue-router'
import {
  AudioOutlined,
  PhoneOutlined,
  TeamOutlined,
  ThunderboltOutlined
} from '@ant-design/icons-vue'
import { getUser } from '@/utils/auth'

const router = useRouter()
const user = getUser()

const stats = [
  { key: 'todayCall', label: '今日通话', value: '--', icon: PhoneOutlined },
  { key: 'aiRate', label: 'AI 接通率', value: '--', icon: ThunderboltOutlined },
  { key: 'agentOnline', label: '在线坐席', value: '--', icon: TeamOutlined },
  { key: 'avgDuration', label: '平均通话时长', value: '--', icon: AudioOutlined }
]

const shortcuts = [
  { label: '坐席管理', path: '/calling/agent' },
  { label: '通话记录', path: '/calling/cdr' },
  { label: 'IVR 流程', path: '/ivr/flow' },
  { label: '外呼任务', path: '/calling/outbound' },
  { label: '线路管理', path: '/calling/trunk' },
  { label: '知识库', path: '/ivr/knowledge' }
]
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid welcome">
      <div>
        <h2 class="welcome__title">你好，{{ user?.userName || user?.loginId || '管理员' }}</h2>
        <p class="welcome__desc">这里是心飞呼叫的管理端，当前处于接口接入阶段。</p>
      </div>
      <a-tag color="blue">v0.1 骨架</a-tag>
    </div>

    <div class="stats">
      <div v-for="item in stats" :key="item.key" class="xf-card stat">
        <div class="stat__icon"><component :is="item.icon" /></div>
        <div>
          <div class="stat__label">{{ item.label }}</div>
          <div class="stat__value">{{ item.value }}</div>
        </div>
      </div>
    </div>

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
      <h3 class="section__title">接入说明</h3>
      <p>
        统计卡片暂未接后端，值为占位。管理端接口清单与字段映射见
        <code>docs/requirements/02-管理端接口清单.md</code>，底座与模块边界见
        <code>docs/requirements/01-前端脚手架说明.md</code>。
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
