<script setup lang="ts">
import type { CallModel } from '@/apis/model'
import type { Id } from '@/apis/types'
import MobileCardList from '@/components/MobileCardList.vue'

defineProps<{
  isMobile: boolean
  list: CallModel[]
  loading: boolean
  emptyText: string
  verifyingId: Id | null
  providerLabel: (value?: string) => string
  protocolLabel: (value?: string) => string
  formatTime: (value?: string) => string
  hasPrice: (record: CallModel) => boolean
  priceText: (value?: number | null) => string
  verify: (row: CallModel) => void
  openEdit: (row: CallModel) => void
  confirmRemove: (row: CallModel) => void
}>()
</script>

<template>
      <MobileCardList v-if="isMobile" :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div class="xf-mcard__title">{{ item.name }}</div>
              <div class="xf-mcard__sub">{{ providerLabel(item.provider) }} · {{ protocolLabel(item.protocol) }}</div>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row"><span>标识</span><b>{{ item.model }}</b></div>
              <div class="xf-mcard__row"><span>地址</span><b class="url-text">{{ item.url }}</b></div>
              <div class="xf-mcard__row">
                <span>单价</span>
                <b>{{ hasPrice(item) ? `入 ${priceText(item.promptPricePer1k)} / 出 ${priceText(item.completionPricePer1k)}` : '未配置' }}</b>
              </div>
              <div class="xf-mcard__row"><span>创建</span><b>{{ formatTime(item.createTime) }}</b></div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="verify(item)">{{ verifyingId === item.id ? '检测中' : '检测' }}</a>
              <a @click="openEdit(item)">编辑</a>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
</template>

<style scoped lang="less">
@import './model-shared.less';

.url-text {
  word-break: break-all;
  text-align: right;
}
</style>
