<script setup lang="ts">
import { computed } from 'vue'
import { TICKET_STATUS_COLORS, TICKET_STATUS_LABELS } from '@/apis/ticket'
import { xfTagType } from '@/consts/status'

const props = defineProps<{ status?: number }>()

const tagType = computed(() => xfTagType(TICKET_STATUS_COLORS[props.status ?? 1]))
const label = computed(() => TICKET_STATUS_LABELS[props.status ?? 1])
</script>

<template>
  <el-tag :type="tagType">{{ label }}</el-tag>
</template>
