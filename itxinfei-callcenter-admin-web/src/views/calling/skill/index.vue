<script setup lang="ts">
import { ref } from 'vue'
import type { SkillGroup } from '@/apis/skill'
import { useViewport } from '@/composables/useViewport'
import SkillGroupListPane from './components/SkillGroupListPane.vue'
import SkillGroupFormDrawer from './components/SkillGroupFormDrawer.vue'
import SkillGroupSeatsDrawer from './components/SkillGroupSeatsDrawer.vue'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960，八列塞不下；收掉「全忙处理/成员振铃/最大排队」，编辑弹窗里能改 */
const { isMobile: isNarrowTable } = useViewport(1200)

const listPaneRef = ref<InstanceType<typeof SkillGroupListPane> | null>(null)

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formRecord = ref<SkillGroup | null>(null)

function openCreate() {
  formRecord.value = null
  formVisible.value = true
}

function openEdit(record: SkillGroup) {
  formRecord.value = record
  formVisible.value = true
}

function onFormSaved() {
  listPaneRef.value?.fetchList()
}

/** 坐席分配保存/移出后，技能组列表的成员数等要跟着刷新 */
function onSeatsSaved() {
  listPaneRef.value?.fetchList()
}

/* ---------------------------- 坐席分配 ---------------------------- */
const seatsVisible = ref(false)
const currentGroup = ref<SkillGroup | null>(null)

function openSeats(record: SkillGroup) {
  currentGroup.value = record
  seatsVisible.value = true
}
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <SkillGroupListPane
        ref="listPaneRef"
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :open-create="openCreate"
        :open-edit="openEdit"
        :open-seats="openSeats"
      />
    </div>

    <SkillGroupFormDrawer
      :open="formVisible"
      :record="formRecord"
      :is-mobile="isMobile"
      @update:open="formVisible = $event"
      @saved="onFormSaved"
    />

    <SkillGroupSeatsDrawer
      :open="seatsVisible"
      :current-group="currentGroup"
      :is-mobile="isMobile"
      @update:open="seatsVisible = $event"
      @saved="onSeatsSaved"
    />
  </div>
</template>
