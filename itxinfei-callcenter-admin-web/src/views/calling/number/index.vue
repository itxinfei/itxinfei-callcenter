<script setup lang="ts">
import { ref } from 'vue'
import type { CallNumber, NumberPool } from '@/apis/number'
import NumberPane from './components/NumberPane.vue'
import NumberPoolPane from './components/NumberPoolPane.vue'
import NumberFormDialog from './components/NumberFormDialog.vue'
import NumberPoolFormDialog from './components/NumberPoolFormDialog.vue'
import NumberMembersDrawer from './components/NumberMembersDrawer.vue'

const activeTab = ref('number')
const numberPaneRef = ref<InstanceType<typeof NumberPane> | null>(null)
const poolPaneRef = ref<InstanceType<typeof NumberPoolPane> | null>(null)

function onTabChange(key: string | number) {
  if (key === 'number') numberPaneRef.value?.fetchNumbers()
  if (key === 'pool') poolPaneRef.value?.fetchPools()
}

/* ---------------------------- 号码表单弹层 ---------------------------- */
const numberFormVisible = ref(false)
const numberFormRecord = ref<CallNumber | null>(null)

function openNumberCreate() {
  numberFormRecord.value = null
  numberFormVisible.value = true
}

function openNumberEdit(record: CallNumber) {
  numberFormRecord.value = record
  numberFormVisible.value = true
}

function onNumberSaved() {
  numberPaneRef.value?.fetchNumbers()
}

/* ---------------------------- 号码池表单弹层 ---------------------------- */
const poolFormVisible = ref(false)
const poolFormRecord = ref<NumberPool | null>(null)

function openPoolCreate() {
  poolFormRecord.value = null
  poolFormVisible.value = true
}

function openPoolEdit(record: NumberPool) {
  poolFormRecord.value = record
  poolFormVisible.value = true
}

function onPoolSaved() {
  poolPaneRef.value?.fetchPools()
}

/* ---------------------------- 号码池成员抽屉 ---------------------------- */
const membersVisible = ref(false)
const currentPool = ref<NumberPool | null>(null)

function openMembers(record: NumberPool) {
  currentPool.value = record
  membersVisible.value = true
}
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <el-tabs v-model="activeTab" @change="onTabChange">
        <NumberPane ref="numberPaneRef" @create="openNumberCreate" @edit="openNumberEdit" />
        <NumberPoolPane
          ref="poolPaneRef"
          @create="openPoolCreate"
          @edit="openPoolEdit"
          @members="openMembers"
        />
      </el-tabs>
    </div>

    <NumberFormDialog
      :open="numberFormVisible"
      :record="numberFormRecord"
      @update:open="numberFormVisible = $event"
      @saved="onNumberSaved"
    />
    <NumberPoolFormDialog
      :open="poolFormVisible"
      :record="poolFormRecord"
      @update:open="poolFormVisible = $event"
      @saved="onPoolSaved"
    />
    <NumberMembersDrawer
      :open="membersVisible"
      :pool="currentPool"
      @update:open="membersVisible = $event"
    />
  </div>
</template>
