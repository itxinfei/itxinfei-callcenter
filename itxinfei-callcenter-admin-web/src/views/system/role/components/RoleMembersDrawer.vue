<script setup lang="ts">
import { computed } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import type { SystemRole } from '@/apis/systemRole'
import type { SystemUser } from '@/apis/systemUser'

/** 角色成员抽屉：列表 + 分页 + 移出；顶部的取消/保存是原文件遗留，原样保留 */
const props = defineProps<{
  open: boolean
  isMobile: boolean
  isNarrowTable: boolean
  memberRole: SystemRole | null
  memberKeyword: string
  memberLoading: boolean
  members: SystemUser[]
  memberPagination: { current: number; pageSize: number; total: number }
  formVisible: boolean
  formLoading: boolean
  searchMembers: () => void
  openAddMembers: () => void
  confirmRemoveMember: (user: SystemUser) => void
  onMemberTableChange: (current?: number, pageSize?: number) => void
  submit: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'update:memberKeyword', value: string): void
  (e: 'update:formVisible', value: boolean): void
}>()

const membersOpen = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const memberKeyword = computed({
  get: () => props.memberKeyword,
  set: (value) => emit('update:memberKeyword', value)
})

const formVisible = computed({
  get: () => props.formVisible,
  set: (value) => emit('update:formVisible', value)
})
</script>

<template>
  <el-drawer v-model="membersOpen" :size="isMobile ? '100%' : 720" :title="`角色成员 · ${memberRole?.name ?? ''}`" destroy-on-close>
    <div class="toolbar member-toolbar">
      <el-input
        v-model="memberKeyword"
        clearable
        placeholder="按登录账号搜索"
        class="xf-max-w-260"
        @keyup.enter="searchMembers"
      />
      <el-button v-permission="'SYSTEM_ROLE_ADDUSER'" type="primary" @click="openAddMembers">添加成员</el-button>
    </div>
    <el-table :data="members" v-loading="memberLoading" row-key="id" size="small">
      <el-table-column v-if="isNarrowTable" prop="loginId" label="登录账号" width="110" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="isNarrowTable" prop="nickName" label="昵称" width="90" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="isNarrowTable" prop="telephone" label="手机号" width="110" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="isNarrowTable" prop="orgName" label="组织" width="110" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="isNarrowTable" label="状态" width="70">
        <template #default="{ row }">
          <el-tag :type="xfTagType(row.activationStatus === false ? 'default' : 'green')">
            {{ row.activationStatus === false ? '停用' : '正常' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="isNarrowTable" label="操作" width="90">
        <template #default="{ row }">
          <a v-permission="'SYSTEM_ROLE_DELUSER'" class="danger-link" @click="confirmRemoveMember(row)">移出</a>
        </template>
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" prop="loginId" label="登录账号" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" prop="nickName" label="昵称" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" prop="telephone" label="手机号" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" prop="orgName" label="组织" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" label="状态">
        <template #default="{ row }">
          <el-tag :type="xfTagType(row.activationStatus === false ? 'default' : 'green')">
            {{ row.activationStatus === false ? '停用' : '正常' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" prop="createTime" label="创建时间">
      </el-table-column>
      <el-table-column v-if="!isNarrowTable" label="操作" width="90">
        <template #default="{ row }">
          <a v-permission="'SYSTEM_ROLE_DELUSER'" class="danger-link" @click="confirmRemoveMember(row)">移出</a>
        </template>
      </el-table-column>
      <template #empty>
        <EmptyState description="该角色还没有成员" />
      </template>
    </el-table>
    <ListPager
      :page-num="memberPagination.current"
      :page-size="memberPagination.pageSize"
      :total="memberPagination.total"
      :page-sizes="[10, 20, 50]"
      @change="onMemberTableChange"
    />
    <template #footer>
      <el-button @click="formVisible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
  </el-drawer>
</template>

<style scoped lang="less">
@import './role-shared.less';
</style>
