<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useViewport } from '@/composables/useViewport'
import type { CallTrunk } from '@/apis/trunk'
import TrunkListPane from './components/TrunkListPane.vue'
import TrunkFormDrawer from './components/TrunkFormDrawer.vue'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960，八列塞不下；收掉「对接方式/线路号码/端点标识」，编辑弹窗里都有 */
const { isMobile: isNarrowTable } = useViewport(1200)

const listPaneRef = ref<InstanceType<typeof TrunkListPane> | null>(null)

/* ── 新建 / 编辑 ── */
const formVisible = ref(false)
const formRecord = ref<CallTrunk | null>(null)

function openCreate() {
  formRecord.value = null
  formVisible.value = true
}

function openEdit(record: CallTrunk) {
  formRecord.value = record
  formVisible.value = true
}

/** 保存成功后原地刷新（不回第一页） */
function onSaved() {
  listPaneRef.value?.reload()
}

/* 首屏取数：列表数据由本函数首次拉取，缺了它页面会一直停在空态 */
onMounted(() => {
  listPaneRef.value?.reload()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <TrunkListPane
        ref="listPaneRef"
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        @create="openCreate"
        @edit="openEdit"
      />
    </div>

    <TrunkFormDrawer
      v-model:open="formVisible"
      :record="formRecord"
      :is-mobile="isMobile"
      @saved="onSaved"
    />
  </div>
</template>
