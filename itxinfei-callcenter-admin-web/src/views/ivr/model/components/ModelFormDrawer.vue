<script setup lang="ts">
import { computed, toRef } from 'vue'
import { MODEL_PROVIDER_PRESETS, MODEL_TYPE_OPTIONS } from '@/apis/model'
import type { Id } from '@/apis/types'

interface ModelForm {
  name: string
  provider: string
  protocol: string
  type: number | undefined
  model: string
  url: string
  apiKey: string
  /** 额度护栏：null = 继承智能体配置/默认值，0 = 明确不限 */
  maxCallSeconds: number | null
  maxDailySeconds: number | null
  /** 计价：元/千 token，按厂商报价填；null = 未配置，成本记 0 */
  promptPricePer1k: number | null
  completionPricePer1k: number | null
}

const props = defineProps<{
  open: boolean
  editingId: Id | null
  isMobile: boolean
  modelForm: ModelForm
  apiKeyMask: string
  formLoading: boolean
  providerOptions: Array<{ label: string; value: string }>
  protocolOptions: Array<{ label: string; value: string }>
  submit: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const open = toRef(props, 'open')
const editingId = toRef(props, 'editingId')
const isMobile = toRef(props, 'isMobile')
const modelForm = toRef(props, 'modelForm')
const apiKeyMask = toRef(props, 'apiKeyMask')
const formLoading = toRef(props, 'formLoading')
const providerOptions = toRef(props, 'providerOptions')
const protocolOptions = toRef(props, 'protocolOptions')

/** 当前厂商的 OpenAI 兼容预置（未核实的厂商为空，用户自填地址） */
const preset = computed(() => MODEL_PROVIDER_PRESETS[modelForm.value.provider] ?? null)

/**
 * 协议选择的引导文案：国内大多数厂商只提供 OpenAI 兼容的文本接口，
 * 端对端实时协议需要专用网关适配器，所以一律推荐级联。
 */
const protocolHint = computed(() => {
  const value = modelForm.value.protocol
  if (value === 'cascaded') {
    return '文本大模型走上方「模型地址」，ASR/TTS 用系统语音配置；DeepSeek、智谱、Kimi、百川、MiniMax 等 OpenAI 兼容大模型都选这个'
  }
  if (value === 'openai-chat') {
    return '纯文本对话端点：只要求 HTTP Chat Completions 接口，ASR/TTS 仍用系统语音配置；填 ws 实时地址请改选专用协议'
  }
  if (value === 'openai-realtime') {
    return '端对端实时协议，需要对应网关的专用适配器；非该网关的厂商请改用「级联」'
  }
  return '决定运行期用哪个适配器连模型'
})
</script>

<template>
    <el-drawer
      :model-value="open"
      @update:model-value="emit('update:open', $event)"
      :title="editingId ? '编辑模型' : '新建模型'"
      :size="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16" class="xf-model-form-row">
          <el-col :span="12">
            <el-form-item label="模型名称" required>
              <el-input v-model="modelForm.name" placeholder="如 实时多模态-主力" :maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="厂商" required>
              <el-select
                v-model="modelForm.provider"
                filterable
                placeholder="选择或输入厂商标识"
              >
                <el-option v-for="(opt, optIdx) in providerOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="接入协议" required >
              <el-select
                v-model="modelForm.protocol"
                filterable
                placeholder="选择协议族，决定走哪个适配器"
              >
                <el-option v-for="(opt, optIdx) in protocolOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
              </el-select>
            <div class="form-hint">{{ protocolHint }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模型类型" required>
              <el-select v-model="modelForm.type">
                <el-option v-for="(opt, optIdx) in MODEL_TYPE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="模型标识" required>
              <el-input v-model="modelForm.model" placeholder="如 qwen3.8-flash 或 deepseek-flash" />
              <div v-if="preset" class="preset-row">
                <span class="preset-label">代表型号</span>
                <el-tag
                  v-for="item in preset.models"
                  :key="item"
                  class="preset-tag"
                  @click="modelForm.model = item"
                >{{ item }}</el-tag>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="模型地址" required >
              <el-input v-model="modelForm.url" placeholder="填厂商控制台的 OpenAI 兼容地址" />
              <div v-if="preset" class="preset-row">
                <span class="preset-label">常用地址</span>
                <a class="preset-link" @click="modelForm.url = preset.url">{{ preset.url }}</a>
              </div>
            <div class="form-hint">OpenAI 兼容地址填到版本号即可，系统自动补对话接口路径</div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="模型 Key" :required="!editingId">
              <el-input
                v-model="modelForm.apiKey"
                type="password"
                show-password
                autocomplete="new-password"
                :placeholder="editingId ? `已加密保存 ${apiKeyMask}，留空表示不修改` : '将加密后保存，页面不再回显明文'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="单通时长上限（秒）"
            >
              <el-input-number
                v-model="modelForm.maxCallSeconds"
                class="xf-w-full"
                :min="0"
                :precision="0"
                placeholder="默认 300"
              />
            <div class="form-hint">留空继承智能体配置或默认 300；0 表示不限。到点让模型念完结束语再挂</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="单日额度上限（秒）"
            >
              <el-input-number
                v-model="modelForm.maxDailySeconds"
                class="xf-w-full"
                :min="0"
                :precision="0"
                placeholder="默认 1800"
              />
            <div class="form-hint">留空继承或默认 1800；到点直接拒接新通话，不建连接、零计费</div>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
              label="输入单价（元/千 token）"
            >
              <el-input-number
                v-model="modelForm.promptPricePer1k"
                class="xf-w-full"
                :min="0"
                :precision="6"
                placeholder="如 0.0008"
              />
            <div class="form-hint">按厂商报价填；留空或 0 表示未配置，通话成本记 0，不猜价格</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="输出单价（元/千 token）"
            >
              <el-input-number
                v-model="modelForm.completionPricePer1k"
                class="xf-w-full"
                :min="0"
                :precision="6"
                placeholder="如 0.002"
              />
            <div class="form-hint">同上，输出通常比输入贵；两项都没配时详情页显示「模型未配置单价」</div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="emit('update:open', false)">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>
</template>

<style scoped lang="less">
/* 厂商预置：地址与代表型号点一下就填，不自动覆盖已填内容 */
.preset-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--xf-gap-2xs);
  margin-top: var(--xf-gap-2xs);
}

.preset-label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.preset-tag {
  cursor: pointer;
  margin: 0;
}

.preset-link {
  color: var(--xf-primary);
  word-break: break-all;
}
</style>
