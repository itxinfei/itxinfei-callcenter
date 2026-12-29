<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import { xfTagType } from '@/consts/status'
import type { SystemRole } from '@/apis/systemRole'

/** 角色树表格：列的显隐完全由 isMobile / isNarrowTable 决定，与原单文件一致 */
defineProps<{
  loading: boolean
  tree: SystemRole[]
  expandedRowKeys: Array<string | number>
  loadError: boolean
  isMobile: boolean
  isNarrowTable: boolean
  onExpand: (expanded: boolean, record: SystemRole) => void
  fetchTree: () => void
  openCreate: (parent?: SystemRole) => void
  openEdit: (record: SystemRole) => void
  openPermission: (record: SystemRole) => void
  openMembers: (record: SystemRole) => void
  confirmRemove: (record: SystemRole) => void
}>()
</script>

<template>
  <el-table
    :data="tree"
    v-loading="loading"
    :expand-row-keys="expandedRowKeys"
    row-key="id"
    size="small"
    @expand-change="onExpand"
  >
    <el-table-column v-if="isMobile" prop="name" label="角色名称" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isMobile" label="操作" width="96">
      <template #default="{ row }">
        <div v-if="!isMobile" class="action-cell">
          <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</a>
          <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a
            v-permission="'SYSTEM_ROLE_DELETE'"
            class="danger-link"
            :class="{ disabled: row.isSysRole === true || row.isSysRole === 1 }"
            @click="confirmRemove(row)"
          >
            删除
          </a>
        </div>
        <div v-else class="action-cell">
          <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
                <el-dropdown-item
                  v-permission="'SYSTEM_ROLE_DELETE'"
                  :disabled="row.isSysRole === true || row.isSysRole === 1"
                  @click="confirmRemove(row)"
                >
                  <span class="danger-link">删除</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable && !isMobile" prop="name" label="角色名称" width="130" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isNarrowTable && !isMobile" prop="alias" label="别名" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="isNarrowTable && !isMobile" label="类型" width="80">
      <template #default="{ row }">
        <el-tag v-if="row.isSysRole === true || row.isSysRole === 1" :type="xfTagType('orange')">系统内置</el-tag>
        <el-tag v-else :type="xfTagType('blue')">业务角色</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="isNarrowTable && !isMobile" prop="sort" label="排序" width="60" align="right">
    </el-table-column>
    <el-table-column v-if="isNarrowTable && !isMobile" label="操作" width="200">
      <template #default="{ row }">
        <div v-if="!isMobile" class="action-cell">
          <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</a>
          <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a
            v-permission="'SYSTEM_ROLE_DELETE'"
            class="danger-link"
            :class="{ disabled: row.isSysRole === true || row.isSysRole === 1 }"
            @click="confirmRemove(row)"
          >
            删除
          </a>
        </div>
        <div v-else class="action-cell">
          <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
                <el-dropdown-item
                  v-permission="'SYSTEM_ROLE_DELETE'"
                  :disabled="row.isSysRole === true || row.isSysRole === 1"
                  @click="confirmRemove(row)"
                >
                  <span class="danger-link">删除</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="name" label="角色名称">
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="alias" label="别名" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="tenantName" label="租户" show-overflow-tooltip>
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" label="类型">
      <template #default="{ row }">
        <el-tag v-if="row.isSysRole === true || row.isSysRole === 1" :type="xfTagType('orange')">系统内置</el-tag>
        <el-tag v-else :type="xfTagType('blue')">业务角色</el-tag>
      </template>
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="sort" label="排序" align="right">
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="remark" label="备注" show-overflow-tooltip>
      <template #default="{ row }">
        {{ row.remark || '—' }}
      </template>
    </el-table-column>
    <el-table-column v-if="!(isMobile) && !isNarrowTable" label="操作" width="240">
      <template #default="{ row }">
        <div v-if="!isMobile" class="action-cell">
          <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</a>
          <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <a
            v-permission="'SYSTEM_ROLE_DELETE'"
            class="danger-link"
            :class="{ disabled: row.isSysRole === true || row.isSysRole === 1 }"
            @click="confirmRemove(row)"
          >
            删除
          </a>
        </div>
        <div v-else class="action-cell">
          <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
          <el-dropdown trigger="click">
            <a @click.prevent>更多</a>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
                <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
                <el-dropdown-item
                  v-permission="'SYSTEM_ROLE_DELETE'"
                  :disabled="row.isSysRole === true || row.isSysRole === 1"
                  @click="confirmRemove(row)"
                >
                  <span class="danger-link">删除</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </template>
    </el-table-column>
    <template #empty>
      <EmptyState
        :description="
          loadError ? '角色树暂时取不到，稍后重试' : '还没有角色，权限按角色分配'
        "
      >
        <template #action>
          <el-button v-if="loadError" type="link" @click="fetchTree">重新加载</el-button>
          <el-button v-else type="primary" @click="openCreate()">新建角色</el-button>
        </template>
      </EmptyState>
    </template>
  </el-table>
</template>

<style scoped lang="less">
@import './role-shared.less';

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
