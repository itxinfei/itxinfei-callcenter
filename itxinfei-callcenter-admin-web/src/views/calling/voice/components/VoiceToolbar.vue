<script setup lang="ts">
import { ref } from 'vue'
import { Filter, Headset, Plus, QuestionFilled, Refresh } from '@element-plus/icons-vue'
import { VOICE_PURPOSE_OPTIONS } from '@/apis/voice'
import { useViewport } from '@/composables/useViewport'

const props = defineProps<{
  query: {
    name: string
    purpose: number | undefined
    enabled: boolean | undefined
    pageNum: number
    pageSize: number
  }
}>()

const emit = defineEmits<{
  (e: 'search'): void
  (e: 'reset'): void
  (e: 'synth'): void
  (e: 'batch'): void
  (e: 'create'): void
}>()

/* 手机端筛选默认收起，首屏优先露出语音列表 */
const filtersOpen = ref(false)
const { isMobile } = useViewport()
</script>

<template>
  <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <el-tooltip content="语音文件只登记元数据，音频本体存放在文件服务（fileId 对应 tb_resource_file）。放音链路按用途取用：排队音给队列、转坐席音给转接提示、IVR 放音给流程节点。">
            <el-button v-if="!isMobile" link aria-label="语音文件说明">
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
            <span class="xf-field__label">文件名称</span>
            <el-input class="xf-w-160" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">用途</span>
            <el-select class="xf-w-130"
 v-model="query.purpose"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启用</span>
            <el-select class="xf-w-120"
 v-model="query.enabled"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in [
                { label: '启用', value: true },
                { label: '停用', value: false }
              ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button v-if="!isMobile || filtersOpen" type="primary" @click="emit('search')">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="emit('reset')">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button @click="emit('synth')">
            <Headset />
            {{ isMobile ? '合成' : 'TTS 合成' }}
          </el-button>
          <el-button @click="emit('batch')">{{ isMobile ? '批量' : '批量合成' }}</el-button>
          <el-button type="primary" @click="emit('create')">
            <Plus />
            {{ isMobile ? '新建' : '新建语音文件' }}
          </el-button>
        </div>
      </div>
</template>

<style scoped lang="less">
.toolbar {
  display: flex;
  align-items: center;
gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);

  &__right {
    margin-left: auto;
  }
}
</style>
