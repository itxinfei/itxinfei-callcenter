<script setup lang="ts">
import { computed } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import type { SystemRole } from '@/apis/systemRole'

/** 与父页一致的功能节点形状（父页本地类型不导出，这里按同构声明） */
interface PermNode {
  key: string
  title: string
  type?: string
  children?: PermNode[]
}

/** 功能权限抽屉：顶部菜单 / 搜索 / 全选清空 / 树勾选，保存仍由父页执行 */
const props = defineProps<{
  open: boolean
  isMobile: boolean
  permRole: SystemRole | null
  permIsRootRole: boolean
  permHidden: string[]
  permTopMenuIds: string[]
  permTopMenuOptions: Array<{ label: string; value: string }>
  permKeyword: string
  permChecked: string[]
  permTotal: number
  permTree: PermNode[]
  permDisplayTree: PermNode[]
  permInitialExpanded: string[]
  permRenderKey: number
  permLoading: boolean
  permLoadError: boolean
  permSaving: boolean
  onPermSearch: () => void
  checkAllPerm: () => void
  clearPermChecked: () => void
  loadPermTree: () => void
  onPermCheck: (checked: unknown) => void
  submitPermission: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'update:permTopMenuIds', value: string[]): void
  (e: 'update:permKeyword', value: string): void
}>()

const permOpen = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const permTopMenuIds = computed({
  get: () => props.permTopMenuIds,
  set: (value) => emit('update:permTopMenuIds', value)
})

const permKeyword = computed({
  get: () => props.permKeyword,
  set: (value) => emit('update:permKeyword', value)
})
</script>

<template>
  <el-drawer v-model="permOpen" :size="isMobile ? '100%' : 720" :title="`功能权限 · ${permRole?.name ?? ''}`" destroy-on-close>
    <el-alert
      v-if="permIsRootRole"
      type="warning"
      show-icon
      title="超级管理员由系统放行，不需要也不建议配置功能权限"
      class="xf-mb-sm"
    />
    <el-alert
      v-else
      type="info"
      show-icon
      title="勾选这个角色能用的菜单、按钮和接口；保存时会自动带上所选节点下属的接口权限"
      class="xf-mb-sm"
    />
    <el-alert
      v-if="!permIsRootRole && permHidden.length"
      type="warning"
      show-icon
      :title="`本角色另有 ${permHidden.length} 项授权不在当前菜单树里（来自其他端菜单），保存时原样保留`"
      class="xf-mb-sm"
    />
    <div class="perm-field">
      <span class="xf-field__label">顶部菜单</span>
      <el-select
        v-model="permTopMenuIds"
        class="xf-grow-1"
        multiple
        clearable
        placeholder="决定左侧导航显示哪些一级菜单，不选则一级导航为空"
        :disabled="permIsRootRole"
      >
        <el-option v-for="(opt, optIdx) in permTopMenuOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>
    <div class="toolbar perm-toolbar">
      <el-input
        v-model="permKeyword"
        clearable
        placeholder="搜索菜单 / 按钮名称"
        class="xf-max-w-260"
        @keyup.enter="onPermSearch"
      />
      <div class="toolbar__right">
        <span class="perm-count">已选 {{ permChecked.length }} 项，共 {{ permTotal }} 项</span>
        <el-button size="small" :disabled="permIsRootRole" @click="checkAllPerm">全选</el-button>
        <el-button size="small" :disabled="permIsRootRole" @click="clearPermChecked">清空</el-button>
      </div>
    </div>
    <div class="xf-spin-box" v-loading="permLoading">
      <div v-if="permLoadError" class="perm-empty">
        <EmptyState description="菜单资源没取到，先确认后端菜单接口可用">
          <template #action>
            <el-button type="link" @click="loadPermTree">重新加载</el-button>
          </template>
        </EmptyState>
      </div>
      <div v-else-if="!permTree.length" class="perm-empty">
        <EmptyState description="还没有可分配的菜单资源，先在「菜单权限」里同步功能点" />
      </div>
      <div v-else-if="!permDisplayTree.length" class="perm-empty">
        <EmptyState description="没有匹配的菜单或按钮，换个关键词再试" />
      </div>
      <el-tree
        v-else
        :key="permRenderKey"
        node-key="key"
        :props="{ label: 'title', children: 'children' }"
        :data="permDisplayTree"
        :default-checked-keys="permChecked"
        :default-expanded-keys="permInitialExpanded"
        :disabled="permIsRootRole"
        checkable
        @check="(_data: unknown, info: { checkedKeys: Array<string | number> }) => onPermCheck(info.checkedKeys)"
      />
    </div>
    <template #footer>
      <div class="xf-drawer-footer">
        <el-button @click="permOpen = false">关闭</el-button>
        <el-button type="primary" :loading="permSaving" :disabled="permIsRootRole" @click="submitPermission">
          保存
        </el-button>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped lang="less">
.perm-toolbar {
  align-items: center;
  margin-bottom: var(--xf-gap);
}

.perm-count {
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.perm-field {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap);
}

.perm-empty {
  padding: var(--xf-gap-lg) 0;
}
</style>
