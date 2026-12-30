<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import DictItemsToolbar from './components/DictItemsToolbar.vue'
import DictTypePanel from './components/DictTypePanel.vue'
import DictTypeDialog from './components/DictTypeDialog.vue'
import DictItemTable from './components/DictItemTable.vue'
import DictItemMobileList from './components/DictItemMobileList.vue'
import DictItemDialog from './components/DictItemDialog.vue'
import { useDictItemList } from './components/useDictItemList'
import { useDictTypeTree } from './components/useDictTypeTree'
import { useDictTypeForm } from './components/useDictTypeForm'
import { useDictItemForm } from './components/useDictItemForm'

const { isMobile } = useViewport()
/** 页面是「左栏字典类型 300 + 右侧字典项表」：七列合计 940，左栏让不开，视口要到 1520 才放得下 */
const { isMobile: isNarrowTable } = useViewport(1520)

/* ------------------------------------------------------------------ 两级联动 */
/** 当前选中的类型编码：左侧类型树与右侧字典项列表共用，是两级联动的唯一纽带 */
const currentCode = ref('')

const {
  items,
  total,
  loading,
  itemLoadError,
  keyword,
  page,
  pagination,
  fetch: fetchItems,
  search: searchItems,
  reset: resetSearch,
  onPageChange: onTableChange,
  clear: clearItems,
  resetQuery: resetItemQuery
} = useDictItemList(currentCode)

const {
  typeLoading,
  typeLoadError,
  typeKeyword,
  flatTypes,
  visibleTypes,
  currentType,
  depthClass,
  fetch: fetchTypes,
  select: selectType,
  reloadAll
} = useDictTypeTree({
  currentCode,
  reloadItems: () => fetchItems(),
  resetItemQuery: () => resetItemQuery(),
  clearItems: () => clearItems()
})

/* ------------------------------------------------------------ 字典类型表单 */

const {
  typeDialogOpen,
  typeDialogLoading,
  typeEditing,
  typeForm,
  typeParentOptions,
  open: openTypeForm,
  submit: submitType,
  remove: confirmRemoveType
} = useDictTypeForm({
  flatTypes,
  currentType,
  currentCode,
  reloadTypes: fetchTypes
})

/* -------------------------------------------------------------- 字典项表单 */

const {
  itemDialogOpen,
  itemDialogLoading,
  itemEditing,
  itemForm,
  localeOptions,
  localeLabel,
  loadLocaleOptions,
  open: openItemForm,
  submit: submitItem,
  toggleStop,
  remove: confirmRemoveItem
} = useDictItemForm({
  currentCode,
  items,
  page,
  reloadItems: () => fetchItems()
})

const emptyDescription = computed(() => {
  if (itemLoadError.value) return '字典项暂时取不到，稍后重试'
  if (!currentCode.value) return typeLoadError.value ? '字典类型暂时取不到，稍后重试' : '请先在左侧选择字典类型'
  if (keyword.value) return '没有匹配的字典项，换个关键词再试'
  return '这个类型还没有字典项'
})

onMounted(() => {
  loadLocaleOptions()
  fetchTypes(false)
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid dict-shell">
      <div class="dict-toolbar">
        <el-alert
          type="info"
          show-icon
          title="字典是全局下拉选项的唯一来源：模型协议、厂商、语言等都取自这里，改完立即对相关页面生效，不需要改代码。"
          class="xf-grow-1 xf-min-w-240"
        />
        <el-button @click="reloadAll">
          <Refresh />
          刷新
        </el-button>
      </div>

      <div class="dict-layout">
        <DictTypePanel
          v-model:type-keyword="typeKeyword"
          :flat-types="flatTypes"
          :visible-types="visibleTypes"
          :type-loading="typeLoading"
          :type-load-error="typeLoadError"
          :current-code="currentCode"
          :depth-class="depthClass"
          @select="selectType"
          @add="openTypeForm()"
          @reload="fetchTypes(true)"
          @clear-keyword="typeKeyword = ''"
        />

        <section class="dict-items">
          <DictItemsToolbar
            v-model:keyword="keyword"
            :current-type="currentType"
            :current-code="currentCode"
            :total="total"
            @remove-type="confirmRemoveType()"
            @edit-type="openTypeForm(currentType)"
            @add-item="openItemForm()"
            @search="searchItems"
            @reset="resetSearch"
          />

          <DictItemTable
            v-if="!isMobile"
            :items="items"
            :loading="loading"
            :is-narrow-table="isNarrowTable"
            :empty-description="emptyDescription"
            :keyword="keyword"
            :current-code="currentCode"
            :item-load-error="itemLoadError"
            :locale-label="localeLabel"
            @edit="openItemForm"
            @toggle-stop="toggleStop"
            @remove="confirmRemoveItem"
            @reset-search="resetSearch"
            @reload="fetchItems"
            @add-first="openItemForm()"
          />

          <ListPager
            :page-num="pagination.current"
            :page-size="pagination.pageSize"
            :total="pagination.total"
            :page-sizes="[10, 20, 50]"
            @change="onTableChange"
          />

          <DictItemMobileList
            v-if="isMobile"
            :items="items"
            :loading="loading"
            :empty-description="emptyDescription"
            :locale-label="localeLabel"
            @edit="openItemForm"
            @toggle-stop="toggleStop"
            @remove="confirmRemoveItem"
          />
        </section>
      </div>
    </div>

    <DictTypeDialog
      :open="typeDialogOpen"
      @update:open="typeDialogOpen = $event"
      :type-editing="typeEditing"
      :type-form="typeForm"
      :type-parent-options="typeParentOptions"
      :type-dialog-loading="typeDialogLoading"
      @save="submitType"
    />

    <DictItemDialog
      :open="itemDialogOpen"
      @update:open="itemDialogOpen = $event"
      :item-editing="itemEditing"
      :item-form="itemForm"
      :locale-options="localeOptions"
      :current-code="currentCode"
      :item-dialog-loading="itemDialogLoading"
      @save="submitItem"
    />
  </div>
</template>

<style scoped lang="less">
.dict-shell {
  padding: unset;
  overflow: hidden;
}

.dict-toolbar {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  padding: var(--xf-gap-md) var(--xf-gap-lg);
  border-bottom: 1px solid var(--xf-border);
  flex-wrap: wrap;
}

.dict-layout {
  display: grid;
  grid-template-columns: 264px minmax(0, 1fr);
  min-height: 520px;
}

.dict-items {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
  padding: var(--xf-gap-md) var(--xf-gap-lg) var(--xf-gap-lg);
  min-width: 0;
}

@media (max-width: 1200px) {
  .dict-layout {
    grid-template-columns: minmax(0, 1fr);
    min-height: 0;
  }

  .dict-items {
    padding: var(--xf-gap-md);
  }
}
</style>
