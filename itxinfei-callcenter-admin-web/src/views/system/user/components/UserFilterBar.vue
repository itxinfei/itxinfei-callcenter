<script setup lang="ts">
import { ref } from 'vue'
import {
  Filter,
  Plus,
  QuestionFilled,
  Refresh,
  Search,
} from '@element-plus/icons-vue'
import type { UserListQuery } from './user-shared'

defineProps<{ isMobile: boolean; query: UserListQuery }>()

const emit = defineEmits<{
  (e: 'search'): void
  (e: 'reset'): void
  (e: 'create'): void
}>()

/* 手机端筛选默认收起，首屏优先露出列表 */
const filtersOpen = ref(false)
</script>

<template>
  <div class="toolbar">
    <span v-if="!isMobile" class="xf-help">
      <el-tooltip content="系统用户来自底座 tb_core_user；新建用户使用系统参数里的默认密码，停用后无法登录。角色决定菜单与按钮权限。">
        <el-button link circle aria-label="用户管理说明">
          <QuestionFilled />
        </el-button>
      </el-tooltip>
    </span>
    <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
      <Filter />
      {{ filtersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || filtersOpen">
      <div class="xf-field">
        <span class="xf-field__label">登录名</span>
        <el-input
          v-model="query.loginId"
          class="xf-w-130"
          clearable
          placeholder="全部"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">昵称</span>
        <el-input
          v-model="query.nickName"
          class="xf-w-120"
          clearable
          placeholder="全部"
        />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">姓名</span>
        <el-input
          v-model="query.userName" class="xf-w-110" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">手机</span>
        <el-input
          v-model="query.telephone"
          class="xf-w-130"
          clearable
          placeholder="全部"
        />
      </div>
    </template>
    <el-button type="primary" @click="emit('search')">
      <Search />
      查询
    </el-button>
    <el-button v-if="!isMobile || filtersOpen" @click="emit('reset')">
      <Refresh />
      重置
    </el-button>
    <div class="toolbar__right">
      <el-button v-permission="'SYSTEM_USER_ADD'" type="primary" @click="emit('create')">
        <Plus />
        新建用户
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
@import './user-shared.less';
</style>
