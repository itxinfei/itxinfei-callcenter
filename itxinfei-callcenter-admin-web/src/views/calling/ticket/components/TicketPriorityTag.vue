<script setup lang="ts">
import { computed } from 'vue'
import { TICKET_PRIORITY_COLORS, TICKET_PRIORITY_LABELS } from '@/apis/ticket'
import { xfTagType } from '@/consts/status'

const props = defineProps<{ priority?: number }>()

const tagType = computed(() => xfTagType(TICKET_PRIORITY_COLORS[props.priority ?? 2]))
const label = computed(() => TICKET_PRIORITY_LABELS[props.priority ?? 2])
</script>

<template>
  <el-tag :type="tagType">{{ label }}</el-tag>
</template>
