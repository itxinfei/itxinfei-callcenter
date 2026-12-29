<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Refresh } from '@element-plus/icons-vue'
import {
  addDictType,
  deleteDictTypes,
  deleteDicts,
  getDictType,
  listDictTypeTree,
  pageDictItems,
  saveDict,
  stopDict,
  updateDictType,
  type DictItem,
  type DictQuery,
  type DictTypeNode
} from '@/apis/systemDict'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import DictItemsToolbar from './components/DictItemsToolbar.vue'
import DictTypePanel from './components/DictTypePanel.vue'
import DictTypeDialog from './components/DictTypeDialog.vue'
import DictItemTable from './components/DictItemTable.vue'
import DictItemMobileList from './components/DictItemMobileList.vue'
import DictItemDialog from './components/DictItemDialog.vue'
import type { FlatType } from './components/dictTypes'

const { isMobile } = useViewport()
/** 页面是「左栏字典类型 300 + 右侧字典项表」：七列合计 940，左栏让不开，视口要到 1520 才放得下 */
const { isMobile: isNarrowTable } = useViewport(1520)

/* ------------------------------------------------------------------ 类型树 */

const typeTree = ref<DictTypeNode[]>([])
const typeLoading = ref(false)
const typeLoadError = ref(false)
const typeKeyword = ref('')
const currentCode = ref('')

const flatTypes = computed<FlatType[]>(() => {
  const list: FlatType[] = []
  function walk(nodes: DictTypeNode[], depth: number) {
    for (const node of nodes) {
      list.push({ node, depth })
      if (node.children?.length) walk(node.children, depth + 1)
    }
  }
  walk(typeTree.value, 0)
  return list
})

const visibleTypes = computed<FlatType[]>(() => {
  const keyword = typeKeyword.value.trim().toLowerCase()
  if (!keyword) return flatTypes.value
  return flatTypes.value.filter(({ node }) => {
    return (node.dictTypeName ?? '').toLowerCase().includes(keyword)
      || (node.dictTypeCode ?? '').toLowerCase().includes(keyword)
  })
})

const currentType = computed<DictTypeNode | null>(() => {
  return flatTypes.value.find(({ node }) => node.dictTypeCode === currentCode.value)?.node ?? null
})

function depthClass(depth: number) {
  return depth > 0 ? `dict-type--d${Math.min(depth, 3)}` : ''
}

/* ------------------------------------------------------------------ 字典项 */

const items = ref<DictItem[]>([])
const total = ref(0)
const loading = ref(false)
const itemLoadError = ref(false)
const keyword = ref('')
const page = reactive({ pageNum: 1, pageSize: 10 })

const pagination = computed(() => ({
  current: page.pageNum,
  pageSize: page.pageSize,
  total: total.value,

  pageSizeOptions: ['10', '20', '50'],

  size: 'small' as const
}))


const HAN = /\u4e00-\u9fa5/

async function fetchItems() {
  if (!currentCode.value) {
    items.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const params: DictQuery = {
      dictTypeCode_eq: currentCode.value,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    }
    const query = keyword.value.trim()
    if (query) {
      // 后端 code / name 都是 like 且互 AND：同时传时中文关键词必然 0 条，按字符类型只发一个
      if (HAN.test(query)) {
        params.name = query
      } else {
        params.code = query
      }
    }
    const res = await pageDictItems(params)
    items.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
    itemLoadError.value = false
  } catch (e) {
    items.value = []
    total.value = 0
    itemLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

async function fetchTypes(keepCurrent = true) {
  typeLoading.value = true
  try {
    const res = await listDictTypeTree()
    typeTree.value = res.data ?? []
    typeLoadError.value = false
    const available = flatTypes.value
    if (!available.length) {
      currentCode.value = ''
      items.value = []
      total.value = 0
      return
    }
    const stillExists = available.some(({ node }) => node.dictTypeCode === currentCode.value)
    if (!keepCurrent || !stillExists) {
      const preferred = available.find(({ node }) => node.dictTypeCode === 'MODEL_PROTOCOL')
      currentCode.value = (preferred ?? available[0]).node.dictTypeCode
      keyword.value = ''
      page.pageNum = 1
    }
    await fetchItems()
  } catch (e) {
    typeTree.value = []
    typeLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    typeLoading.value = false
  }
}

function selectType(node: DictTypeNode) {
  if (node.dictTypeCode === currentCode.value) return
  currentCode.value = node.dictTypeCode
  keyword.value = ''
  page.pageNum = 1
  fetchItems()
}

function searchItems() {
  page.pageNum = 1
  fetchItems()
}

function resetSearch() {
  if (!keyword.value) return
  keyword.value = ''
  page.pageNum = 1
  page.pageSize = 10
  fetchItems()
}

function onTableChange(current = 1, pageSize = 20){
  page.pageNum = current ?? 1
  page.pageSize = pageSize ?? 10
  fetchItems()
}

const emptyDescription = computed(() => {
  if (itemLoadError.value) return '字典项暂时取不到，稍后重试'
  if (!currentCode.value) return typeLoadError.value ? '字典类型暂时取不到，稍后重试' : '请先在左侧选择字典类型'
  if (keyword.value) return '没有匹配的字典项，换个关键词再试'
  return '这个类型还没有字典项'
})

function reloadAll() {
  fetchTypes(true)
}

/* ------------------------------------------------------------ 字典类型表单 */

const typeDialogOpen = ref(false)
const typeDialogLoading = ref(false)
const typeEditing = ref<DictTypeNode | null>(null)
const typeFormParentExcluded = ref<Set<string>>(new Set())

const typeForm = reactive({
  dictTypeName: '',
  dictTypeCode: '',
  parentId: '-1',
  sortNum: 0,
  isTree: false,
  delEnabled: false,
  note: ''
})

function collectSubtreeIds(node: DictTypeNode, into: Set<string>) {
  if (node.id !== undefined) into.add(String(node.id))
  node.children?.forEach((child) => collectSubtreeIds(child, into))
}

const typeParentOptions = computed(() => {
  const options: Array<{ label: string; value: string }> = [{ label: '顶级类型', value: '-1' }]
  for (const { node, depth } of flatTypes.value) {
    if (node.id === undefined) continue
    if (typeFormParentExcluded.value.has(String(node.id))) continue
    options.push({ label: `${'　'.repeat(depth)}${node.dictTypeName}`, value: String(node.id) })
  }
  return options
})

function resetTypeForm() {
  typeForm.dictTypeName = ''
  typeForm.dictTypeCode = ''
  typeForm.parentId = '-1'
  typeForm.sortNum = 0
  typeForm.isTree = false
  typeForm.delEnabled = false
  typeForm.note = ''
}

async function openTypeForm(node?: DictTypeNode | null) {
  resetTypeForm()
  typeEditing.value = null
  typeFormParentExcluded.value = new Set()
  if (node && node.id !== undefined) {
    try {
      const res = await getDictType(node.id)
      const detail = res.data ?? node
      typeEditing.value = detail
      typeForm.dictTypeName = detail.dictTypeName ?? ''
      typeForm.dictTypeCode = detail.dictTypeCode ?? node.dictTypeCode
      typeForm.parentId = detail.parentId === undefined || detail.parentId === null || Number(detail.parentId) < 0
        ? '-1'
        : String(detail.parentId)
      typeForm.sortNum = detail.sortNum ?? 0
      typeForm.isTree = Boolean(detail.isTree)
      typeForm.delEnabled = Boolean(detail.delEnabled)
      typeForm.note = detail.note ?? ''
      const excluded = new Set<string>()
      collectSubtreeIds(detail, excluded)
      typeFormParentExcluded.value = excluded
    } catch (e) {
      message.error(getErrorMessage(e))
      return
    }
  } else {
    typeForm.parentId = '-1'
  }
  typeDialogOpen.value = true
}

async function submitType() {
  const name = typeForm.dictTypeName.trim()
  if (!name) {
    message.warning('类型名称不能为空')
    return
  }
  const code = typeForm.dictTypeCode.trim()
  if (!typeEditing.value) {
    if (!code) {
      message.warning('类型编码不能为空')
      return
    }
    if (!/^[A-Za-z][A-Za-z0-9_]{0,49}$/.test(code)) {
      message.warning('类型编码需字母开头，只能包含字母、数字、下划线，最长 50 位')
      return
    }
  }
  typeDialogLoading.value = true
  try {
    const payload: Partial<DictTypeNode> = {
      dictTypeName: name,
      sortNum: Number(typeForm.sortNum) || 0,
      isTree: typeForm.isTree,
      delEnabled: typeForm.delEnabled,
      parentId: typeForm.parentId === '-1' ? -1 : typeForm.parentId,
      note: typeForm.note.trim() || undefined
    }
    if (typeEditing.value) {
      payload.id = typeEditing.value.id
      // 编码不提交：后端改 code 会连带改该类型下所有字典项，误改会打断引用
      await updateDictType(payload)
      message.success('字典类型已更新')
      typeDialogOpen.value = false
      fetchTypes(true)
    } else {
      payload.dictTypeCode = code
      await addDictType(payload)
      message.success('字典类型已创建')
      typeDialogOpen.value = false
      currentCode.value = code
      fetchTypes(true)
    }
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    typeDialogLoading.value = false
  }
}

function confirmRemoveType() {
  const node = currentType.value
  if (!node || node.id === undefined) return
  if (!node.delEnabled) {
    message.warning('该类型没有开启「允许删除」，请先在类型设置里开启再删除')
    return
  }
  confirmAction({
    title: '删除字典类型',
    content: `确认删除「${node.dictTypeName}」？该类型下全部字典项会一并删除，引用它的下拉列表将变空。彻底删除，不可恢复。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteDictTypes(String(node.id))
        message.success('字典类型已删除')
        currentCode.value = ''
        await fetchTypes(false)
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* -------------------------------------------------------------- 字典项表单 */

const itemDialogOpen = ref(false)
const itemDialogLoading = ref(false)
const itemEditing = ref<DictItem | null>(null)
const itemParent = ref<{ parentId: Id | null; dictLevel: number | null }>({ parentId: null, dictLevel: null })

const itemForm = reactive({
  code: '',
  name: '',
  locale: 'zh-CN',
  sortNum: 0,
  note: '',
  isStop: false
})

const localeOptions = ref<Array<{ label: string; value: string }>>([
  { label: '中文', value: 'zh-CN' },
  { label: '英文', value: 'en-US' }
])

async function loadLocaleOptions() {
  try {
    const res = await pageDictItems({ dictTypeCode_eq: 'YYZL', pageNum: 1, pageSize: 50 })
    const list = res.data?.list ?? []
    if (list.length) {
      localeOptions.value = list.map((item) => ({ label: item.name, value: item.code }))
    }
  } catch {
    // 取不到就保留默认中英两项，不阻塞字典管理
  }
}

function resetItemForm() {
  itemForm.code = ''
  itemForm.name = ''
  itemForm.locale = 'zh-CN'
  itemForm.sortNum = 0
  itemForm.note = ''
  itemForm.isStop = false
}

function openItemForm(record?: DictItem) {
  if (!currentCode.value) {
    message.warning('请先选择左侧的字典类型')
    return
  }
  resetItemForm()
  itemEditing.value = null
  itemParent.value = { parentId: null, dictLevel: null }
  if (record) {
    itemEditing.value = record
    itemForm.code = record.code
    itemForm.name = record.name
    itemForm.locale = record.locale || 'zh-CN'
    itemForm.sortNum = record.sortNum ?? 0
    itemForm.note = record.note ?? ''
    itemForm.isStop = Boolean(record.isStop)
    itemParent.value = { parentId: record.parentId ?? null, dictLevel: record.dictLevel ?? null }
  } else {
    const maxSort = items.value.reduce((max, item) => Math.max(max, item.sortNum ?? 0), 0)
    itemForm.sortNum = maxSort + 10
  }
  itemDialogOpen.value = true
}

async function submitItem() {
  const code = itemForm.code.trim()
  const name = itemForm.name.trim()
  if (!code) {
    message.warning('字典编码不能为空')
    return
  }
  if (!/^[A-Za-z0-9._:-]{1,64}$/.test(code)) {
    message.warning('字典编码只能包含字母、数字、点、下划线、冒号、短横线，最长 64 位')
    return
  }
  if (!name) {
    message.warning('字典名称不能为空')
    return
  }
  if (!currentCode.value) return
  itemDialogLoading.value = true
  try {
    const payload: DictItem = {
      dictTypeCode: currentCode.value,
      code,
      name,
      locale: itemForm.locale,
      sortNum: Number(itemForm.sortNum) || 0,
      note: itemForm.note.trim() || undefined,
      isStop: itemForm.isStop,
      // 后端 updateById 会把 null 一起写回，parentId 丢了该条就会从顶级列表里消失
      parentId: itemParent.value.parentId ?? -1,
      dictLevel: itemParent.value.dictLevel ?? undefined
    }
    if (itemEditing.value) {
      payload.id = itemEditing.value.id
      await saveDict(payload)
      message.success('字典项已更新')
    } else {
      await saveDict(payload)
      message.success('字典项已创建')
    }
    itemDialogOpen.value = false
    fetchItems()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    itemDialogLoading.value = false
  }
}

function toggleStop(record: DictItem) {
  if (record.id === undefined) return
  const next = !record.isStop
  confirmAction({
    title: next ? '停用字典项' : '启用字典项',
    content: next
      ? `停用后「${record.name}」不再出现在下拉列表，历史数据不受影响。`
      : `启用后「${record.name}」会重新出现在下拉列表。`,
    okText: next ? '停用' : '启用',
    okType: next ? 'danger' : 'primary',
    async onOk() {
      try {
        await stopDict(record.id as Id, next)
        message.success(next ? '字典项已停用' : '字典项已启用')
        fetchItems()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function confirmRemoveItem(record: DictItem) {
  if (record.id === undefined) return
  confirmAction({
    title: '删除字典项',
    content: `确认删除「${record.name}」？删除后使用该编码的配置会取不到值。彻底删除，不可恢复。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteDicts(String(record.id))
        message.success('字典项已删除')
        if (items.value.length === 1 && page.pageNum > 1) page.pageNum -= 1
        fetchItems()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function localeLabel(record: DictItem) {
  if (record.params?.locale) return record.params.locale
  const code = record.locale || ''
  if (!code) return '—'
  return localeOptions.value.find((option) => option.value === code)?.label ?? code
}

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
