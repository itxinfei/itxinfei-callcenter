<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  Plus,
  Refresh
} from '@element-plus/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  addParam,
  deleteParams,
  getParam,
  pageParams,
  updateParam,
  type SystemParam
} from '@/apis/systemParam'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
const loading = ref(false)
/** 接口失败不当作「还没有参数」 */
const loadError = ref(false)
const list = ref<SystemParam[]>([])
const total = ref(0)
const query = reactive({
  code: '',
  name: '',
  value: '',
  pageNum: 1,
  pageSize: 20
})

/* 列宽预算：1280 视口侧栏展开时内容区约 940px，六列合计 886 <= 它 */
const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))

const hasFilter = computed(
  () =>
    Boolean(query.code.trim()) ||
    Boolean(query.name.trim()) ||
    Boolean(query.value.trim())
)

const emptyText = computed(() =>
  loadError.value
    ? '系统参数暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有参数，换个条件再试'
      : '还没有系统参数，新增一条给代码读取'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageParams({
      ...query,
      code: query.code.trim() || undefined,
      name: query.name.trim() || undefined,
      value: query.value.trim() || undefined
    })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.code = ''
  query.name = ''
  query.value = ''
  query.pageNum = 1
  fetchList()
}

function onTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

/* ------------------------------------------------------------------ 新增 / 编辑 */

const formOpen = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  code: '',
  name: '',
  value: '',
  note: ''
})

function openCreate() {
  editingId.value = null
  form.code = ''
  form.name = ''
  form.value = ''
  form.note = ''
  formOpen.value = true
}

async function openEdit(record: SystemParam) {
  try {
    const res = await getParam(record.id as Id)
    const detail: SystemParam = res.data
    editingId.value = record.id ?? null
    form.code = detail.code ?? ''
    form.name = detail.name ?? ''
    form.value = detail.value ?? ''
    form.note = detail.note ?? ''
    formOpen.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

watch(
  () => formOpen.value,
  (value) => {
    if (!value) return
    if (editingId.value === null) {
      form.code = ''
      form.name = ''
      form.value = ''
      form.note = ''
    }
  }
)

function validateForm() {
  if (!form.code.trim()) return '请填写参数编码'
  if (!form.name.trim()) return '请填写参数名称'
  if (!form.value.trim()) return '请填写参数值'
  return ''
}

async function submitForm() {
  const error = validateForm()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      value: form.value.trim(),
      note: form.note.trim() || undefined
    }
    if (editingId.value === null) {
      await addParam(payload)
      message.success('参数已保存')
    } else {
      await updateParam({ ...payload, id: editingId.value })
      message.success('参数已更新，代码下次读取即生效')
    }
    formOpen.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: SystemParam) {
  confirmAction({
    title: '删除系统参数',
    content: `确认删除「${record.name}」？删除后不再显示，代码按 ${record.code} 读取会拿到空值；库内记录保留。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteParams(String(record.id))
        message.success('参数已删除')
        if (list.value.length === 1 && query.pageNum > 1) {
          query.pageNum -= 1
        }
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">编码</span>
          <el-input class="xf-w-150" v-model="query.code" clearable placeholder="精确匹配" />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">名称</span>
          <el-input class="xf-w-150" v-model="query.name" clearable placeholder="精确匹配" />
        </div>
        <div class="xf-field">
          <span class="xf-field__label">值</span>
          <el-input class="xf-w-150" v-model="query.value" clearable placeholder="精确匹配" />
        </div>
        <el-button type="primary" @click="search">
          <Refresh />
          查询
        </el-button>
        <el-button @click="resetQuery">重置</el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新增' : '新增参数' }}
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column prop="code" label="参数编码" width="210" show-overflow-tooltip>
        </el-table-column>
        <el-table-column prop="name" label="参数名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column prop="value" label="参数值" show-overflow-tooltip>
        </el-table-column>
        <el-table-column prop="note" label="备注" width="170" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.note || '—' }}
        </template>
        </el-table-column>
        <el-table-column label="操作" width="126">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新增参数</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="onTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title" :title="item.code">{{ item.code }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <span>名称</span>
                <b>{{ item.name }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>值</span>
                <b class="param-value">{{ item.value }}</b>
              </div>
              <div class="xf-mcard__row">
                <span>备注</span>
                <b>{{ item.note || '—' }}</b>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <el-dialog
 v-model="formOpen"
      :title="editingId === null ? '新增系统参数' : '编辑系统参数'"
 width="480px"
 destroy-on-close
      
    >
      <el-form label-position="top">
        <el-form-item label="参数编码" required>
          <el-input
 v-model="form.code"
            :disabled="editingId !== null"
 placeholder="如 ITXINFEI_CALLCENTER_IS_REGISTER"
 clearable
          />
          <div class="form-hint">代码按编码读取，改名等于换了个参数，建议只新增不改名。</div>
        </el-form-item>
        <el-form-item label="参数名称" required>
          <el-input v-model="form.name" placeholder="页面上展示的名字" clearable />
        </el-form-item>
        <el-form-item label="参数值" required>
          <el-input v-model="form.value" placeholder="如 true / 123456" clearable />
        </el-form-item>
        <el-form-item label="备注">
          <el-input type="textarea"
 v-model="form.note"
            :autosize="{ minRows: 2, maxRows: 4 }"
 placeholder="这个参数控制什么"
          />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="formOpen = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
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

.form-hint {
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.param-value {
  word-break: break-all;
  text-align: right;
}
</style>
