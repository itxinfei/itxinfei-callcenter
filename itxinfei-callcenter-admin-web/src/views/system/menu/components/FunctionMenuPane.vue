<script setup lang="ts">
import { computed } from 'vue'
import { Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import EmptyState from '@/components/EmptyState.vue'
import { FUNCTION_TYPE_OPTIONS, type FunctionType, type SystemFunction } from '@/apis/systemMenu'
import { xfTagType } from '@/consts/status'

/** 功能菜单页签：顶部工具条 + 功能树表格；状态与动作全部上抛父页 */
const props = defineProps<{
  displayTree: SystemFunction[]
  loading: boolean
  expandedRowKeys: Array<string | number>
  keyword: string
  isMobile: boolean
  isNarrowTable: boolean
  loadError: boolean
  onExpand: (expanded: boolean, row: SystemFunction) => void
  openCreate: (parent?: SystemFunction) => void
  openEdit: (row: SystemFunction) => void
  toggleHide: (row: SystemFunction) => void
  confirmRemove: (row: SystemFunction) => void
  fetchMenus: () => void
  confirmGenerate: () => void
}>()

const emit = defineEmits<{
  (e: 'update:keyword', value: string): void
}>()

const keyword = computed({
  get: () => props.keyword,
  set: (value: string) => emit('update:keyword', value)
})

function typeMeta(value: FunctionType) {
  return FUNCTION_TYPE_OPTIONS.find((item) => item.value === value) ?? FUNCTION_TYPE_OPTIONS[0]
}
</script>

<template>
        <el-tab-pane name="function" label="功能菜单">
          <div class="toolbar">
            <span class="xf-help">
              <el-tooltip content="这里维护后端功能资源（菜单、按钮、接口）。当前管理端左侧导航仍是静态菜单，角色授权会控制后端接口与按钮权限，但不会实时改变左侧导航。">
                <el-button link circle aria-label="菜单说明"><QuestionFilled /></el-button>
              </el-tooltip>
            </span>
            <div class="xf-field">
              <span class="xf-field__label">菜单</span>
              <el-input class="xf-w-280"
 v-model="keyword"
 clearable
 placeholder="名称 / 别名 / 编码 / 地址"
                @keyup.enter="fetchMenus"
              >
                <template #prefix><Search /></template>
              </el-input>
            </div>
            <div class="toolbar__right">
              <el-button v-permission="'SYSTEM_FUNCTION_ADD'" type="primary" @click="openCreate()">
                <Plus />
                新建菜单
              </el-button>
              <el-button v-permission="'SYSTEM_FUNCTION_GENERATE'" @click="confirmGenerate">同步功能点</el-button>
              <el-button @click="fetchMenus">
                <Refresh />
                刷新
              </el-button>
            </div>
          </div>

          <el-table :data="displayTree" v-loading="loading" :expand-row-keys="expandedRowKeys" row-key="id" size="small" @expand-change="onExpand"
              :max-height="isMobile ? 520 : 640">
<el-table-column v-if="isMobile" label="功能名称" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip :content="row.alias || row.functionName">
        <span class="menu-name">{{ row.alias || row.functionName }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="isMobile" label="操作" width="90">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_FUNCTION_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_FUNCTION_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click" :placement="isMobile ? 'top-end' : undefined">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_FUNCTION_HIDE'" @click="toggleHide(row)">
        {{ row.isHide ? '显示' : '隐藏' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_FUNCTION_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="功能名称" width="190" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip :content="row.alias || row.functionName">
        <span class="menu-name">{{ row.alias || row.functionName }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="类型" width="70">
        <template #default="{ row }">
        <el-tag :type="xfTagType(typeMeta(row.functionType).color)">{{ typeMeta(row.functionType).label }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="页面 / 接口地址" width="150" show-overflow-tooltip>
      <template #default="{ row }">
        <span :class="{ muted: !row.url }">{{ row.url || '—' }}</span>
      </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="排序" width="56" align="right">
      <template #default="{ row }">
        <span :class="{ muted: row.sort === null || row.sort === undefined }">{{ row.sort ?? '—' }}</span>
      </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="操作" width="200">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_FUNCTION_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_FUNCTION_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click" :placement="isMobile ? 'top-end' : undefined">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_FUNCTION_HIDE'" @click="toggleHide(row)">
        {{ row.isHide ? '显示' : '隐藏' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_FUNCTION_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="功能名称" width="250">
        <template #default="{ row }">
        <el-tooltip :content="row.alias || row.functionName">
        <span class="menu-name">{{ row.alias || row.functionName }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="code" label="编码" width="200" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="类型" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(typeMeta(row.functionType).color)">{{ typeMeta(row.functionType).label }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="页面 / 接口地址" width="170" show-overflow-tooltip>
      <template #default="{ row }">
        <span :class="{ muted: !row.url }">{{ row.url || '—' }}</span>
      </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="排序" width="60" align="right">
      <template #default="{ row }">
        <span :class="{ muted: row.sort === null || row.sort === undefined }">{{ row.sort ?? '—' }}</span>
      </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="显示" width="76">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.isHide ? 'default' : 'green')">{{ row.isHide ? '隐藏' : '显示' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="操作" width="230">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_FUNCTION_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_FUNCTION_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click" :placement="isMobile ? 'top-end' : undefined">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_FUNCTION_HIDE'" @click="toggleHide(row)">
        {{ row.isHide ? '显示' : '隐藏' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_FUNCTION_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState
        :description="
 loadError
        ? '功能树取不到，多半是登录态过期或后台服务没起'
        : keyword.trim()
        ? `没有匹配「${keyword.trim()}」的功能节点`
        : '功能树还是空的，先建一级菜单'
        "
        >
        <template #action>
        <el-button v-if="loadError" link @click="fetchMenus">重新加载</el-button>
        <el-button v-else-if="keyword.trim()" link @click="keyword = ''">清空搜索</el-button>
        <el-button v-else type="primary" @click="openCreate()">新建一级菜单</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
        </el-tab-pane>
</template>

<style scoped lang="less">
@import './menu-shared.less';

.toolbar {
  align-items: center;
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap);
}

.menu-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-name.muted {
  margin-left: 0;
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
