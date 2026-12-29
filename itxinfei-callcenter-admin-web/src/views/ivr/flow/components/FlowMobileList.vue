<script setup lang="ts">
import MobileCardList from '@/components/MobileCardList.vue'
import { xfTagType } from '@/consts/status'
import { formatTime } from './flow-shared'
import type { IvrFlowItem } from '@/apis/ivrFlow'

defineProps<{
  isMobile: boolean
  list: IvrFlowItem[]
  loading: boolean
  emptyText: string
  openEdit: (row: IvrFlowItem) => void
  confirmToggle: (row: IvrFlowItem) => void
  confirmRemove: (row: IvrFlowItem) => void
}>()
</script>

<template>
      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="flow-card">
              <div class="flow-card__head">
                <div class="flow-card__title">{{ item.routeName }}</div>
                <el-tag :type="xfTagType(item.status ? 'green' : 'default')">{{ item.status ? '启用' : '停用' }}</el-tag>
              </div>
              <div class="flow-card__meta">{{ item.routeCode }} · {{ item.process === 1 ? '呼入' : '呼出' }}</div>
              <div class="flow-card__meta">{{ item.type === 1 ? '主流程' : '子流程' }} · 优先级 {{ item.priority }}</div>
              <div class="flow-card__meta">更新 {{ formatTime(item.updateTime) }}</div>
              <div class="flow-card__actions">
                <a v-permission="'CALL_ROUTER_CONFIG'" @click="openEdit(item)">编排</a>
                <el-dropdown trigger="click" placement="top-end">
                  <a @click.prevent>更多</a>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item
 v-permission="'CALL_ROUTER_SWITCH'"
 key="status"
                        @click="confirmToggle(item)"
                      >
                        {{ item.status ? '停用' : '启用' }}
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
                <a v-permission="'CALL_ROUTER_DELETE'" class="danger-link" @click="confirmRemove(item)">删除</a>
              </div>
            </div>
          </template>
        </MobileCardList>
      </template>
</template>

<style scoped lang="less">
@import './flow-shared.less';

.flow-card {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
}

.flow-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.flow-card__title {
  font-weight: 600;
}

.flow-card__meta {
  color: var(--xf-text-2);
}

.flow-card__actions {
  display: flex;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
