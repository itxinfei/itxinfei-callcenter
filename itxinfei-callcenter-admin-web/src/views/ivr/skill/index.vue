<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { pageAgents, type AgentRow } from '@/apis/agent'
import type { Id } from '@/apis/types'
import type { SkillRow } from '@/apis/agentSkill'
import { useViewport } from '@/composables/useViewport'
import SkillListPane from './components/SkillListPane.vue'
import SkillFormDrawer from './components/SkillFormDrawer.vue'
import SkillSimulateDialog from './components/SkillSimulateDialog.vue'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：收掉「编码/动作/顺序/创建时间」 */
const { isMobile: isNarrowTable } = useViewport(1200)

const agents = ref<AgentRow[]>([])
const agentOptions = computed(() => agents.value.map((item) => ({ label: item.name, value: item.id })))

function agentName(agentId?: Id) {
  if (agentId === undefined || agentId === null) return '—'
  const hit = agents.value.find((item) => String(item.id) === String(agentId))
  return hit?.name ?? String(agentId)
}

async function loadAgents() {
  try {
    const res = await pageAgents({ pageNum: 1, pageSize: 100 })
    agents.value = res.data?.list ?? []
  } catch (e) {
    agents.value = []
  }
}

// ---------------- 技能表单弹层 ----------------

const listPaneRef = ref<InstanceType<typeof SkillListPane> | null>(null)
const formVisible = ref(false)
const formRecord = ref<SkillRow | null>(null)

function openCreate() {
  formRecord.value = null
  formVisible.value = true
}

function openEdit(record: SkillRow) {
  formRecord.value = record
  formVisible.value = true
}

function onFormSaved() {
  listPaneRef.value?.fetchList()
}

/** ---------------- 技能试跑 ---------------- */
const simVisible = ref(false)
const simTarget = ref<SkillRow | null>(null)

function openSimulate(record: SkillRow) {
  simTarget.value = record
  simVisible.value = true
}

onMounted(() => {
  loadAgents()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <SkillListPane
        ref="listPaneRef"
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :agent-options="agentOptions"
        :agent-name="agentName"
        :open-create="openCreate"
        :open-edit="openEdit"
        :open-simulate="openSimulate"
      />
    </div>

    <SkillFormDrawer
      :open="formVisible"
      :record="formRecord"
      :is-mobile="isMobile"
      :agent-options="agentOptions"
      @update:open="formVisible = $event"
      @saved="onFormSaved"
    />

    <SkillSimulateDialog
      :open="simVisible"
      :sim-target="simTarget"
      :is-mobile="isMobile"
      @update:open="simVisible = $event"
    />
  </div>
</template>
