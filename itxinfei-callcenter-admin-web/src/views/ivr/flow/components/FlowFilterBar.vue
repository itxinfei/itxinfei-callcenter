<script setup lang="ts">
import { ref } from 'vue'
import { Filter, Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import type { IvrFlowQuery } from '@/apis/ivrFlow'

/* 手机端筛选默认收起，首屏优先露出流程列表；更多筛选项独立开合 */
defineProps<{
  isMobile: boolean
  query: IvrFlowQuery
  search: () => void
  resetQuery: () => void
  openCreate: () => void
}>()

const filtersOpen = ref(false)
const showMore = ref(false)
</script>

<template>
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">编码</span>
            <el-input class="xf-w-140" v-model="query.routeCode" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">名称</span>
            <el-input class="xf-w-150" v-model="query.routeName" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">类型</span>
            <el-select class="xf-w-110" v-model="query.process" clearable placeholder="全部">
              <el-option :value="1">呼入</el-option>
              <el-option :value="2">呼出</el-option>
            </el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">
          <Search />
          查询
        </el-button>
        <el-button v-if="!isMobile" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <el-button v-if="!isMobile" type="link" @click="showMore = !showMore">
          {{ showMore ? '收起筛选' : '更多筛选' }}
        </el-button>
        <div class="toolbar__right">
          <el-tooltip content="IVR 流程按节点编码串联执行：运行期从开始节点的 nextNode 进入，节点里的 nextNode 指向下一节点，填 end 表示流程结束。停用后新呼叫不会再进入该流程。">
            <el-button v-if="!isMobile" type="text" aria-label="IVR 流程说明">
              <QuestionFilled />
            </el-button>
          </el-tooltip>
          <el-button v-permission="'CALL_ROUTER_CREATE'" type="primary" @click="openCreate">
            <Plus />
            新建流程
          </el-button>
        </div>
      </div>

      <div v-if="showMore" class="toolbar">
        <div class="xf-field">
          <span class="xf-field__label">配置</span>
          <el-select class="xf-w-110" v-model="query.type" clearable placeholder="全部">
            <el-option :value="1">主流程</el-option>
            <el-option :value="2">子流程</el-option>
          </el-select>
        </div>
        <div class="xf-field">
          <span class="xf-field__label">状态</span>
          <el-select class="xf-w-100" v-model="query.status" clearable placeholder="全部">
            <el-option :value="true">启用</el-option>
            <el-option :value="false">停用</el-option>
          </el-select>
        </div>
      </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}
</style>
