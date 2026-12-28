<script setup lang="ts">
import { ElMessage as message } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { CUSTOMER_LEVEL_COLORS, CUSTOMER_LEVEL_LABELS } from '@/apis/customer'
import { createTicketFromSeat } from '@/apis/ticket'
import type { ScreenPop } from '@/apis/screenPop'
import { getErrorMessage } from '@/utils/error'
import { xfTagType } from '@/consts/status'
import { formatSeconds, formatTime, pct, tagList } from './format'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{
  loading: boolean
  pop: ScreenPop | null
  isMobile: boolean
}>()
const emit = defineEmits<{ 'open-customer': [] }>()

/** 弹屏一键建单：号码和 LinkedID 由后端从这通电话补齐，前端不传（也传不了）脱敏号码 */
async function createTicketForPop() {
  const pop = props.pop
  if (!pop) return
  try {
    await createTicketFromSeat(pop.seatId, '')
    message.success('已建单，可到"工单"里跟进')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}
</script>

<template>
  <el-drawer v-model="visible" title="来电弹屏" placement="right" :size="isMobile ? '100%' : 480">
    <div class="xf-spin-box"  v-loading="loading">
      <template v-if="pop">
        <div class="pop-phone">{{ pop.maskedPhone || '当前没有在途通话' }}</div>
        <div v-if="pop.customer" class="pop-customer">
          <div class="pop-customer__head">
            <span class="pop-customer__name">{{ pop.customer.name || '已建档（未填姓名）' }}</span>
            <el-tag :type="xfTagType(CUSTOMER_LEVEL_COLORS[pop.customer.level ?? 1])">
              {{ CUSTOMER_LEVEL_LABELS[pop.customer.level ?? 1] }}
            </el-tag>
          </div>
          <div v-if="pop.customer.company" class="pop-meta">{{ pop.customer.company }}</div>
          <el-space v-if="tagList(pop.customer.tags).length" wrap size="small" class="pop-tags">
            <el-tag v-for="tag in tagList(pop.customer.tags)" :key="tag">{{ tag }}</el-tag>
          </el-space>
          <div v-if="pop.customer.remark" class="pop-remark">{{ pop.customer.remark }}</div>
        </div>
        <div v-else class="pop-stranger">
          <span class="pop-meta">陌生号码，还没建档</span>
          <el-button type="link" size="small" @click="emit('open-customer')">建档</el-button>
        </div>
        <div class="pop-meta">
          {{ pop.seatName }}
          <span v-if="pop.extension">· 分机 {{ pop.extension }}</span>
        </div>
        <div v-if="pop.callState" class="pop-meta">本次 {{ pop.callState }}</div>
        <el-button type="primary" size="small" class="pop-ticket" @click="createTicketForPop">
          一键建单
        </el-button>
        <div class="pop-stats">
          <div class="pop-stat">
            <b>{{ pop.totalCalls }}</b>
            <span>历史来电</span>
          </div>
          <div class="pop-stat">
            <b>{{ pop.connectedCalls }}</b>
            <span>接通</span>
          </div>
          <div class="pop-stat">
            <b>{{ pct(pop.connectRate) }}</b>
            <span>接听率</span>
          </div>
        </div>
        <div class="pop-title">最近通话</div>
        <EmptyState v-if="!pop.recent?.length" description="没有历史通话" />
        <div v-for="(row, index) in pop.recent" :key="index" class="pop-row">
          <span>{{ formatTime(row.callTime) }}</span>
          <span>{{ row.state || '—' }}</span>
          <span>{{ formatSeconds(row.durationSeconds) }}</span>
        </div>
      </template>
      <EmptyState v-else description="暂无弹屏数据" />
    </div>
  </el-drawer>
</template>

<style scoped lang="less">
.pop-phone {
  font-size: var(--xf-font-xl);
  font-weight: 600;
  color: var(--xf-text-1);
}

.pop-customer {
  margin-top: var(--xf-gap-md);
  padding: var(--xf-gap-xs) var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
}

.pop-customer__head {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.pop-customer__name {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.pop-tags {
  margin-top: var(--xf-gap-2xs);
}

.pop-remark {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.pop-stranger {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.pop-meta {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.pop-ticket {
  margin-top: var(--xf-gap-md);
}

.pop-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--xf-gap);
  margin-top: var(--xf-gap-md);
}

.pop-stat {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
}

.pop-stat b {
  font-size: var(--xf-font-md);
  color: var(--xf-text-1);
}

.pop-stat span {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.pop-title {
  margin: var(--xf-gap-md) 0 var(--xf-gap-xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.pop-row {
  display: flex;
  justify-content: space-between;
  gap: var(--xf-gap);
  padding: var(--xf-gap-xs) 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
  border-bottom: 1px solid var(--xf-border);
}
</style>
