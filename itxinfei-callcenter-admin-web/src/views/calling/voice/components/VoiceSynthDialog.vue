<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { VOICE_PURPOSE_OPTIONS, pregenerateVoice } from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const synthLoading = ref(false)
const MAX_SYNTH_TEXT = 500
const synthForm = reactive({
  text: '',
  name: '',
  purpose: 0,
  model: '',
  voice: '',
  sampleRate: 8000
})

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    Object.assign(synthForm, { text: '', name: '', purpose: 0, model: '', voice: '', sampleRate: 8000 })
  }
)

async function submitSynth() {
  const text = synthForm.text.trim()
  if (!text) return failField('synthText', '合成文本不能为空')
  if (text.length > MAX_SYNTH_TEXT) return failField('synthText', `合成文本最长 ${MAX_SYNTH_TEXT} 字`)
  resetFieldErrors()
  synthLoading.value = true
  try {
    await pregenerateVoice({
      text,
      name: synthForm.name.trim() || undefined,
      purpose: synthForm.purpose,
      model: synthForm.model.trim() || undefined,
      voice: synthForm.voice.trim() || undefined,
      sampleRate: synthForm.sampleRate
    })
    message.success('已合成并加入语音库')
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    synthLoading.value = false
  }
}
</script>

<template>
  <el-dialog
 v-model="visible"
 title="TTS 预生成"
 width="640px"

    >
      <el-form label-position="top">
        <el-form-item
 label="合成文本"
 required

          :error="fieldHelp('synthText')"
        >
          <el-input type="textarea"
 v-model="synthForm.text"
            :rows="4"
            :maxlength="MAX_SYNTH_TEXT"
 show-word-limit
 placeholder="如：您好，欢迎致电，请稍候"
          />
          <div class="hint">离线合成后自动封装成 wav 入库，IVR 流程节点填 voice:&lt;返回的ID&gt; 即可引用</div>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="文件名称">
              <el-input v-model="synthForm.name" placeholder="留空自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用途">
              <el-select v-model="synthForm.purpose"  >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模型">
              <el-input v-model="synthForm.model" placeholder="缺省 cosyvoice-v3-flash" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="音色">
              <el-input v-model="synthForm.voice" placeholder="缺省 longanyang" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="采样率">
              <el-select
 v-model="synthForm.sampleRate"

              >
<el-option v-for="(opt, optIdx) in [
                  { label: '8000 Hz（电话）', value: 8000 },
                  { label: '16000 Hz', value: 16000 },
                  { label: '24000 Hz', value: 24000 }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    <template #footer>
          <el-button @click="visible = false">取消</el-button>
          <el-button type="primary" :loading="synthLoading" @click="submitSynth">开始合成</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './voice-shared.less';
</style>
