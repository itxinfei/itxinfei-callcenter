<script setup lang="ts">
import { computed } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import type { SystemRole } from '@/apis/systemRole'
import type { SystemUser } from '@/apis/systemUser'

/** 添加成员抽屉：候选用户多选 + 分页，提交后仍由父页调接口 */
const props = defineProps<{
  open: boolean
  isMobile: boolean
  isNarrowTable: boolean
  memberRole: SystemRole | null
  selectedUserIds: Array<string | number>
  candidateKeyword: string
  candidateLoading: boolean
  candidates: SystemUser[]
  candidatePagination: { current: number; pageSize: number; total: number }
  addLoading: boolean
  searchCandidates: () => void
  onCandidateSelectionChange: (rows: SystemUser[]) => void
  onCandidateTableChange: (current?: number, pageSize?: number) => void
  submitAddMembers: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'update:candidateKeyword', value: string): void
}>()

const addOpen = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const candidateKeyword = computed({
  get: () => props.candidateKeyword,
  set: (value) => emit('update:candidateKeyword', value)
})
</script>

<template>
  <el-drawer v-model="addOpen" :title="`添加成员 · ${memberRole?.name ?? ''}`" :size="isMobile ? '100%' : 640" destroy-on-close>
    <el-alert
      type="info"
      show-icon
      :title="`已选择 ${selectedUserIds.length} 位用户；只提交当前勾选，跨页后需重新选择。`"
      class="xf-mb-sm"
    />
    <div class="toolbar member-toolbar">
      <el-input
        v-model="candidateKeyword"
        clearable
        placeholder="按登录账号搜索"
        class="xf-max-w-260"
        @keyup.enter="searchCandidates"
      />
    </div>
    <el-table
      :data="candidates"
      v-loading="candidateLoading"
      row-key="id"
      size="small"
      @selection-change="onCandidateSelectionChange"
    >
      <el-table-column type="selection" width="48" />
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
      <template #empty>
        <EmptyState description="没有可添加的用户" />
      </template>
    </el-table>
    <ListPager
      :page-num="candidatePagination.current"
      :page-size="candidatePagination.pageSize"
      :total="candidatePagination.total"
      :page-sizes="[10, 20, 50]"
      @change="onCandidateTableChange"
    />
    <template #footer>
      <div class="xf-drawer-footer">
        <el-button @click="addOpen = false">取消</el-button>
        <el-button type="primary" :loading="addLoading" @click="submitAddMembers">添加</el-button>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped lang="less">
@import './role-shared.less';
</style>
