<script setup lang="ts">
import { ref } from 'vue'
import { Filter, Lightning, Plus, QuestionFilled, Refresh, Search, Setting } from '@element-plus/icons-vue'
import { QUALITY_LEVEL_OPTIONS } from '@/apis/quality'
import type { QualityListQuery } from './quality-shared'

const props = defineProps<{
  /** 父页持有的筛选条件，按引用双向绑定 */
  query: QualityListQuery
  isMobile: boolean
}>()

const emit = defineEmits<{
  search: []
  reset: []
  appeals: []
  auto: []
  setting: []
  create: []
}>()

/* 手机端筛选默认收起，首屏优先露出质检列表 */
const filtersOpen = ref(false)
</script>

<template>
  <div class="toolbar">
    <span v-if="!isMobile" class="xf-help">
      <el-tooltip content="质检按固定五项打分（各 0-20 分）：服务态度、业务准确、沟通规范、情绪控制、信息记录。总分由服务端求和，≥90 优秀、70-89 合格、<70 待改进；一通电话只保留一条有效记录。">
        <el-button link circle aria-label="质检说明">
          <QuestionFilled />
        </el-button>
      </el-tooltip>
    </span>
    <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
      <Filter />
      {{ filtersOpen ? '收起' : '筛选' }}
    </el-button>
    <template v-if="!isMobile || filtersOpen">
      <div class="xf-field">
        <span class="xf-field__label">通话记录ID</span>
        <el-input v-model="query.callId" class="xf-w-110" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">分机号</span>
        <el-input v-model="query.extension" class="xf-w-80" clearable placeholder="全部" />
      </div>
      <div class="xf-field">
        <span class="xf-field__label">等级</span>
        <el-select v-model="query.level" class="xf-w-80" clearable placeholder="全部">
          <el-option v-for="(opt, optIdx) in QUALITY_LEVEL_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
      <div class="xf-field">
        <span class="xf-field__label">质检人</span>
        <el-input v-model="query.inspector" class="xf-w-80" clearable placeholder="全部" />
      </div>
    </template>
    <div class="toolbar__right">
      <el-button v-if="!isMobile || filtersOpen" type="primary" @click="emit('search')">
        <Search />
        查询
      </el-button>
      <el-button v-if="!isMobile || filtersOpen" @click="emit('reset')">
        <Refresh />
        重置
      </el-button>
      <el-button :aria-label="isMobile ? '申诉记录' : undefined" @click="emit('appeals')">
        <span v-if="!isMobile">申诉记录</span>
        <span v-else>申诉</span>
      </el-button>
      <el-button :aria-label="isMobile ? 'AI 质检' : undefined" @click="emit('auto')">
        <Lightning />
        <span v-if="!isMobile">AI 质检</span>
      </el-button>
      <!-- 设置入口手机端也要有：评分规则、模型、门槛都靠这个弹窗改 -->
      <el-tooltip :content="isMobile ? '' : '质检设置'">
        <el-button aria-label="质检设置" @click="emit('setting')">
          <Setting />
        </el-button>
      </el-tooltip>
      <el-button type="primary" @click="emit('create')">
        <Plus />
        {{ isMobile ? '新建' : '新建质检' }}
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
@import './quality-filter.less';
</style>
