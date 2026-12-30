<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { listSchedules, type CallSchedule } from '@/apis/schedule'
import { pageSeats, type Seat } from '@/apis/seat'
import { listSkillGroups, type SkillGroup } from '@/apis/skill'
import { listVoiceFiles, voiceList, type VoiceFile } from '@/apis/voice'
import { listTrunks, type CallTrunk } from '@/apis/trunk'
import { getErrorMessage } from '@/utils/error'
import type { CallRoute } from '@/apis/route'
import RouteListPane from './components/RouteListPane.vue'
import RouteFormDialog from './components/RouteFormDialog.vue'
import RouteMatchDialog from './components/RouteMatchDialog.vue'

/* 下拉与回显共用的基础数据：日程、坐席、技能组、放音、中继 */
const schedules = ref<CallSchedule[]>([])
const seats = ref<Seat[]>([])
const skills = ref<SkillGroup[]>([])
const voices = ref<VoiceFile[]>([])
const trunks = ref<CallTrunk[]>([])

async function fetchOptions() {
  try {
    const [scheduleRes, skillRes, voiceRes, seatRes, trunkRes] =
      await Promise.all([
        listSchedules(),
        listSkillGroups(),
        listVoiceFiles(),
        pageSeats({ pageNum: 1, pageSize: 200 }),
        listTrunks(),
      ])
    schedules.value = scheduleRes.data ?? []
    skills.value = skillRes.data ?? []
    voices.value = voiceList(voiceRes.data)
    seats.value = seatRes.data?.list ?? []
    trunks.value = (trunkRes.data ?? []).filter(
      (item) =>
        item.trunkType === 2 ||
        item.trunkType === 3 ||
        item.trunkType === undefined,
    )
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

const listPaneRef = ref<InstanceType<typeof RouteListPane> | null>(null)
/** 表单保存后原地刷新列表（不回第一页） */
function refreshList() {
  listPaneRef.value?.fetchList()
}

/* ---------------- 新建 / 编辑 ---------------- */
const formVisible = ref(false)
const formRecord = ref<CallRoute | null>(null)

function openCreate() {
  formRecord.value = null
  formVisible.value = true
}

function openEdit(record: CallRoute) {
  formRecord.value = record
  formVisible.value = true
}

/* ---------------- 匹配试算 ---------------- */
const matchVisible = ref(false)

function openMatch() {
  matchVisible.value = true
}

onMounted(fetchOptions)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <RouteListPane
        ref="listPaneRef"
        :schedules="schedules"
        :seats="seats"
        :skills="skills"
        :voices="voices"
        :trunks="trunks"
        @create="openCreate"
        @edit="openEdit"
        @match="openMatch"
      />
    </div>

    <RouteFormDialog
      :open="formVisible"
      :record="formRecord"
      :schedules="schedules"
      :seats="seats"
      :skills="skills"
      :voices="voices"
      :trunks="trunks"
      @update:open="formVisible = $event"
      @saved="refreshList"
    />

    <RouteMatchDialog
      :open="matchVisible"
      :schedules="schedules"
      :seats="seats"
      :skills="skills"
      :voices="voices"
      :trunks="trunks"
      @update:open="matchVisible = $event"
    />
  </div>
</template>
