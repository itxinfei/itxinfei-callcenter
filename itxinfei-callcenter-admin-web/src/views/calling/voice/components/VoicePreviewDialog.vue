<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { downloadVoiceContent, type VoiceFile } from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  record: VoiceFile | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const previewLoading = ref(false)
const previewUrl = ref('')
const previewTitle = computed(() => props.record?.name ?? '')

/** 释放上一次试听的本地地址，避免 blob URL 堆积 */
function releasePreview() {
  if (previewUrl.value.startsWith('blob:')) {
    URL.revokeObjectURL(previewUrl.value)
  }
  previewUrl.value = ''
}

watch(
  () => props.open,
  async (open) => {
    if (!open) {
      releasePreview()
      return
    }
    const record = props.record
    if (!record || record.id === undefined || record.id === null) return
    releasePreview()
    previewLoading.value = true
    try {
      const res = await downloadVoiceContent(record.id)
      const blob = res.data as Blob
      if (!blob || blob.size === 0) {
        message.warning('没有可播放的录音')
        visible.value = false
        return
      }
      previewUrl.value = URL.createObjectURL(blob)
    } catch (e) {
      message.error(getErrorMessage(e))
      visible.value = false
    } finally {
      previewLoading.value = false
    }
  }
)
</script>

<template>
  <el-dialog
 v-model="visible"
      :title="previewTitle"
 width="480px"

    >
      <div class="xf-spin-box"  v-loading="previewLoading">
        <audio class="xf-w-full" v-if="previewUrl" :src="previewUrl" controls autoplay />
        <p v-else class="hint">正在加载音频…</p>
      </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" @click="visible = false">确定</el-button>
    </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './voice-shared.less';
</style>
