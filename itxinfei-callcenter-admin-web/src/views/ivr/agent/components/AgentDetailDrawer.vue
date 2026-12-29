<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { getAgent, type AgentDetail, type AgentRow } from '@/apis/agent'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import { xfTagType } from '@/consts/status'

/* 弹层统一 open + update:open；详情拉取收在抽屉内部，父页只管开关 */
const open = defineModel<boolean>('open', { required: true })

defineProps<{
  isMobile: boolean
}>()

const detailLoading = ref(false)
const detail = ref<AgentDetail | null>(null)

defineExpose({ openDetail })

async function openDetail(record: AgentRow) {
  if (!record.id) return
  open.value = true
  detailLoading.value = true
  detail.value = null
  try {
    const res = await getAgent(record.id)
    detail.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    detailLoading.value = false
  }
}

function prettyParams(params?: Record<string, unknown> | null) {
  if (!params || !Object.keys(params).length) return '—'
  return JSON.stringify(params, null, 2)
}
</script>

<template>
    <el-drawer v-model="open" title="智能体配置" :size="isMobile ? '100%' : 640">
      <div class="xf-spin-box"  v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions border :column="1" size="small">
            <el-descriptions-item label="名称">{{ detail.name }}</el-descriptions-item>
            <el-descriptions-item label="厂商 / 模型">{{ detail.provider }} / {{ detail.model || '—' }}</el-descriptions-item>
            <el-descriptions-item label="音色">{{ detail.voice || '模型默认' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="xfTagType(detail.status ? 'green' : 'default')">{{ detail.status ? '启用' : '停用' }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="开场语">{{ detail.greeting || '模型先开口' }}</el-descriptions-item>
            <el-descriptions-item label="系统提示词">
              <pre class="pre">{{ detail.instructions || '—' }}</pre>
            </el-descriptions-item>
            <el-descriptions-item label="断句参数">
 VAD {{ detail.turnDetectionThreshold ?? 0.5 }}，静音 {{ detail.silenceDurationMs ?? 800 }}ms，
              静默引导 {{ detail.idleTimeoutMs ?? '未启用' }}{{ detail.idleTimeoutMs ? 'ms' : '' }}
            </el-descriptions-item>
            <el-descriptions-item label="模型参数">
              <pre class="pre">{{ prettyParams(detail.modelParams) }}</pre>
            </el-descriptions-item>
          </el-descriptions>

          <div class="section-title">技能（{{ detail.skills?.length ?? 0 }}）</div>
          <EmptyState v-if="!detail.skills?.length" compact description="未配置技能" />
          <ul v-else class="xf-plain-list">
            <li v-for="(item, idx) in detail.skills" :key="idx" class="xf-plain-list__item">
              <div class="xf-plain-list__main">
                <div class="xf-plain-list__title">{{ item.skillName }}</div>
                <div class="xf-plain-list__desc">{{ item.description || '—' }}</div>
              </div>
              <el-tag :type="xfTagType(item.enabled ? 'green' : 'default')">{{ item.enabled ? '启用' : '停用' }}</el-tag>
            </li>
          </ul>

          <div class="section-title">知识库（{{ detail.knowledges?.length ?? 0 }}）</div>
          <EmptyState v-if="!detail.knowledges?.length" compact description="未配置知识库" />
          <ul v-else class="xf-plain-list">
            <li v-for="(item, idx) in detail.knowledges" :key="idx" class="xf-plain-list__item">
              <div class="xf-plain-list__main">
                <div class="xf-plain-list__title">{{ item.name }}</div>
                <div class="xf-plain-list__desc">{{ item.code }} · {{ item.description || '—' }}</div>
              </div>
              <el-tag :type="xfTagType(item.enabled ? 'green' : 'default')">{{ item.enabled ? '启用' : '停用' }}</el-tag>
            </li>
          </ul>
        </template>
        <EmptyState v-else-if="!detailLoading" compact description="未取到配置" />
      </div>
    </el-drawer>
</template>

<style scoped lang="less">
.section-title {
  margin: var(--xf-gap-lg) 0 var(--xf-gap);
  font-size: var(--xf-font);
  font-weight: 600;
  color: var(--xf-text-1);
}

.pre {
  margin: 0;
  font-family: 'SFMono-Regular', Consolas, monospace;
  font-size: var(--xf-font-xs);
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
