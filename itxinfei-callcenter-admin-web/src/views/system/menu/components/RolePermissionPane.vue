<script setup lang="ts">
import { computed, ref } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import type { Id } from '@/apis/types'

/** 角色授权页签：选角色、勾顶部菜单与功能树；保存仍由父页执行 */
const props = defineProps<{
  isMobile: boolean
  isRootRole: boolean
  selectedRoleId: Id | null
  checkedTopMenus: string[]
  checkedFunctionKeys: string[]
  roleOptions: Array<{ label: string; value: Id }>
  topMenuOptions: Array<{ label: string; value: string }>
  permissionTree: Array<{ key: string; title: string; children?: Array<{ key: string; title: string }> }>
  permissionLoading: boolean
  savingRole: boolean
  onRoleChange: (value: unknown) => void
  onPermissionCheck: (keys: Array<string | number>) => void
  savePermission: () => void
  loadRolePermission: () => void
}>()

const emit = defineEmits<{
  (e: 'update:selectedRoleId', value: Id | null): void
  (e: 'update:checkedTopMenus', value: string[]): void
}>()

const selectedRoleId = computed({
  get: () => props.selectedRoleId,
  set: (value: Id | null) => emit('update:selectedRoleId', value)
})

const checkedTopMenus = computed({
  get: () => props.checkedTopMenus,
  set: (value: string[]) => emit('update:checkedTopMenus', value)
})

/** Element Plus 树的勾选状态由实例管理，换角色后要手动同步 */
const permissionTreeRef = ref<{ setCheckedKeys: (keys: Array<string | number>) => void } | null>(null)

defineExpose({
  setCheckedKeys: (keys: Array<string | number>) => permissionTreeRef.value?.setCheckedKeys(keys)
})
</script>

<template>
        <el-tab-pane name="role" label="角色授权">
          <div class="role-layout" :class="{ 'is-mobile': isMobile }">
            <div class="role-panel">
              <el-form label-position="top">
                <el-form-item label="授权角色">
                  <el-select
 v-model="selectedRoleId"
 filterable
 placeholder="选择需要配置权限的角色"
                    
                    @change="onRoleChange"
                  >
<el-option v-for="(opt, optIdx) in roleOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
                </el-form-item>
              </el-form>
              <el-alert
 v-if="isRootRole"
 type="warning"
 show-icon
 title="超级管理员由系统直接放行，无需配置权限。"
              />
              <el-alert
 v-else
 type="info"
 show-icon
 title="勾选菜单会一并带上其下接口权限；保存会整体覆盖该角色原有功能权限。"
              />
              <div class="top-menu-block">
                <div class="block-title">顶部菜单可见范围</div>
                <el-checkbox-group v-model="checkedTopMenus"  >
<el-checkbox v-for="(opt, optIdx) in topMenuOptions" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
</el-checkbox-group>
              </div>
            </div>

            <div class="permission-panel">
              <div class="block-title">
                功能权限
                <span class="muted">已选 {{ checkedFunctionKeys.length }} 项</span>
              </div>
              <div class="xf-spin-box"  v-loading="permissionLoading">
                <div class="permission-tree">
                  <el-tree
                    v-if="permissionTree.length"
                    ref="permissionTreeRef"
                    checkable
                    default-expand-all
                    node-key="key"
                    :props="{ label: 'title', children: 'children' }"
                    :data="permissionTree"
                    :default-checked-keys="checkedFunctionKeys"
                    @check="(_data: unknown, info: { checkedKeys: Array<string | number> }) => onPermissionCheck(info.checkedKeys)"
                  />
                  <EmptyState v-else description="功能树尚未加载" />
                </div>
              </div>
              <div class="permission-actions">
                <el-button v-permission="'SYSTEM_ROLE_UPDATEFUNCTION'" :disabled="!selectedRoleId || isRootRole" :loading="savingRole" type="primary" @click="savePermission">
                  保存授权
                </el-button>
                <el-button v-permission="'SYSTEM_ROLE_SELECT_URL'" :disabled="!selectedRoleId" @click="loadRolePermission">重新读取</el-button>
              </div>
            </div>
          </div>
        </el-tab-pane>
</template>

<style scoped lang="less">
@import './menu-shared.less';

.role-layout {
  display: flex;
  gap: var(--xf-gap-md);
  min-height: 520px;
}

.role-panel {
  position: relative;
  flex: 0 0 320px;
  padding-right: var(--xf-gap-md);

  /* 1px 分隔线走伪元素，不占内容盒（DESIGN.md §7） */
  &::after {
    content: '';
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    width: 1px;
    background: var(--xf-border);
  }
}

.permission-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.block-title {
  font-weight: 600;
  margin-bottom: var(--xf-gap);
}

.top-menu-block {
  margin-top: var(--xf-gap-lg);
}

.permission-tree {
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
  max-height: 460px;
  min-height: 240px;
  overflow: auto;
  padding: var(--xf-gap);
}

.permission-actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap-md);
}

.role-layout.is-mobile {
  flex-direction: column;
}

.role-layout.is-mobile .role-panel {
  flex: none;
  padding-right: 0;

  /* 竖向堆叠后伪元素分隔线失去左右栏语义，隐藏 */
  &::after {
    display: none;
  }
}
</style>
