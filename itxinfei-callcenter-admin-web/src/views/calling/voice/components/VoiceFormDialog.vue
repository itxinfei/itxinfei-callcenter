<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Upload } from '@element-plus/icons-vue'
import {
  VOICE_FORMAT_OPTIONS,
  VOICE_PURPOSE_OPTIONS,
  createVoiceFile,
  updateVoiceFile,
  uploadVoiceAudio,
  type VoiceFile
} from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  /** 编辑目标；null 表示新建 */
  record: VoiceFile | null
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

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
/** 文件ID 用字符串承载：雪花 ID 长度 ≥16 时是字符串，input-number 会丢精度 */
const form = reactive({
  name: '',
  fileIdText: '',
  duration: undefined as number | undefined,
  format: 'wav',
  purpose: 0,
  enabled: true
})

const uploading = ref(false)
const AUDIO_EXTENSIONS = ['wav', 'mp3', 'gsm', 'sln']
const MAX_AUDIO_SIZE = 20 * 1024 * 1024

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    Object.assign(
      form,
      props.record
        ? {
            name: props.record.name,
            fileIdText:
              props.record.fileId === undefined || props.record.fileId === null
                ? ''
                : String(props.record.fileId),
            duration: props.record.duration,
            format: props.record.format ?? 'wav',
            purpose: props.record.purpose ?? 0,
            enabled: props.record.enabled !== false
          }
        : { name: '', fileIdText: '', duration: undefined, format: 'wav', purpose: 0, enabled: true }
    )
  }
)

function readAudioDuration(file: File) {
  return new Promise<number | undefined>((resolve) => {
    const objectUrl = URL.createObjectURL(file)
    const audio = new Audio()
    audio.onloadedmetadata = () => {
      const ms = Number.isFinite(audio.duration) && audio.duration > 0 ? Math.round(audio.duration * 1000) : undefined
      URL.revokeObjectURL(objectUrl)
      resolve(ms)
    }
    audio.onerror = () => {
      URL.revokeObjectURL(objectUrl)
      resolve(undefined)
    }
    audio.src = objectUrl
  })
}

/** 选择文件后直接上传到资源服务，回填文件ID/格式/时长，避免手工抄 ID 出错 */
async function handleBeforeUpload(file: File) {
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (!AUDIO_EXTENSIONS.includes(ext)) {
    message.warning(`只支持 ${AUDIO_EXTENSIONS.join(' / ')} 格式的音频`)
    return false
  }
  if (file.size > MAX_AUDIO_SIZE) {
    message.warning('音频不能超过 20 MB')
    return false
  }
  uploading.value = true
  try {
    const fileId = await uploadVoiceAudio(file)
    if (!fileId) {
      message.error('文件服务没有返回文件ID')
      return false
    }
    form.fileIdText = String(fileId)
    form.format = ext
    if (!form.name.trim()) form.name = file.name.replace(/\.\w+$/, '')
    const duration = await readAudioDuration(file)
    if (duration) form.duration = duration
    message.success('音频已上传，保存后即可试听')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    uploading.value = false
  }
  // 阻止 el-upload 走默认提交，文件已由 http-request 接管
  return false
}

async function submit() {
  if (!form.name?.trim()) return failField('name', '文件名称不能为空')
  if (!form.fileIdText.trim()) return failField('fileIdText', '文件ID不能为空，请先上传音频')
  resetFieldErrors()
  formLoading.value = true
  const payload: VoiceFile = {
    name: form.name.trim(),
    fileId: form.fileIdText.trim(),
    duration: form.duration,
    format: form.format,
    purpose: form.purpose,
    enabled: form.enabled
  }
  try {
    if (editingId.value) {
      await updateVoiceFile({ ...payload, id: editingId.value })
    } else {
      await createVoiceFile(payload)
    }
    message.success(editingId.value ? '已更新' : '已新增')
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}
</script>

<template>
  <el-dialog
 v-model="visible"
      :title="editingId ? '编辑语音文件' : '新建语音文件'"
 width="640px"

    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="文件名称"
 required

              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" placeholder="如 欢迎语-中文女声" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用途">
              <el-select v-model="form.purpose"  >
<el-option v-for="(opt, optIdx) in VOICE_PURPOSE_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="音频文件"
 required

              :error="fieldHelp('fileIdText')"
            >
              <el-space class="xf-w-full" direction="vertical">
                <el-upload
                  :show-upload-list="false"
                  :before-upload="handleBeforeUpload"
 accept=".wav,.mp3,.gsm,.sln"
                  :disabled="uploading"
                >
                  <el-button :loading="uploading">
                    <Upload />
                    上传音频
                  </el-button>
                </el-upload>
                <el-input v-model="form.fileIdText" placeholder="上传后自动回填，也可手填文件记录ID" />
                <div class="hint">上传走底座文件服务，20 MB 以内，wav/mp3/gsm/sln</div>
              </el-space>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="格式">
              <el-select v-model="form.format"  >
<el-option v-for="(opt, optIdx) in VOICE_FORMAT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="时长（毫秒）">
              <el-input-number class="xf-w-full" v-model="form.duration" :min="0" :precision="0" />
              <div class="hint">留空表示未知，排队音建议填写用于估算等待时长</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
        <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './voice-shared.less';
</style>
