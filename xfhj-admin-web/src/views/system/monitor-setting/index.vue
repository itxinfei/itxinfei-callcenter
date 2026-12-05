<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import { ReloadOutlined, SaveOutlined } from '@ant-design/icons-vue'
import { confirmAction } from '@/utils/confirm'
import {
  deleteMonitorSetup,
  getMonitorSetup,
  listMonitorParams,
  listMonitorServers,
  listMonitorTree,
  MONITOR_METHOD_OPTIONS,
  MONITOR_PARAM_TYPES,
  saveMonitorParams,
  saveMonitorSetup,
  type MonitorParam,
  type MonitorServer,
  type MonitorTreeNode
} from '@/apis/monitorSetting'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()

const servers = ref<MonitorServer[]>([])
const serverLoading = ref(false)
const serverError = ref(false)
const currentServer = ref('')

const tree = ref<MonitorTreeNode[]>([])
const treeLoading = ref(false)
const treeError = ref(false)
/** 选中的接口节点：分组名 + 路径 */
const selected = ref<{ tag: string; path: string } | null>(null)

const setupLoading = ref(false)
const setupSaving = ref(false)
const setup = reactive({
  id: null as Id | null,
  method: 'GET',
  isMonitor: 1,
  code: '',
  execJs: ''
})

const params = ref<MonitorParam[]>([])
const paramsLoading = ref(false)
const paramsDirty = ref(false)

const paramColumns = [
  { title: '类型', key: 'type', width: 120 },
  { title: '名称', key: 'name' },
  { title: '值', key: 'value' },
  { title: '操作', key: 'action', width: 76 }
]

/**
 * a-tree 需要 title/key 字段，接口返回的是 name/children，这里做一次映射并保留原始节点。
 * <br/>
 * 树层级固定为 服务 → 分组(tag) → 请求方式(method) → 接口路径(叶子)。
 */
interface TreeItem {
  title: string
  key: string
  /** 该节点所属分组，叶子用它回传后端 */
  tag: string
  raw: MonitorTreeNode
  children?: TreeItem[]
}

function mapTree(nodes: MonitorTreeNode[], prefix: string, tag = ''): TreeItem[] {
  return nodes.map((node, index) => {
    const key = `${prefix}${node.name}/${index}`
    const ownTag = tag || node.name
    return {
      title: node.name,
      key,
      tag: ownTag,
      raw: node,
      children: node.children?.length ? mapTree(node.children, `${key}-`, ownTag) : undefined
    }
  })
}

const treeData = computed<TreeItem[]>(() => {
  const service = tree.value[0]
  if (!service) return []
  return [
    {
      title: service.name,
      key: `service/${service.name}`,
      tag: '',
      raw: service,
      children: mapTree(service.children ?? [], `${service.name}/`)
    }
  ]
})

const treeEmptyText = computed(() =>
  treeError.value ? '接口树暂时取不到，稍后重试' : '这个服务下没有扫到接口'
)

/* ------------------------------------------------------------------ 服务列表 */

async function fetchServers() {
  serverLoading.value = true
  serverError.value = false
  try {
    const res = await listMonitorServers()
    servers.value = res.data ?? []
    if (servers.value.length && !currentServer.value) {
      currentServer.value = servers.value[0].name
    }
  } catch (e) {
    servers.value = []
    serverError.value = true
    message.error(getErrorMessage(e))
  } finally {
    serverLoading.value = false
  }
}

async function fetchTree() {
  if (!currentServer.value) return
  treeLoading.value = true
  treeError.value = false
  selected.value = null
  try {
    // 后端一次返回全部服务的树，这里按当前服务过滤出对应分支
    const res = await listMonitorTree()
    const all = res.data ?? []
    tree.value = all.filter((node) => node.name === currentServer.value)
  } catch (e) {
    tree.value = []
    treeError.value = true
    message.error(getErrorMessage(e))
  } finally {
    treeLoading.value = false
  }
}

function onTreeSelect(_keys: Array<string | number>, info: { node?: { dataRef?: TreeItem } }) {
  const item = info?.node?.dataRef
  if (!item) return
  // 只有叶子才是可选的接口，分组和请求方式层点了只展开
  if ((item.raw.children ?? []).length) return
  if (!currentServer.value) return
  selected.value = { tag: item.tag, path: item.raw.name }
  setup.method = 'GET'
  void loadSetup()
}

/* ------------------------------------------------------------------ 设置表单 */

async function loadSetup() {
  if (!selected.value) return
  setupLoading.value = true
  paramsDirty.value = false
  try {
    const res = await getMonitorSetup({
      server: currentServer.value,
      tag: selected.value.tag,
      path: selected.value.path,
      method: setup.method
    })
    const data = res.data ?? {}
    setup.id = data.id ?? null
    setup.isMonitor = Number(data.isMonitor ?? 1)
    setup.code = data.code ?? ''
    setup.execJs = data.execJs ?? ''
  } catch {
    // 还没保存过设置的接口查不到记录，按空白表单处理而不是整页失败
    setup.id = null
    setup.isMonitor = 1
    setup.code = ''
    setup.execJs = ''
  } finally {
    setupLoading.value = false
  }

  paramsLoading.value = true
  try {
    const res = await listMonitorParams({
      server: currentServer.value,
      path: selected.value.path,
      method: setup.method
    })
    params.value = (res.data ?? []).map((item) => ({ ...item }))
    paramsDirty.value = false
  } catch (e) {
    params.value = []
    message.error(getErrorMessage(e))
  } finally {
    paramsLoading.value = false
  }
}

async function submitSetup() {
  if (!selected.value) return
  setupSaving.value = true
  try {
    const res = await saveMonitorSetup({
      id: setup.id ?? undefined,
      server: currentServer.value,
      path: selected.value.path,
      tag: selected.value.tag,
      method: setup.method,
      isMonitor: Number(setup.isMonitor),
      code: setup.code.trim() || undefined,
      execJs: setup.execJs.trim() || undefined
    })
    setup.id = res.data?.id ?? setup.id
    message.success('监控设置已保存')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    setupSaving.value = false
  }
}

function confirmDeleteSetup() {
  if (!setup.id) {
    message.info('这个接口还没有保存过设置')
    return
  }
  confirmAction({
    title: '删除接口监控设置',
    content: `确认删除「${selected.value?.path}」的监控设置？删除后该接口不再纳入日志监控。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteMonitorSetup(setup.id as Id)
        setup.id = null
        setup.isMonitor = 1
        setup.code = ''
        setup.execJs = ''
        message.success('监控设置已删除')
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

/* ------------------------------------------------------------------ 参数维护 */

function updateParam(index: number, field: keyof MonitorParam, value: unknown) {
  params.value[index] = { ...params.value[index], [field]: value }
  paramsDirty.value = true
}

function addParam() {
  params.value.push({ type: 'query', name: '', value: '' })
  paramsDirty.value = true
}

function removeParam(index: number) {
  params.value.splice(index, 1)
  paramsDirty.value = true
}

async function submitParams() {
  if (!selected.value) return
  const invalid = params.value.some((item) => !String(item.name ?? '').trim())
  if (invalid) {
    message.warning('有参数没填名称，先补全或删掉该行')
    return
  }
  try {
    await saveMonitorParams(
      { server: currentServer.value, path: selected.value.path, method: setup.method },
      params.value.map((item) => ({
        ...item,
        server: currentServer.value,
        path: selected.value?.path,
        method: setup.method
      }))
    )
    paramsDirty.value = false
    message.success('接口参数已保存')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

watch(currentServer, () => {
  void fetchTree()
})

onMounted(() => {
  void fetchServers()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">服务</span>
          <a-select
            class="xf-w-190"
            v-model:value="currentServer"
            :loading="serverLoading"
            placeholder="选择服务"
            :options="servers.map((item) => ({ label: item.name, value: item.name }))"
          />
        </div>
        <a-button @click="fetchServers">
          <ReloadOutlined />
          刷新服务
        </a-button>
        <div class="toolbar__right">
          <span class="hint">改完即对该服务的日志监控生效</span>
        </div>
      </div>

      <div class="monitor-layout">
        <div class="tree-panel">
          <a-spin :spinning="treeLoading">
            <a-tree
              v-if="treeData.length"
              :tree-data="treeData"
              :default-expand-all="!isMobile"
              block-node
              @select="onTreeSelect"
            />
            <EmptyState v-else :description="treeEmptyText">
              <template #action>
                <a-button v-if="treeError" type="link" @click="fetchTree">重新加载</a-button>
              </template>
            </EmptyState>
          </a-spin>
          <div v-if="selected" class="selected-path">
            当前接口：<b>{{ selected.path }}</b>
          </div>
        </div>

        <div class="setup-panel">
          <a-empty v-if="!selected" description="先在左侧选一个接口" />
          <a-spin v-else :spinning="setupLoading">
            <a-form layout="vertical">
              <a-form-item label="请求方式">
                <a-select
                  v-model:value="setup.method"
                  :options="MONITOR_METHOD_OPTIONS.map((item) => ({ label: item, value: item }))"
                  @change="loadSetup"
                />
              </a-form-item>
              <a-form-item label="是否纳入监控">
                <a-radio-group
                  v-model:value="setup.isMonitor"
                  :options="[
                    { label: '监控', value: 1 },
                    { label: '不监控', value: 0 }
                  ]"
                />
              </a-form-item>
              <a-form-item label="正确响应码">
                <a-input
                  v-model:value="setup.code"
                  placeholder="多个用逗号分割，如 200,0"
                  allow-clear
                />
                <div class="form-hint">调用结果状态命中这些码才记成功，留空表示只看是否异常。</div>
              </a-form-item>
              <a-form-item label="JS 处理代码">
                <a-textarea
                  v-model:value="setup.execJs"
                  :auto-size="{ minRows: 3, maxRows: 8 }"
                  placeholder="对响应体做二次判断或加工"
                />
              </a-form-item>
              <a-space>
                <a-button type="primary" :loading="setupSaving" @click="submitSetup">
                  <SaveOutlined />
                  保存设置
                </a-button>
                <a-button danger @click="confirmDeleteSetup">删除设置</a-button>
              </a-space>
            </a-form>

            <a-divider />

            <div class="param-head">
              <span class="param-title">接口参数</span>
              <a-space>
                <a-button size="small" @click="addParam">加一行</a-button>
                <a-button size="small" type="primary" :disabled="!paramsDirty" @click="submitParams">
                  保存参数
                </a-button>
              </a-space>
            </div>
            <a-table
              :columns="paramColumns"
              :data-source="params"
              :loading="paramsLoading"
              :pagination="false"
              :row-key="(_record: MonitorParam, index?: number) => String(index)"
              size="small"
            >
              <template #bodyCell="{ column, index, record }">
                <template v-if="column.key === 'type'">
                  <a-select
                    class="xf-w-100"
                    :value="record.type"
                    :options="MONITOR_PARAM_TYPES"
                    @change="(value: string) => updateParam(index, 'type', value)"
                  />
                </template>
                <template v-else-if="column.key === 'name'">
                  <a-input
                    :value="record.name"
                    allow-clear
                    @change="(event: Event) => updateParam(index, 'name', (event.target as HTMLInputElement).value)"
                  />
                </template>
                <template v-else-if="column.key === 'value'">
                  <a-input
                    :value="record.value"
                    allow-clear
                    @change="(event: Event) => updateParam(index, 'value', (event.target as HTMLInputElement).value)"
                  />
                </template>
                <template v-else-if="column.key === 'action'">
                  <a class="danger-link" @click="removeParam(index)">移除</a>
                </template>
              </template>
              <template #emptyText>
                <span class="hint">还没有参数，点「加一行」补</span>
              </template>
            </a-table>
          </a-spin>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.hint {
  color: var(--xf-text-secondary);
  font-size: var(--xf-font-size-sm);
}

.monitor-layout {
  display: flex;
  gap: var(--xf-space-4);
  align-items: flex-start;

  .tree-panel {
    flex: 0 0 300px;
    min-width: 0;
  }

  .setup-panel {
    flex: 1 1 0;
    width: 0;
    min-width: 0;
  }
}

.selected-path {
  margin-top: var(--xf-space-3);
  word-break: break-all;
}

.form-hint {
  color: var(--xf-text-secondary);
  font-size: var(--xf-font-size-sm);
}

.param-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--xf-space-2);
}

.param-title {
  font-weight: var(--xf-font-weight-medium);
}

.danger-link {
  color: var(--xf-danger);
}

@media (max-width: 1280px) {
  .monitor-layout {
    flex-direction: column;

    .tree-panel,
    .setup-panel {
      width: 100%;
      flex: none;
    }
  }
}
</style>
