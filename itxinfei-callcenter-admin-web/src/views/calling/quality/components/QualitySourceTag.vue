<script setup lang="ts">
import { xfTagType } from '@/consts/status'
import { sourceColor, sourceLabel } from './quality-shared'

defineProps<{
  source?: number | string
}>()
</script>

<template>
  <el-tag :type="xfTagType(sourceColor(source))">{{ sourceLabel(source) }}</el-tag>
</template>
