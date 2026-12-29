<script setup lang="ts">
import { Plus, QuestionFilled, Refresh } from '@element-plus/icons-vue'
import type { SystemRole } from '@/apis/systemRole'

/** 角色卡片顶部工具条：说明气泡 + 新建 / 刷新 */
defineProps<{
  isMobile: boolean
  openCreate: (parent?: SystemRole) => void
  fetchTree: () => void
}>()
</script>

<template>
  <div class="toolbar">
    <span class="xf-help">
      <el-tooltip content="角色决定用户可见菜单与操作按钮。超级管理员、匿名用户为系统内置角色，只能查看不能删除。">
        <el-button type="text" circle aria-label="角色说明"><QuestionFilled /></el-button>
      </el-tooltip>
    </span>
    <div class="toolbar__right">
      <el-button v-permission="'SYSTEM_ROLE_ADD'" type="primary" @click="openCreate()">
        <Plus />
        {{ isMobile ? '新建' : '新建角色' }}
      </el-button>
      <el-button @click="fetchTree" :aria-label="isMobile ? '刷新' : undefined">
        <Refresh />
        <template v-if="!isMobile">刷新</template>
      </el-button>
    </div>
  </div>
</template>
