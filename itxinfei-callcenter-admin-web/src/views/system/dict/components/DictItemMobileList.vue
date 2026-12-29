<script setup lang="ts">
import MobileCardList from '@/components/MobileCardList.vue'
import type { DictItem } from '@/apis/systemDict'
import { xfTagType } from '@/consts/status'

defineProps<{
  items: DictItem[]
  loading: boolean
  emptyDescription: string
  localeLabel: (row: DictItem) => string
}>()

const emit = defineEmits<{
  (e: 'edit', row: DictItem): void
  (e: 'toggle-stop', row: DictItem): void
  (e: 'remove', row: DictItem): void
}>()
</script>

<template>
  <MobileCardList :items="items" :loading="loading" :empty-description="emptyDescription">
    <template #item="{ item }">
      <div class="xf-mcard__head">
        <div>
          <div class="xf-mcard__title">{{ item.name }}</div>
          <div class="xf-mcard__sub">{{ item.code }}</div>
        </div>
        <el-tag :type="xfTagType(item.isStop ? 'default' : 'green')">
          {{ item.isStop ? '停用' : '启用' }}
        </el-tag>
      </div>
      <div class="xf-mcard__rows">
        <div class="xf-mcard__row">
          <label>语言</label>
          <span>{{ localeLabel(item) }}</span>
        </div>
        <div class="xf-mcard__row">
          <label>排序</label>
          <span>{{ item.sortNum ?? 0 }}</span>
        </div>
        <div v-if="item.note" class="xf-mcard__row xf-mcard__row--full">
          <label>备注</label>
          <span>{{ item.note }}</span>
        </div>
      </div>
      <div class="xf-mcard__actions">
        <a v-permission="'SYSTEM_DICT_SAVE'" @click="emit('edit', item)">编辑</a>
        <el-dropdown trigger="click" placement="top-end">
          <a @click.prevent>更多</a>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-permission="'SYSTEM_DICT_STOP'" key="stop" @click="emit('toggle-stop', item)">
                <span :class="{ 'danger-link': !item.isStop }">{{ item.isStop ? '启用' : '停用' }}</span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_DICT_DELETE'" class="danger-link" @click="emit('remove', item)">删除</a>
      </div>
    </template>
  </MobileCardList>
</template>

<style scoped lang="less">
@import './dict-shared.less';
</style>
