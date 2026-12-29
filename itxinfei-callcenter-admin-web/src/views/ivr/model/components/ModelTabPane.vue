<script setup lang="ts">
import { ref } from 'vue'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { MODEL_TYPE_OPTIONS, type CallModel } from '@/apis/model'
import type { Id } from '@/apis/types'
import ListPager from '@/components/ListPager.vue'
import { useViewport } from '@/composables/useViewport'
import ModelMobileList from './ModelMobileList.vue'
import ModelTable from './ModelTable.vue'

interface ModelQuery {
  name: string
  provider: string | undefined
  protocol: string | undefined
  type: number | undefined
  pageNum: number
  pageSize: number
}

defineProps<{
  query: ModelQuery
  providerOptions: Array<{ label: string; value: string }>
  protocolOptions: Array<{ label: string; value: string }>
  aiConfigured: boolean
  list: CallModel[]
  loading: boolean
  pagination: { current: number; pageSize: number; total: number }
  emptyText: string
  loadError: boolean
  hasFilter: boolean
  verifyingId: Id | null
  providerLabel: (value?: string) => string
  protocolLabel: (value?: string) => string
  typeLabel: (value?: number | string) => string
  formatTime: (value?: string) => string
  hasPrice: (record: CallModel) => boolean
  priceText: (value?: number | null) => string
  search: () => void
  resetQuery: () => void
  openCreate: () => void
  fetchList: () => void
  onTableChange: (current: number, pageSize: number) => void
  verify: (row: CallModel) => void
  openEdit: (row: CallModel) => void
  confirmRemove: (row: CallModel) => void
}>()

/* 手机端筛选默认收起，首屏优先露出模型列表 */
const filtersOpen = ref(false)
const { isMobile } = useViewport()
</script>

<template>
      <el-tab-pane name="model" label="模型">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">模型</span>
            <el-input class="xf-w-170" v-model="query.name" clearable placeholder="名称，支持模糊" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">厂商</span>
            <el-select
              class="xf-w-130"
              v-model="query.provider"
              clearable
              placeholder="全部"
            >
              <el-option v-for="(opt, optIdx) in providerOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">接入协议</span>
            <el-select
              class="xf-w-150"
              v-model="query.protocol"
              clearable
              placeholder="全部"
            >
              <el-option v-for="(opt, optIdx) in protocolOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">模型类型</span>
            <el-select
              class="xf-w-120"
              v-model="query.type"
              clearable
              placeholder="全部"
            >
              <el-option v-for="(opt, optIdx) in MODEL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
            </el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            {{ isMobile ? '新建' : '新建模型' }}
          </el-button>
        </div>
      </div>

      <el-alert
 type="info"
 show-icon
 title="模型配置决定智能体实时通话用哪个语音大模型。列表不展示 API Key，编辑时才从详情接口读取；智能体页面装配模型时从这里取选项。"
 class="xf-mb-md"
      />

      <el-alert
 v-if="!aiConfigured"
 type="warning"
 show-icon
 title="当前进程未装载大模型客户端"
 description="这里的模型用于实时语音通话；而意图识别、情绪分析、槽位抽取走的是 .env.vm 里的 DASHSCOPE_API_KEY。填好 Key 重启后端即自动启用，不填也能正常通话，AI 节点按规则兜底。"
 class="xf-mb-md"
      />

      <ModelTable
        :is-mobile="isMobile"
        :list="list"
        :loading="loading"
        :empty-text="emptyText"
        :load-error="loadError"
        :has-filter="hasFilter"
        :verifying-id="verifyingId"
        :provider-label="providerLabel"
        :protocol-label="protocolLabel"
        :type-label="typeLabel"
        :has-price="hasPrice"
        :price-text="priceText"
        :verify="verify"
        :open-edit="openEdit"
        :confirm-remove="confirmRemove"
        :fetch-list="fetchList"
        :reset-query="resetQuery"
        :open-create="openCreate"
      />

      <ListPager
        :page-num="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        @change="onTableChange"
      />

      <ModelMobileList
        :is-mobile="isMobile"
        :list="list"
        :loading="loading"
        :empty-text="emptyText"
        :verifying-id="verifyingId"
        :provider-label="providerLabel"
        :protocol-label="protocolLabel"
        :format-time="formatTime"
        :has-price="hasPrice"
        :price-text="priceText"
        :verify="verify"
        :open-edit="openEdit"
        :confirm-remove="confirmRemove"
      />
        </el-tab-pane>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}
</style>
