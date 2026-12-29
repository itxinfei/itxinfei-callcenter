<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { getVoiceFileUrl, type VoiceFile } from '@/apis/voice'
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

watch(
  () => props.open,
  async (open) => {
    if (!open || !props.record) return
    const record = props.record
    previewUrl.value = ''
    previewLoading.value = true
    try {
      const res = await getVoiceFileUrl(record.fileId as number | string)
      if (res.data) {
        previewUrl.value = res.data
      } else {
        message.warning('文件服务未返回可访问地址')
        visible.value = false
      }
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
        <p v-else class="hint">正在获取音频地址…</p>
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
