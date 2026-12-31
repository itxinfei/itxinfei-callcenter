<script setup lang="ts">
import { computed } from 'vue'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import ListPager from '@/components/ListPager.vue'
import { xfTagType } from '@/consts/status'
import type { PlatformTenant } from '@/apis/platform'

interface TenantQueryModel {
  tenantCode: string
  tenantName: string
  enabled: number | undefined
  pageNum: number
  pageSize: number
}

interface PaginationModel {
  current: number
  pageSize: number
  total: number
}

const props = defineProps<{
  filtersOpen: boolean
  isMobile: boolean
  isNarrowTable: boolean
  tenantQuery: TenantQueryModel
  tenants: PlatformTenant[]
  tenantLoading: boolean
  tenantLoadError: boolean
  tenantHasFilter: boolean
  tenantEmptyText: string
  tenantPagination: PaginationModel
  formatTime: (value?: number | string | null) => string
  formatDate: (value?: number | string | null) => string
  isEnabled: (record: PlatformTenant) => boolean
  searchTenants: () => void
  resetTenants: () => void
  fetchTenants: () => void
  fetchAudits: () => void
  openCreate: () => void
  confirmEnter: (record: PlatformTenant) => void
  openQuota: (record: PlatformTenant) => void
  openStatus: (record: PlatformTenant) => void
  confirmDelete: (record: PlatformTenant) => void
  handleTenantChange: (current?: number, pageSize?: number) => void
}>()

const emit = defineEmits<{
  (e: 'update:filtersOpen', value: boolean): void
}>()

/* 手机筛选折叠由父页持有，这里只做同名的可写别名，模板表达式保持原样 */
const filtersOpen = computed({
  get: () => props.filtersOpen,
  set: (value) => emit('update:filtersOpen', value)
})
</script>

<template>
          <el-tab-pane name="tenant" label="租户列表">
            <div class="toolbar">
              <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
                <Filter />
                {{ filtersOpen ? '收起' : '筛选' }}
              </el-button>
              <template v-if="!isMobile || filtersOpen">
                <div class="xf-field">
                  <span class="xf-field__label">编码</span>
                  <el-input class="xf-w-130"
 v-model="tenantQuery.tenantCode"
 clearable
 placeholder="全部"
                    @keyup.enter="searchTenants"
                  />
                </div>
                <div class="xf-field">
                  <span class="xf-field__label">名称</span>
                  <el-input class="xf-w-160"
 v-model="tenantQuery.tenantName"
 clearable
 placeholder="全部"
                    @keyup.enter="searchTenants"
                  />
                </div>
                <div class="xf-field">
                  <span class="xf-field__label">状态</span>
                  <el-select class="xf-w-110"
 v-model="tenantQuery.enabled"
 clearable
 placeholder="全部"
                    
                  >
<el-option v-for="(opt, optIdx) in [
                      { label: '启用', value: 1 },
                      { label: '停用', value: 0 }
                    ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
                </div>
              </template>
              <el-button v-if="!isMobile || filtersOpen" type="primary" @click="searchTenants">查询</el-button>
              <el-button v-if="!isMobile || filtersOpen" @click="resetTenants">重置</el-button>
              <div class="toolbar__right">
                <el-button :aria-label="isMobile ? '刷新' : undefined" @click="fetchTenants(); fetchAudits()">
                  <Refresh />
                  <span v-if="!isMobile">刷新</span>
                </el-button>
                <el-button type="primary" @click="openCreate">
                  <Plus />
                  {{ isMobile ? '新建' : '新建租户' }}
                </el-button>
              </div>
            </div>

            <el-table v-if="!isMobile" :data="tenants" v-loading="tenantLoading" row-key="tenantCode" size="small">
<el-table-column v-if="isNarrowTable" label="租户" width="150">
        <template #default="{ row }">
        <div class="tenant-name">{{ row.tenantName }}</div>
        <div class="tenant-code">{{ row.tenantCode }}</div>
        <div class="tenant-created" :title="formatTime(row.createTime)">
        创建 {{ formatDate(row.createTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="联系人" width="110">
        <template #default="{ row }">
        <div>{{ row.contactName || '—' }}</div>
        <div class="muted">{{ row.contactPhone || '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(isEnabled(row) ? 'green' : 'default')">
        {{ isEnabled(row) ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="到期时间" width="110">
        <template #default="{ row }">
        {{ formatTime(row.expireTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="confirmEnter(row)">进入</a>
        <a @click="openQuota(row)">配额</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 key="status"
        :disabled="row.tenantCode === '000000' && isEnabled(row)"
        @click="row.tenantCode !== '000000' && openStatus(row)"
        >
        {{ isEnabled(row) ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmDelete(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="租户">
        <template #default="{ row }">
        <div class="tenant-name">{{ row.tenantName }}</div>
        <div class="tenant-code">{{ row.tenantCode }}</div>
        <div class="tenant-created" :title="formatTime(row.createTime)">
        创建 {{ formatDate(row.createTime) }}
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="联系人">
        <template #default="{ row }">
        <div>{{ row.contactName || '—' }}</div>
        <div class="muted">{{ row.contactPhone || '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(isEnabled(row) ? 'green' : 'default')">
        {{ isEnabled(row) ? '启用' : '停用' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="accountNumber" label="账号额度" align="right">
        <template #default="{ row }">
        <span>{{ row.accountNumber === -1 ? '不限' : (row.accountNumber ?? '—') }}</span>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="资源用量" align="right">
        <template #default="{ row }">
        <div class="usage">
        <span>坐席 {{ row.seatCount ?? 0 }}</span>
        <span>技能组 {{ row.skillCount ?? 0 }}</span>
        <span>DID {{ row.didCount ?? 0 }}</span>
        <span>线路 {{ row.trunkCount ?? 0 }}</span>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="到期时间">
        <template #default="{ row }">
        {{ formatTime(row.expireTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="操作" width="195">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="confirmEnter(row)">进入</a>
        <a @click="openQuota(row)">配额</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item
 key="status"
        :disabled="row.tenantCode === '000000' && isEnabled(row)"
        @click="row.tenantCode !== '000000' && openStatus(row)"
        >
        {{ isEnabled(row) ? '停用' : '启用' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmDelete(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="tenantEmptyText">
        <template #action>
        <el-button v-if="tenantLoadError" link @click="fetchTenants">重新加载</el-button>
        <el-button v-else-if="tenantHasFilter" link @click="resetTenants">清空筛选</el-button>
        <el-button v-else type="primary" @click="openCreate">新建租户</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>

            <template v-if="isMobile">
              <MobileCardList :items="tenants" :loading="tenantLoading" :empty-description="tenantEmptyText">
                <template #empty-action>
                  <el-button v-if="tenantLoadError" link @click="fetchTenants">重新加载</el-button>
                  <el-button v-else-if="tenantHasFilter" link @click="resetTenants">清空筛选</el-button>
                  <el-button v-else type="primary" @click="openCreate">新建租户</el-button>
                </template>
                <template #item="{ item }">
                  <div class="xf-mcard__head">
                    <div>
                      <div class="xf-mcard__title">{{ item.tenantName }}</div>
                      <div class="xf-mcard__sub">{{ item.tenantCode }}</div>
                    </div>
                    <el-tag :type="xfTagType(isEnabled(item) ? 'green' : 'default')">
                      {{ isEnabled(item) ? '启用' : '停用' }}
                    </el-tag>
                  </div>
                  <div class="xf-mcard__rows">
                    <div class="xf-mcard__row">
                      <label>联系人</label>
                      <span>{{ item.contactName || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>电话</label>
                      <span>{{ item.contactPhone || '—' }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>账号额度</label>
                      <span>{{ item.accountNumber === -1 ? '不限' : (item.accountNumber ?? '—') }}</span>
                    </div>
                    <div class="xf-mcard__row">
                      <label>到期</label>
                      <span>{{ formatTime(item.expireTime) }}</span>
                    </div>
                    <div class="xf-mcard__row xf-mcard__row--full">
                      <label>用量</label>
                      <span>坐席 {{ item.seatCount ?? 0 }} · 技能组 {{ item.skillCount ?? 0 }} · DID {{ item.didCount ?? 0 }} · 线路 {{ item.trunkCount ?? 0 }}</span>
                    </div>
                  </div>
                  <div class="xf-mcard__actions">
                    <a @click="confirmEnter(item)">进入</a>
                    <a @click="openQuota(item)">配额</a>
                    <el-dropdown trigger="click" placement="top-end">
                      <a @click.prevent>更多</a>
                      <template #dropdown>
                        <el-dropdown-menu>
                          <el-dropdown-item
 key="status"
                            :disabled="item.tenantCode === '000000' && isEnabled(item)"
                            @click="item.tenantCode !== '000000' && openStatus(item)"
                          >
                            {{ isEnabled(item) ? '停用' : '启用' }}
                          </el-dropdown-item>
                        </el-dropdown-menu>
                      </template>
                    </el-dropdown>
                    <a class="danger-link" @click="confirmDelete(item)">删除</a>
                  </div>
                </template>
              </MobileCardList>
            </template>
              <ListPager
              :page-num="tenantPagination.current"
              :page-size="tenantPagination.pageSize"
              :total="tenantPagination.total"
              @change="handleTenantChange"
            />
          </el-tab-pane>
</template>

<style scoped lang="less">
@import './tenant-shared.less';

.tenant-name {
  font-weight: 600;
  color: var(--xf-text-1);
}

.tenant-code {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.tenant-created {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.usage {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap-2xs) var(--xf-gap);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
