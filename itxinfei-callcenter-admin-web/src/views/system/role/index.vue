<script setup lang="ts">
import { onMounted } from 'vue'
import { useViewport } from '@/composables/useViewport'
import RoleToolbar from './components/RoleToolbar.vue'
import RoleTableCard from './components/RoleTableCard.vue'
import RoleFormDialog from './components/RoleFormDialog.vue'
import RoleMembersDrawer from './components/RoleMembersDrawer.vue'
import RoleAddMemberDrawer from './components/RoleAddMemberDrawer.vue'
import RolePermissionDrawer from './components/RolePermissionDrawer.vue'
import { useRoleTree } from './composables/useRoleTree'
import { useRoleForm } from './composables/useRoleForm'
import { useRoleMembers } from './composables/useRoleMembers'
import { useRolePermission } from './composables/useRolePermission'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：主表收掉「租户/备注」，成员表收掉「手机号/组织」 */
const { isMobile: isNarrowTable } = useViewport(1200)

const { loading, loadError, tree, expandedRowKeys, parentOptions, fetchTree, onExpand } =
  useRoleTree()

const {
  formVisible,
  formLoading,
  editingId,
  form,
  fieldHelp,
  openCreate,
  openEdit,
  submit,
  confirmRemove
} = useRoleForm({ fetchTree })

const {
  membersOpen,
  memberRole,
  members,
  memberLoading,
  memberKeyword,
  memberPagination,
  openMembers,
  onMemberTableChange,
  searchMembers,
  confirmRemoveMember,
  addOpen,
  addLoading,
  candidates,
  candidateLoading,
  candidateKeyword,
  selectedUserIds,
  candidatePagination,
  onCandidateSelectionChange,
  openAddMembers,
  onCandidateTableChange,
  searchCandidates,
  submitAddMembers
} = useRoleMembers()

const {
  permOpen,
  permRole,
  permIsRootRole,
  permLoading,
  permSaving,
  permLoadError,
  permTree,
  permChecked,
  permTopMenuOptions,
  permTopMenuIds,
  permKeyword,
  permTotal,
  permHidden,
  permDisplayTree,
  permInitialExpanded,
  permRenderKey,
  openPermission,
  onPermSearch,
  checkAllPerm,
  clearPermChecked,
  loadPermTree,
  onPermCheck,
  submitPermission
} = useRolePermission()

onMounted(fetchTree)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <RoleToolbar :is-mobile="isMobile" :open-create="openCreate" :fetch-tree="fetchTree" />
      <RoleTableCard
        :loading="loading"
        :tree="tree"
        :expanded-row-keys="expandedRowKeys"
        :load-error="loadError"
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :on-expand="onExpand"
        :fetch-tree="fetchTree"
        :open-create="openCreate"
        :open-edit="openEdit"
        :open-permission="openPermission"
        :open-members="openMembers"
        :confirm-remove="confirmRemove"
      />
    </div>

    <RoleFormDialog
      :open="formVisible"
      :editing-id="editingId"
      :form-loading="formLoading"
      :form="form"
      :parent-options="parentOptions"
      :field-help="fieldHelp"
      :submit="submit"
      @update:open="formVisible = $event"
    />

    <RoleMembersDrawer
      :open="membersOpen"
      :is-mobile="isMobile"
      :is-narrow-table="isNarrowTable"
      :member-role="memberRole"
      v-model:member-keyword="memberKeyword"
      :member-loading="memberLoading"
      :members="members"
      :member-pagination="memberPagination"
      v-model:form-visible="formVisible"
      :form-loading="formLoading"
      :search-members="searchMembers"
      :open-add-members="openAddMembers"
      :confirm-remove-member="confirmRemoveMember"
      :on-member-table-change="onMemberTableChange"
      :submit="submit"
      @update:open="membersOpen = $event"
    />

    <RoleAddMemberDrawer
      :open="addOpen"
      :is-mobile="isMobile"
      :is-narrow-table="isNarrowTable"
      :member-role="memberRole"
      :selected-user-ids="selectedUserIds"
      v-model:candidate-keyword="candidateKeyword"
      :candidate-loading="candidateLoading"
      :candidates="candidates"
      :candidate-pagination="candidatePagination"
      :add-loading="addLoading"
      :search-candidates="searchCandidates"
      :on-candidate-selection-change="onCandidateSelectionChange"
      :on-candidate-table-change="onCandidateTableChange"
      :submit-add-members="submitAddMembers"
      @update:open="addOpen = $event"
    />

    <RolePermissionDrawer
      :open="permOpen"
      :is-mobile="isMobile"
      :perm-role="permRole"
      :perm-is-root-role="permIsRootRole"
      :perm-hidden="permHidden"
      v-model:perm-top-menu-ids="permTopMenuIds"
      :perm-top-menu-options="permTopMenuOptions"
      v-model:perm-keyword="permKeyword"
      :perm-checked="permChecked"
      :perm-total="permTotal"
      :perm-tree="permTree"
      :perm-display-tree="permDisplayTree"
      :perm-initial-expanded="permInitialExpanded"
      :perm-render-key="permRenderKey"
      :perm-loading="permLoading"
      :perm-load-error="permLoadError"
      :perm-saving="permSaving"
      :on-perm-search="onPermSearch"
      :check-all-perm="checkAllPerm"
      :clear-perm-checked="clearPermChecked"
      :load-perm-tree="loadPermTree"
      :on-perm-check="onPermCheck"
      :submit-permission="submitPermission"
      @update:open="permOpen = $event"
    />
  </div>
</template>
