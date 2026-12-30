<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  getTicketDetail,
  TICKET_ACTION_LABELS,
  TICKET_STATUS_LABELS,
  type Ticket,
  type TicketLog
} from '@/apis/ticket'
import { CUSTOMER_LEVEL_COLORS, CUSTOMER_LEVEL_LABELS, type Customer } from '@/apis/customer'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { xfTagType } from '@/consts/status'
import EmptyState from '@/components/EmptyState.vue'
import { formatTime } from './ticket-shared'

const props = defineProps<{
  open: boolean
  ticketId?: Id
  isMobile: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const detailLoading = ref(false)
const detail = ref<{ ticket: Ticket; logs: TicketLog[]; customer?: Customer | null } | null>(null)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    detailLoading.value = true
    detail.value = null
    getTicketDetail(props.ticketId as Id)
      .then((res) => {
        detail.value = res.data ?? null
      })
      .catch((e) => {
        message.error(getErrorMessage(e))
      })
      .finally(() => {
        detailLoading.value = false
      })
  }
)

const detailVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-drawer v-model="detailVisible" title="工单详情" placement="right" :size="isMobile ? '100%' : 480">
    <div class="xf-spin-box" v-loading="detailLoading">
      <template v-if="detail?.ticket">
        <div class="detail-title">{{ detail.ticket.title }}</div>
        <div class="detail-meta">{{ detail.ticket.ticketNo }} · {{ TICKET_STATUS_LABELS[detail.ticket.status ?? 1] }}</div>
        <div class="detail-meta">客户 {{ detail.ticket.phone || '—' }}</div>
        <div class="detail-meta">SLA {{ formatTime(detail.ticket.deadline) }}</div>
        <div v-if="detail.customer" class="customer-card">
          <div class="customer-head">
            <span class="customer-name">{{ detail.customer.name || '未命名客户' }}</span>
            <el-tag :type="xfTagType(CUSTOMER_LEVEL_COLORS[detail.customer.level ?? 1])">
              {{ CUSTOMER_LEVEL_LABELS[detail.customer.level ?? 1] }}
            </el-tag>
          </div>
          <div v-if="detail.customer.company" class="customer-line">{{ detail.customer.company }}</div>
          <div v-if="detail.customer.tags" class="customer-tags">{{ detail.customer.tags }}</div>
          <div v-if="detail.customer.remark" class="customer-remark">{{ detail.customer.remark }}</div>
          <div class="customer-line">
            累计通话 {{ detail.customer.totalCalls ?? 0 }} 次 · 接通 {{ detail.customer.connectedCalls ?? 0 }} 次
          </div>
        </div>
        <div v-else class="customer-empty">这单还没挂客户档案，可在「客户档案」按号码补建</div>
        <div v-if="detail.ticket.content" class="detail-block">{{ detail.ticket.content }}</div>
        <div class="detail-section">流转记录</div>
        <div v-for="log in detail.logs" :key="log.id" class="log-row">
          <div class="log-head">
            <span>{{ TICKET_ACTION_LABELS[log.action] || log.action }}</span>
            <span>{{ formatTime(log.createTime) }}</span>
          </div>
          <div v-if="log.remark" class="log-remark">{{ log.remark }}</div>
        </div>
        <EmptyState v-if="!detail.logs.length" description="没有流转记录" />
      </template>
      <EmptyState v-else description="暂无数据" />
    </div>
  </el-drawer>
</template>

<style scoped lang="less">
@import './ticket-shared.less';
</style>
