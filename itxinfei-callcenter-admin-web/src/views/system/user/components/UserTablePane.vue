<script setup lang="ts">
import { computed } from 'vue'
import dayjs from 'dayjs'
import type { SystemUser } from '@/apis/systemUser'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { enabledTagColor, xfTagType } from '@/consts/status'
import UserRowActions from './UserRowActions.vue'
import { formatTime, type UserListQuery } from './user-shared'

const props = defineProps<{
  list: SystemUser[]
  loading: boolean
  loadError: boolean
  query: UserListQuery
  pageNum: number
  pageSize: number
  total: number
  isNarrowTable: boolean
  isMobile: boolean
  currentLoginId: string
}>()

const emit = defineEmits<{
  (e: 'change', current: number, pageSize: number): void
  (e: 'reload'): void
  (e: 'reset'): void
  (e: 'create'): void
  (e: 'edit', row: SystemUser): void
  (e: 'resetPassword', row: SystemUser): void
  (e: 'toggle', row: SystemUser): void
  (e: 'remove', row: SystemUser): void
}>()

const pagination = computed(() => ({
  current: props.pageNum,
  pageSize: props.pageSize,
  total: props.total,
}))

const hasFilter = computed(
  () =>
    Boolean(props.query.loginId.trim()) ||
    Boolean(props.query.nickName.trim()) ||
    Boolean(props.query.userName.trim()) ||
    Boolean(props.query.telephone.trim()),
)

/** ListPager 的 change 带 (current, pageSize) 两个参数，需完整透传，不能只取 $event */
function onPageChange(current: number, pageSize: number) {
  emit('change', current, pageSize)
}

const emptyText = computed(() =>
  props.loadError
    ? '用户列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有用户，换个条件再试'
      : '还没有系统用户，坐席之外的后台账号都在这里',
)
</script>

<template>
  <el-table
    v-if="!isMobile"
    :data="list"
    v-loading="loading"
    row-key="id"
    size="small"
  >
    <el-table-column
      v-if="isNarrowTable"
      prop="loginId"
      label="登录名"
      width="120"
      show-overflow-tooltip
    >
    </el-table-column>
    <el-table-column v-if="isNarrowTable" prop="userName" label="姓名" width="104">
      <template #default="{ row }">
        {{ row.userName || '—' }}
      </template>
    </el-table-column>
    <el-table-column
      v-if="isNarrowTable"
      label="部门"
      width="100"
      show-overflow-tooltip
    >
      <template #default="{ row }">
        <span :class="{ muted: !row.orgName }">{{ row.orgName || '—' }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="状态" width="80">
      <template #default="{ row }">
        <el-tag :type="xfTagType(enabledTagColor(row.activationStatus))">
          {{ row.activationStatus === false ? '停用' : '启用' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="最后登录" width="120">
      <template #default="{ row }">
        <el-tooltip v-if="row.lastLoginTime" :content="formatTime(row.lastLoginTime)">
          <span>{{ dayjs(row.lastLoginTime).format('MM-DD HH:mm') }}</span>
        </el-tooltip>
        <span v-else class="muted">—</span>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable" label="操作" width="150">
      <template #default="{ row }">
        <UserRowActions
          :row="row"
          :current-login-id="currentLoginId"
          @edit="emit('edit', $event)"
          @reset-password="emit('resetPassword', $event)"
          @toggle="emit('toggle', $event)"
          @remove="emit('remove', $event)"
        />
      </template>
    </el-table-column>
    <el-table-column
      v-if="!(isNarrowTable)"
      prop="loginId"
      label="登录名"
      show-overflow-tooltip
    >
    </el-table-column>
    <el-table-column
      v-if="!(isNarrowTable)"
      label="昵称"
      show-overflow-tooltip
    >
      <template #default="{ row }">
        <span :class="{ muted: !row.nickName }">{{ row.nickName || '—' }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="userName" label="姓名">
      <template #default="{ row }">
        {{ row.userName || '—' }}
      </template>
    </el-table-column>
    <el-table-column
      v-if="!(isNarrowTable)"
      label="部门"
      show-overflow-tooltip
    >
      <template #default="{ row }">
        <span :class="{ muted: !row.orgName }">{{ row.orgName || '—' }}</span>
      </template>
    </el-table-column>
    <el-table-column
      v-if="!(isNarrowTable)"
      label="角色"
      show-overflow-tooltip
    >
      <template #default="{ row }">
        <span :class="{ muted: !row.roleName }">{{ row.roleName || '—' }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" prop="telephone" label="手机">
      <template #default="{ row }">
        {{ row.telephone || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="状态">
      <template #default="{ row }">
        <el-tag :type="xfTagType(enabledTagColor(row.activationStatus))">
          {{ row.activationStatus === false ? '停用' : '启用' }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column
      v-if="!(isNarrowTable)"
      label="登录次数"
      width="100"
      align="right"
    >
      <template #default="{ row }">
        <span v-if="row.loginCount !== null && row.loginCount !== undefined">
          {{ row.loginCount }} 次
        </span>
        <span v-else class="muted">—</span>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="最后登录" width="130">
      <template #default="{ row }">
        <el-tooltip v-if="row.lastLoginTime" :content="formatTime(row.lastLoginTime)">
          <span>{{ dayjs(row.lastLoginTime).format('MM-DD HH:mm') }}</span>
        </el-tooltip>
        <span v-else class="muted">—</span>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isNarrowTable)" label="操作" width="160">
      <template #default="{ row }">
        <UserRowActions
          :row="row"
          :current-login-id="currentLoginId"
          @edit="emit('edit', $event)"
          @reset-password="emit('resetPassword', $event)"
          @toggle="emit('toggle', $event)"
          @remove="emit('remove', $event)"
        />
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState :description="emptyText">
        <template #action>
          <el-button v-if="loadError" link @click="emit('reload')">重新加载</el-button>
          <el-button v-else-if="hasFilter" link @click="emit('reset')">清空筛选</el-button>
          <el-button v-else type="primary" @click="emit('create')">新建用户</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>

  <template v-if="isMobile">
    <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
      <template #item="{ item }">
        <div class="user-card">
          <div class="user-card__head">
            <div class="user-card__title">{{ item.nickName || item.userName || item.loginId }}</div>
            <el-tag :type="xfTagType(item.activationStatus === false ? 'red' : 'green')">
              {{ item.activationStatus === false ? '停用' : '正常' }}
            </el-tag>
          </div>
          <div class="user-card__meta">{{ item.loginId }} · {{ item.telephone || '未填手机' }}</div>
          <div class="user-card__meta">部门 {{ item.orgName || '—' }} · 角色 {{ item.roleName || '—' }}</div>
          <div class="user-card__meta">最后登录 {{ formatTime(item.lastLoginTime) }}</div>
          <UserRowActions
            :row="item"
            :current-login-id="currentLoginId"
            mobile
            @edit="emit('edit', $event)"
            @reset-password="emit('resetPassword', $event)"
            @toggle="emit('toggle', $event)"
            @remove="emit('remove', $event)"
          />
        </div>
      </template>
    </MobileCardList>
  </template>
    <ListPager
    :page-num="pagination.current"
    :page-size="pagination.pageSize"
    :total="pagination.total"
    @change="onPageChange"
  />
</template>

<style scoped lang="less">
@import './user-shared.less';
</style>
