<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  testKnowledgeRetrieval,
  type KbTestResult,
  type KnowledgeRow
} from '@/apis/knowledge'
import { getErrorMessage } from '@/utils/error'

/* 弹层统一 open + update:open；试搜只读，不通知父页 */
const open = defineModel<boolean>('open', { required: true })

const retLoading = ref(false)
const retTarget = ref<KnowledgeRow | null>(null)
const retQuery = ref('')
const retTop = ref<number | undefined>(undefined)
const retResult = ref<KbTestResult | null>(null)

function openRetrieve(record: KnowledgeRow) {
  retTarget.value = record
  retQuery.value = ''
  retTop.value = undefined
  retResult.value = null
  open.value = true
}

defineExpose({ openRetrieve })

async function submitRetrieve() {
  if (!retTarget.value) return
  if (!retQuery.value.trim()) {
    message.warning('请填写要检索的问题')
    return
  }
  retLoading.value = true
  try {
    const res = await testKnowledgeRetrieval(retTarget.value.id, {
      query: retQuery.value.trim(),
      topNumber: retTop.value
    })
    retResult.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    retLoading.value = false
  }
}
</script>

<template>
    <el-dialog
 v-model="open"
      :title="`检索试搜 · ${retTarget?.name ?? ''}`"
 width="640px"



    >
      <div class="section-tip">
        用当前保存的地址、凭证、检索方式现场调用一次，只验证连通性与命中效果，不会改动任何配置。
      </div>
      <el-form label-position="top">
        <el-form-item label="检索问题" required>
          <el-input type="textarea" v-model="retQuery" :rows="3" placeholder="如 你们门店周末几点关门" />
        </el-form-item>
        <el-form-item label="返回片段数（可选，覆盖知识库配置）">
          <el-input-number class="xf-w-220" v-model="retTop" :min="1" :max="20" placeholder="默认用知识库配置" />
        </el-form-item>
      </el-form>

      <template v-if="retResult">
        <el-alert
 v-if="retResult.error"
 type="error"
 show-icon
 title="检索失败"
          :description="retResult.error"
        />
        <template v-else>
          <el-alert
            :type="retResult.hit ? 'success' : 'warning'"
 show-icon
 :title="retResult.hit ? `命中 ${retResult.chunks.length} 个片段` : '未达到阈值，真实通话会交给模型自答'"
          >
            <template>
              <div class="ret-meta">
                来源 {{ retResult.sourceName }} · {{ retResult.searchMode }} · 阈值 {{ retResult.threshold ?? '—' }} ·
                最高分 {{ retResult.bestScore ?? '无' }} · 耗时 {{ retResult.elapsedMs }}ms
                <div v-if="retResult.note">{{ retResult.note }}</div>
              </div>
            </template>
          </el-alert>
          <div v-if="retResult.chunks.length" class="ret-chunks">
            <div v-for="(chunk, index) in retResult.chunks" :key="index" class="ret-chunk">
              <div class="ret-chunk__head">
                <b>{{ chunk.title || `片段 ${index + 1}` }}</b>
                <span v-if="chunk.score !== null && chunk.score !== undefined">score {{ chunk.score }}</span>
              </div>
              <div class="ret-chunk__body">{{ chunk.content || '（无正文）' }}</div>
            </div>
          </div>
        </template>
      </template>
    <template #footer>
          <el-button @click="open = false">关闭</el-button>
          <el-button type="primary" :loading="retLoading" @click="submitRetrieve">开始检索</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './knowledge-section.less';

.ret-meta {
  font-size: var(--xf-font-xs);
  line-height: 20px;
}

.ret-chunks {
  margin-top: var(--xf-gap);
  max-height: 320px;
  overflow-y: auto;
}

.ret-chunk {
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  padding: var(--xf-gap-xs) var(--xf-gap);
  margin-bottom: var(--xf-gap-xs);
}

.ret-chunk__head {
  display: flex;
  justify-content: space-between;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-1);
}

.ret-chunk__head span {
  color: var(--xf-text-3);
}

.ret-chunk__body {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-2);
  white-space: pre-wrap;
}
</style>
