<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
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
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()
/** 页面是「左栏字典类型 300 + 右侧字典项表」：七列合计 940，左栏让不开，视口要到 1520 才放得下 */
const { isMobile: isNarrowTable } = useViewport(1520)

/* ------------------------------------------------------------------ 类型树 */

const typeTree = ref<DictTypeNode[]>([])
const typeLoading = ref(false)
const typeLoadError = ref(false)
const typeKeyword = ref('')
const currentCode = ref('')

interface FlatType {
  node: DictTypeNode
  depth: number
}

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
  fetchItems()
}

function onTableChange(current = 1, pageSize = 20){
  page.pageNum = current ?? 1
  page.pageSize = pageSize ?? 10
  fetchItems()
}

function handleMobilePage(target: number) {
  page.pageNum = target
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
        <aside class="dict-types">
          <header class="dict-types__head">
            <div>
              <p class="dict-types__title">字典类型</p>
              <p class="dict-types__hint">{{ flatTypes.length }} 个类型 · {{ visibleTypes.length }} 个可见</p>
            </div>
            <el-tooltip content="新增字典类型">
              <el-button v-permission="'SYSTEM_DICT_TYPE_ADD'" type="text" @click="openTypeForm()">
                <Plus />
              </el-button>
            </el-tooltip>
          </header>

          <el-input v-model="typeKeyword" clearable placeholder="搜索类型名称或编码" class="dict-types__search">
            <template #prefix>
              <Search />
            </template>
          </el-input>

          <div class="dict-types__list">
            <p v-if="typeLoading" class="dict-types__loading">加载中…</p>
            <button
 v-for="entry in visibleTypes"
              :key="String(entry.node.id ?? entry.node.dictTypeCode)"
 type="button"
 class="dict-type"
              :class="[depthClass(entry.depth), { 'dict-type--active': entry.node.dictTypeCode === currentCode }]"
              @click="selectType(entry.node)"
            >
              <span class="dict-type__name">{{ entry.node.dictTypeName || entry.node.dictTypeCode }}</span>
              <span class="dict-type__code">{{ entry.node.dictTypeCode }}</span>
            </button>
            <EmptyState
 v-if="!typeLoading && !visibleTypes.length"
 compact
              :description="
 typeLoadError
                  ? '字典类型取不到，稍后重试'
                  : typeKeyword
                    ? '没有匹配的字典类型，换个关键词再试'
                    : '还没有字典类型'
              "
            >
              <template #action>
                <a v-if="typeLoadError" @click="fetchTypes(true)">重新加载</a>
                <a v-else-if="typeKeyword" @click="typeKeyword = ''">清空搜索</a>
              </template>
            </EmptyState>
          </div>
        </aside>

        <section class="dict-items">
          <header class="dict-head">
            <div class="dict-head__info">
              <div class="dict-head__line">
                <span class="dict-head__title">{{ currentType?.dictTypeName || '未选择字典类型' }}</span>
                <span v-if="currentCode" class="dict-head__code">{{ currentCode }}</span>
              </div>
              <p class="dict-head__sub">
                {{ currentType?.note || '左侧选类型，右侧管理该类型下的字典项' }}
                <span v-if="currentCode">· 共 {{ total }} 项</span>
              </p>
            </div>
            <div class="dict-head__actions">
              <el-tooltip :content="currentType && !currentType.delEnabled ? '该类型未开启「允许删除」，在编辑类型里开启后才能删' : ''">
                <el-button
 v-permission="'SYSTEM_DICT_TYPE_DELETE'"
 danger
                  :disabled="!currentType || !currentType.delEnabled"
                  @click="confirmRemoveType()"
                >
                  删除类型
                </el-button>
              </el-tooltip>
              <el-button v-permission="'SYSTEM_DICT_TYPE_UPDATE'" :disabled="!currentType" @click="openTypeForm(currentType)">
                编辑类型
              </el-button>
              <el-button v-permission="'SYSTEM_DICT_SAVE'" type="primary" :disabled="!currentCode" @click="openItemForm()">
                <Plus />
                新增字典项
              </el-button>
            </div>
          </header>

          <div class="dict-filters">
            <el-input
 v-model="keyword"
 clearable
 placeholder="搜索编码或名称：英文搜编码，中文搜名称"
 class="dict-filters__input"
              @keyup.enter
            >
              <template #prefix>
                <Search />
              </template>
            </el-input>
            <el-button @click="searchItems">查询</el-button>
            <el-button :disabled="!keyword" @click="resetSearch">重置</el-button>
          </div>

          <el-table v-if="!isMobile" :data="items" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="code" label="字典编码" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="name" label="字典名称" width="170" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="语言" width="90">
        <template #default="{ row }">
        {{ localeLabel(row as DictItem) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="160">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_DICT_SAVE'" @click="openItemForm(row as DictItem)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 v-permission="'SYSTEM_DICT_STOP'"
 key="stop"
        @click="toggleStop(row as DictItem)"
        >
        <span :class="{ 'danger-link': !row.isStop }">{{ row.isStop ? '启用' : '停用' }}</span>
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_DICT_DELETE'" class="danger-link" @click="confirmRemoveItem(row as DictItem)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="code" label="字典编码" width="230" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="字典名称" width="260" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="语言" width="100">
        <template #default="{ row }">
        {{ localeLabel(row as DictItem) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="sortNum" label="排序" width="80" align="right">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态" width="100">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.isStop ? 'default' : 'green')">
        {{ row.isStop ? '停用' : '启用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="note" label="备注" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_DICT_SAVE'" @click="openItemForm(row as DictItem)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 v-permission="'SYSTEM_DICT_STOP'"
 key="stop"
        @click="toggleStop(row as DictItem)"
        >
        <span :class="{ 'danger-link': !row.isStop }">{{ row.isStop ? '启用' : '停用' }}</span>
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_DICT_DELETE'" class="danger-link" @click="confirmRemoveItem(row as DictItem)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyDescription">
        <template #action>
        <a v-if="itemLoadError" @click="fetchItems">重新加载</a>
        <a v-else-if="keyword" @click="resetSearch">清空搜索</a>
        <a v-else-if="currentCode" v-permission="'SYSTEM_DICT_SAVE'" @click="openItemForm()">新增第一条字典项</a>
        </template>
        </EmptyState>
        </template>
      </el-table>
          <el-pagination
            :current-page="pagination.current"
            :page-size="pagination.pageSize"
            :total="pagination.total"
            :page-sizes="[10, 20, 50]"
 layout="total, sizes, prev, pager, next"
 size="small"
            @change="onTableChange"
          />

          <template v-if="isMobile">
            <MobileCardList :items="items" :loading="loading" :empty-description="emptyDescription">
              <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.name }}</div>
                    <div class="xf-mcard__sub">{{ item.code }}</div>
                  </div>
                  <el-tag :type="xfTagType(item.isStop ? 'default' : 'green')">
                    {{ item.isStop ? '停用' : '启用' }}
                  </el-tag>
                </div>
                <div class="xf-mcard__rows">
                  <div class="xf-mcard__row">
                    <label>语言</label>
                    <span>{{ localeLabel(item) }}</span>
                  </div>
                  <div class="xf-mcard__row">
                    <label>排序</label>
                    <span>{{ item.sortNum ?? 0 }}</span>
                  </div>
                  <div v-if="item.note" class="xf-mcard__row xf-mcard__row--full">
                    <label>备注</label>
                    <span>{{ item.note }}</span>
                  </div>
                </div>
                <div class="xf-mcard__actions">
                  <a v-permission="'SYSTEM_DICT_SAVE'" @click="openItemForm(item)">编辑</a>
                  <el-dropdown trigger="click" placement="top-end">
                    <a @click.prevent>更多</a>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item v-permission="'SYSTEM_DICT_STOP'" key="stop" @click="toggleStop(item)">
                          <span :class="{ 'danger-link': !item.isStop }">{{ item.isStop ? '启用' : '停用' }}</span>
                        </el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                  <a v-permission="'SYSTEM_DICT_DELETE'" class="danger-link" @click="confirmRemoveItem(item)">删除</a>
                </div>
              </template>
            </MobileCardList>
            <MobilePager
              :page-num="page.pageNum"
              :page-size="page.pageSize"
              :total="total"
 unit="项"
              @change="handleMobilePage"
            />
          </template>
        </section>
      </div>
    </div>

    <el-dialog
 v-model="typeDialogOpen"
      :title="typeEditing ? '编辑字典类型' : '新建字典类型'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="类型名称" required>
              <el-input v-model="typeForm.dictTypeName" :maxlength="50" placeholder="例如：模型接入协议" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="类型编码" required>
              <el-input
 v-model="typeForm.dictTypeCode"
                :maxlength="50"
                :disabled="Boolean(typeEditing)"
 placeholder="例如：MODEL_PROTOCOL"
              />
              <p v-if="typeEditing" class="form-hint">编码创建后不可改：改编码会连带改写该类型下所有字典项</p>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上级类型">
              <el-select v-model="typeForm.parentId"  filterable  >
<el-option v-for="(opt, optIdx) in typeParentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="排序">
              <el-input-number v-model="typeForm.sortNum" class="xf-w-full" :min="0" :max="9999" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="树形结构">
              <el-switch v-model="typeForm.isTree" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="允许删除">
              <el-switch v-model="typeForm.delEnabled" />
              <p class="form-hint">关闭后本页与后端都会拒绝删除该类型</p>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="备注">
              <el-input v-model="typeForm.note" :maxlength="200" placeholder="这个类型给谁用、在哪用" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="typeDialogOpen = false">取消</el-button>
          <el-button type="primary" :loading="typeDialogLoading" @click="submitType">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="itemDialogOpen"
      :title="itemEditing ? '编辑字典项' : '新增字典项'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="字典编码" required>
              <el-input v-model="itemForm.code" :maxlength="64" :disabled="Boolean(itemEditing)" placeholder="例如：openai-chat" />
              <p class="form-hint">
                归属类型 {{ currentCode || '—' }}，同一类型下编码唯一
              </p>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字典名称" required>
              <el-input v-model="itemForm.name" :maxlength="100" placeholder="下拉里显示的文字" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="语言">
              <el-select v-model="itemForm.locale"  >
<el-option v-for="(opt, optIdx) in localeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="排序">
              <el-input-number v-model="itemForm.sortNum" class="xf-w-full" :min="0" :max="9999" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="状态">
              <el-switch v-model="itemForm.isStop" active-text="停用" inactive-text="启用" inline-prompt />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="itemForm.note" :maxlength="200" placeholder="选填，说明这个值的用途或注意事项" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="itemDialogOpen = false">取消</el-button>
          <el-button type="primary" :loading="itemDialogLoading" @click="submitItem">保存</el-button>
        </template>
</el-dialog>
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

.dict-types {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap-md);
  border-right: 1px solid var(--xf-border);
  background: var(--xf-surface);
}

.dict-types__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.dict-types__title {
  margin: 0;
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
}

.dict-types__hint {
  margin: var(--xf-gap-2xs) 0 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.dict-types__search {
  width: 100%;
}

.dict-types__list {
  flex: 1;
  min-height: 0;
  max-height: 560px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  margin: 0;
  padding-right: var(--xf-gap-2xs);
}

.dict-types__loading {
  margin: 0;
  padding: var(--xf-gap-xs) var(--xf-gap);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.dict-type {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--xf-gap-2xs);
  width: 100%;
  padding: var(--xf-gap-xs) var(--xf-gap);
  border: 1px solid transparent;
  border-radius: var(--xf-radius-sm);
  background: transparent;
  text-align: left;
  cursor: pointer;
  color: var(--xf-text-1);

  &:hover {
    background: var(--xf-primary-tint);
  }
}

.dict-type--d1 {
  padding-left: calc(var(--xf-gap-lg) + var(--xf-gap-xs));
}

.dict-type--d2 {
  padding-left: calc(var(--xf-gap-xl) + var(--xf-gap));
}

.dict-type--d3 {
  padding-left: calc(var(--xf-gap-xl) + var(--xf-gap-lg));
}

.dict-type--active {
  background: var(--xf-primary-tint);
  border-color: var(--xf-primary);
}

.dict-type__name {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  line-height: 18px;
}

.dict-type__code {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-3);
}

.dict-items {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
  padding: var(--xf-gap-md) var(--xf-gap-lg) var(--xf-gap-lg);
  min-width: 0;
}

.dict-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--xf-gap);
  flex-wrap: wrap;
}

.dict-head__info {
  min-width: 0;
}

.dict-head__line {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.dict-head__title {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.dict-head__code {
  padding: 0 var(--xf-gap-xs);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-xs);
  background: var(--xf-bg);
  font-size: var(--xf-font-xs);
  line-height: 20px;
  color: var(--xf-text-2);
}

.dict-head__sub {
  margin: var(--xf-gap-2xs) 0 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.dict-head__actions {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.dict-filters {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.dict-filters__input {
  flex: 0 1 300px;
  min-width: 220px;
}

.form-hint {
  margin: var(--xf-gap-2xs) 0 0;
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-3);
}

.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

@media (max-width: 1200px) {
  .dict-layout {
    grid-template-columns: minmax(0, 1fr);
    min-height: 0;
  }

  .dict-types {
    border-right: 0;
    border-bottom: 1px solid var(--xf-border);
  }

  .dict-types__list {
    flex-direction: row;
    flex-wrap: nowrap;
    gap: var(--xf-gap-xs);
    max-height: none;
    overflow-x: auto;
    overflow-y: hidden;
    padding-bottom: var(--xf-gap-xs);
  }

  .dict-type {
    flex: 0 0 auto;
    width: auto;
    flex-direction: row;
    align-items: center;
    gap: var(--xf-gap-xs);
    padding: var(--xf-gap-xs) var(--xf-gap);
    white-space: nowrap;
  }

  .dict-type--d1,
  .dict-type--d2,
  .dict-type--d3 {
    padding-left: var(--xf-gap);
  }

  .dict-type__code {
    display: none;
  }

  .dict-items {
    padding: var(--xf-gap-md);
  }

  .dict-filters__input {
    flex: 1 1 100%;
  }
}
</style>
