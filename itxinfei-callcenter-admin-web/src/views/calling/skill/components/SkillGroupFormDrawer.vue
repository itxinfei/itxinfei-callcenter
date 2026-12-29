<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { createSkillGroup, updateSkillGroup, type SkillGroup } from '@/apis/skill'
import { listVoiceFiles, voiceList, type VoiceFile } from '@/apis/voice'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import {
  FULL_BUSY_OPTIONS,
  MOH_OPTIONS,
  OVERFLOW_OPTIONS,
  STRATEGY_OPTIONS
} from './skill-group-options'

const props = defineProps<{
  open: boolean
  record: SkillGroup | null
  isMobile: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail, reset: resetFieldErrors, status, help } = useFieldErrors()

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
const form = reactive<SkillGroup>({
  name: '',
  queueName: '',
  strategyType: 0,
  fullBusyType: 0,
  overflowType: 0,
  overflowValue: '',
  timeOut: 60,
  queueLength: 50,
  musiconhold: '',
  agentVoice: undefined,
  description: '',
  enabled: true
})

/* 语音库启用文件候选：一次拉全量，按用途分组给「排队提示音」「转坐席提示音」两个下拉 */
const voiceFiles = ref<VoiceFile[]>([])
function voiceOptionsOf(purpose: number) {
  return computed(() =>
    voiceFiles.value
      .filter((item) => item.purpose === purpose)
      .map((item) => ({ label: item.name || `语音 ${item.id}`, value: item.id }))
  )
}
const queueVoiceOptions = voiceOptionsOf(1)
const agentVoiceOptions = voiceOptionsOf(2)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    Object.assign(
      form,
      props.record
        ? props.record
        : {
            name: '',
            queueName: '',
            strategyType: 0,
            fullBusyType: 0,
            overflowType: 0,
            overflowValue: '',
            timeOut: 60,
            queueLength: 50,
            queueVoice: undefined,
            musiconhold: '',
            description: '',
            enabled: true
          }
    )
  }
)

async function submitForm() {
  if (!form.name?.trim()) return fail('name', '技能组名称不能为空')
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateSkillGroup({ ...form, id: editingId.value })
    } else {
      await createSkillGroup({ ...form })
    }
    message.success(editingId.value ? '已更新' : '已新增')
    formVisible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

async function fetchVoiceFiles() {
  try {
    const res = await listVoiceFiles()
    voiceFiles.value = voiceList(res.data)
  } catch {
    // 语音库不可用时不阻塞技能组页面，提示音下拉为空
    voiceFiles.value = []
  }
}

onMounted(fetchVoiceFiles)

const formVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑技能组' : '新建技能组'"
      :size="isMobile ? '100%' : 720"
    >
      <el-form label-position="top">
        <el-alert
 type="info"
 show-icon
 class="xf-mb-sm"
 title="分配策略、成员振铃超时、最大排队人数、等待音乐、排队提示音随保存写入 Asterisk 队列；转坐席提示音由呼入分派在进队列前播放；全忙处理与溢出配置由平台执行，不写入队列。"
        />
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="技能组名称" required  :error="help('name')">
              <el-input v-model="form.name" placeholder="如：售后一组" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="逻辑队列名">
              <el-input v-model="form.queueName" placeholder="租户内唯一；新建留空自动生成，编辑留空保持不变。非默认租户实际队列会自动加 t{租户编码}_ 前缀" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分配策略">
              <el-select v-model="form.strategyType"  >
<el-option v-for="(opt, optIdx) in STRATEGY_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="全忙处理">
              <el-select v-model="form.fullBusyType"  >
<el-option v-for="(opt, optIdx) in FULL_BUSY_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="溢出策略">
              <el-select v-model="form.overflowType"  >
<el-option v-for="(opt, optIdx) in OVERFLOW_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="溢出值">
              <el-input v-model="form.overflowValue" placeholder="IVR 填路由编码；技能组填组ID；外线填 PJSIP/号码@中继" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="成员振铃超时（秒）"
 
            >
              <el-input-number class="xf-w-full" v-model="form.timeOut" :min="5" :max="600" />
            <div class="form-hint">单个坐席响铃多久未接就换下一个，不是呼叫人在队列里的总等待时间</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大排队人数">
              <el-input-number class="xf-w-full" v-model="form.queueLength" :min="1" :max="1000" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="等待音乐"
 
            >
              <el-select v-model="form.musiconhold"  clearable placeholder="默认 httpMusic" >
<el-option v-for="(opt, optIdx) in MOH_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">排队时的背景音，对应 PBX musiconhold.conf 里的类；留空用系统默认 httpMusic</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="排队提示音"
 
            >
              <el-select
 v-model="form.queueVoice"
                
 clearable
 filterable
 placeholder="不放提示音"
              >
<el-option v-for="(opt, optIdx) in queueVoiceOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">周期性播放的提示语音，取自语音管理中用途为排队音的启用文件；不选则只放背景音</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="转坐席提示音"
 
            >
              <el-select
 v-model="form.agentVoice"
                
 clearable
 filterable
 placeholder="不播放"
              >
<el-option v-for="(opt, optIdx) in agentVoiceOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">客户被分到本技能组时、进队列前播的提示语音，取自语音管理中用途为转坐席音的启用文件；不选则直接进队列</div>
</el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="描述">
              <el-input type="textarea" v-model="form.description" :rows="2" placeholder="用于说明该技能组的业务范围" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </div>
      </template>
    </el-drawer>
</template>
