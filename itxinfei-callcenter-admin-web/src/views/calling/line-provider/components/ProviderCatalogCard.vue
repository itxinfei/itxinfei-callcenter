<script setup lang="ts">
import type { LineProviderCatalog, LineProviderDescriptor } from '@/apis/lineProvider'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'

defineProps<{
  providers: LineProviderDescriptor[]
  loading: boolean
  catalog: LineProviderCatalog | null
}>()

const emit = defineEmits<{
  (e: 'test'): void
  (e: 'provision', mode: 'create' | 'remove'): void
}>()

const { isMobile } = useViewport()
/** 窄屏：目录列合并，避免 1280 以下挤爆 */
const { isMobile: isNarrow } = useViewport(1200)

const capabilityText = (row: LineProviderDescriptor) => {
  const caps = row.capabilities ?? {}
  const names: string[] = []
  if (caps.provision) names.push('开通')
  if (caps.deprovision) names.push('回收')
  if (caps.test) names.push('测试')
  if (caps.listNumbers) names.push('号码')
  if (caps.reserveNumber) names.push('预留')
  if (caps.releaseNumber) names.push('释放')
  if (caps.usage) names.push('话单')
  return names.length ? names.join(' / ') : '—'
}
</script>

<template>
  <div class="xf-card xf-card--solid">
    <h3 class="block-title">供应商目录</h3>
    <el-table v-if="!isMobile" :data="providers" v-loading="loading" row-key="code" size="small"
        :class="{ 'xf-table-scroll': isNarrow, 'xf-table-scroll--x340': isNarrow }">
      <el-table-column v-if="isNarrow" prop="name" label="供应商" width="160" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="isNarrow" prop="code" label="编码" width="150" show-overflow-tooltip>
      <template #default="{ row }">
      <el-tag v-if="row.code === catalog?.activeProvider" type="success">激活</el-tag>
      {{ row.code }}
      </template>
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" prop="description" label="说明" show-overflow-tooltip>
      </el-table-column>
      <el-table-column v-if="!(isNarrow)" label="能力" width="220">
      <template #default="{ row }">
      {{ capabilityText(row as LineProviderDescriptor) }}
      </template>
      </el-table-column>
      <el-table-column v-if="isNarrow" label="接入模式" width="110">
      <template #default="{ row }">
      {{ (row as LineProviderDescriptor).implemented === false ? '预留' : (row as LineProviderDescriptor).testMode ? '测试' : '正式' }}
      </template>
      </el-table-column>
      <template #empty>
      <EmptyState description="没有已装配的线路供应商" />
      </template>
    </el-table>
    <template v-else>
      <MobileCardList
        :items="providers"
        :loading="loading"
        empty-description="没有已装配的线路供应商"
      >
        <template #item="{ item }">
          <div class="xf-mcard__head">
            <div>
              <div class="xf-mcard__title">
                {{ item.name || item.code }}
                <el-tag v-if="item.code === catalog?.activeProvider" type="success">激活</el-tag>
              </div>
              <div class="xf-mcard__sub">{{ item.code }}</div>
            </div>
            <el-button size="small" @click="emit('test')">测试</el-button>
          </div>
          <div class="xf-mcard__rows">
            <div class="xf-mcard__row">
              <label>能力</label>
              <span>{{ capabilityText(item) }}</span>
            </div>
            <div class="xf-mcard__row">
              <label>模式</label>
              <span>{{ item.implemented === false ? '预留' : item.testMode ? '测试' : '正式' }}</span>
            </div>
            <div v-if="item.description" class="xf-mcard__row">
              <label>说明</label>
              <span>{{ item.description }}</span>
            </div>
          </div>
          <div class="xf-mcard__actions">
            <a @click="emit('provision', 'create')">开通</a>
            <a class="danger-link" @click="emit('provision', 'remove')">回收</a>
          </div>
        </template>
      </MobileCardList>
    </template>
    <p v-if="catalog?.testMode" class="tip">当前为测试模式，开通/回收默认干跑，不会产生真实副作用。</p>
  </div>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';

.tip {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

/* 卡片操作两个链接挨着放右下；默认的「销毁靠最右」在宽卡片里会一左一右分飞 */
.xf-mcard__actions {
  justify-content: flex-end;

  .danger-link {
    margin-left: 0;
  }
}
</style>
