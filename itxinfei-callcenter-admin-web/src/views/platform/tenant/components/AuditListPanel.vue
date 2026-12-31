<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import type { PlatformAudit } from '@/apis/platform'

interface AuditQueryModel {
  targetTenant: string
  action: string | undefined
  pageNum: number
  pageSize: number
}

interface PaginationModel {
  current: number
  pageSize: number
  total: number
}

defineProps<{
  isMobile: boolean
  isNarrowTable: boolean
  auditQuery: AuditQueryModel
  audits: PlatformAudit[]
  auditLoading: boolean
  auditPagination: PaginationModel
  actionOptions: Array<{ label: string; value: string }>
  formatTime: (value?: number | string | null) => string
  searchAudits: () => void
  resetAudits: () => void
  handleAuditChange: (current?: number, pageSize?: number) => void
}>()
</script>

<template>
          <el-tab-pane name="audit" label="操作审计">
            <div class="toolbar">
              <el-input class="xf-w-150"
 v-model="auditQuery.targetTenant"
 clearable
 placeholder="目标租户编码"

                @keyup.enter="searchAudits"
              />
              <el-select class="xf-w-150"
 v-model="auditQuery.action"
 clearable
 placeholder="动作"

                
              >
<el-option v-for="(opt, optIdx) in actionOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              <el-button type="primary" @click="searchAudits">查询</el-button>
              <el-button @click="resetAudits">重置</el-button>
            </div>

            <el-table v-if="!isMobile" :data="audits" v-loading="auditLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" label="时间" width="150">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作人" width="100">
        <template #default="{ row }">
        <div>{{ row.operatorLogin || '—' }}</div>
        <div class="muted">ID {{ row.operatorId ?? '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="来源 → 目标" width="150">
        <template #default="{ row }">
        {{ row.sourceTenant || '—' }} → {{ row.targetTenant || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="动作" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.action === 'DISABLE_TENANT' ? 'red' : 'blue')">
        {{ row.action || '—' }}
        </el-tag>
        <div v-if="row.expireTime" class="muted">
        至 {{ formatTime(row.expireTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="detail" label="说明" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="时间">
        <template #default="{ row }">
        {{ formatTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作人">
        <template #default="{ row }">
        <div>{{ row.operatorLogin || '—' }}</div>
        <div class="muted">ID {{ row.operatorId ?? '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="来源 → 目标">
        <template #default="{ row }">
        {{ row.sourceTenant || '—' }} → {{ row.targetTenant || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="动作">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.action === 'DISABLE_TENANT' ? 'red' : 'blue')">
        {{ row.action || '—' }}
        </el-tag>
        <div v-if="row.expireTime" class="muted">
        至 {{ formatTime(row.expireTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="reason" label="原因" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="detail" label="说明" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="tokenFingerprint" label="令牌指纹" show-overflow-tooltip>
        </el-table-column>
      </el-table>

            <template v-if="isMobile">
              <MobileCardList :items="audits" :loading="auditLoading" empty-description="还没有审计记录">
                <template #item="{ item }">
                  <div class="xf-mcard__head">
                    <div>
                      <div class="xf-mcard__title">{{ item.action || '—' }}</div>
                      <div class="xf-mcard__sub">{{ formatTime(item.createTime) }}</div>
                    </div>
                    <el-tag :type="xfTagType(item.action === 'DISABLE_TENANT' ? 'red' : 'blue')">
                      {{ item.sourceTenant || '—' }} → {{ item.targetTenant || '—' }}
                    </el-tag>
                  </div>
                  <div class="xf-mcard__rows">
                    <div class="xf-mcard__row">
                      <label>操作人</label>
                      <span>{{ item.operatorLogin || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>失效</label>
                      <span>{{ item.expireTime ? formatTime(item.expireTime) : '—' }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>原因</label>
                      <span>{{ item.reason || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>说明</label>
                      <span>{{ item.detail || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>指纹</label>
                      <span>{{ item.tokenFingerprint || '—' }}</span>
                    </div>
                  </div>
                </template>
              </MobileCardList>
            </template>
              <ListPager
              :page-num="auditPagination.current"
              :page-size="auditPagination.pageSize"
              :total="auditPagination.total"
              @change="handleAuditChange"
            />
          </el-tab-pane>
</template>

<style scoped lang="less">
@import './tenant-shared.less';
</style>
