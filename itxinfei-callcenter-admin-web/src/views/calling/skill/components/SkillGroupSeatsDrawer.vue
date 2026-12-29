<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  assignSkillSeats,
  listSkillSeats,
  removeSkillSeat,
  type SeatSkill,
  type SkillGroup
} from '@/apis/skill'
import { pageSeats, SEAT_STATUS_OPTIONS, type Seat } from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import { SEAT_STATUS_COLOR, xfTagType } from '@/consts/status'

const props = defineProps<{
  open: boolean
  currentGroup: SkillGroup | null
  isMobile: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

/* ---------------------------- 坐席分配 ---------------------------- */
const seatsLoading = ref(false)
const groupSeats = ref<SeatSkill[]>([])
const seatOptions = ref<Seat[]>([])
const selectedSeatIds = ref<Id[]>([])
/** 坐席 -> 技能等级。重新打开抽屉时从已有关系回填，保存时避免把用户设过的等级覆盖成 1 */
const levelMap = reactive<Record<Id, number>>({})

/** 等级 1 最高，后端限制在 1-100 */
function normalizeLevel(value?: number | null) {
  if (!value || value < 1) return 1
  if (value > 100) return 100
  return Math.floor(value)
}

/** 加载令牌：连续打开不同技能组时，先发的请求后返回也不得覆盖当前组的数据 */
let seatsLoadToken = 0

async function loadGroupSeats() {
  if (!props.currentGroup?.id) return
  const groupId = props.currentGroup.id
  const token = ++seatsLoadToken
  seatsLoading.value = true
  try {
    const res = await listSkillSeats(groupId)
    if (token !== seatsLoadToken) return
    groupSeats.value = res.data ?? []
    selectedSeatIds.value = groupSeats.value.map((item) => item.seatId)
    groupSeats.value.forEach((item) => {
      levelMap[item.seatId] = normalizeLevel(item.level)
    })
  } catch (e) {
    if (token === seatsLoadToken) {
      groupSeats.value = []
      message.error(getErrorMessage(e))
    }
  } finally {
    if (token === seatsLoadToken) seatsLoading.value = false
  }
}

/** 分页拉全量启用坐席，避免单页 200 条截断导致漏选 */
async function loadSeatOptions() {
  const pageSize = 200
  const maxPages = 50
  const all: Seat[] = []
  try {
    for (let pageNum = 1; pageNum <= maxPages; pageNum++) {
      const res = await pageSeats({ pageNum, pageSize, enabled: true })
      const list = res.data?.list ?? []
      all.push(...list)
      const total = res.data?.total ?? all.length
      if (list.length < pageSize || all.length >= total) break
    }
    seatOptions.value = all.filter((seat) => seat.id != null)
  } catch (e) {
    seatOptions.value = []
    message.error(getErrorMessage(e))
  }
}

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    selectedSeatIds.value = []
    await Promise.all([loadGroupSeats(), loadSeatOptions()])
  }
)

async function saveSeats() {
  if (!props.currentGroup?.id) return
  try {
    await assignSkillSeats(
      props.currentGroup.id,
      selectedSeatIds.value.map((seatId) => ({ seatId, level: normalizeLevel(levelMap[seatId]) }))
    )
    message.success('已保存坐席分配')
    emit('saved')
    await loadGroupSeats()
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function deleteSeat(item: SeatSkill) {
  const group = props.currentGroup
  const groupId = group?.id
  if (!group || groupId === undefined) return
  confirmAction({
    title: '移出技能组',
    content: `确认把坐席 ${item.name || item.seatNo} 移出「${group.name}」？移出后该坐席不再接这个组的排队电话。`,
    okText: '移出',
    onOk: async () => {
      try {
        await removeSkillSeat(groupId, item.seatId)
        delete levelMap[item.seatId]
        message.success('已移出技能组')
        emit('saved')
        await loadGroupSeats()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

const seatsVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
    <el-drawer
 v-model="seatsVisible"
      :title="`坐席分配 · ${currentGroup?.name || ''}`"
      :size="isMobile ? '100%' : 640"
    >
      <div class="seats">
        <div class="seats__hint">
          勾选即为该技能组成员；等级可在下表调整（1 最高）；保存按覆盖式写入，取消勾选会被移出。
        </div>
        <el-select class="xf-w-full"
 v-model="selectedSeatIds"
 multiple
 clearable
 placeholder="选择坐席"
          

          
        >
<el-option v-for="(opt, optIdx) in 
 seatOptions.map((seat) => ({
 label: `${seat.seatNo} ${seat.name}${seat.extension ? ' · ' + seat.extension : ''}`,
 value: seat.id as Id
            }))
          " :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <div class="seats__actions">
          <el-button type="primary" @click="saveSeats">保存分配</el-button>
          <el-button :loading="seatsLoading" @click="loadGroupSeats">刷新</el-button>
        </div>

        <el-table :data="groupSeats" v-loading="seatsLoading" row-key="seatId" size="small">
<el-table-column prop="seatNo" label="工号">
        </el-table-column>
        <el-table-column prop="name" label="姓名">
        </el-table-column>
        <el-table-column prop="extension" label="分机">
        </el-table-column>
        <el-table-column label="等级">
        <template #default="{ row }">
        <el-input-number class="xf-w-80"
 v-model="levelMap[row.seatId]"
        :min="1"
        :max="100"
        :precision="0"
 size="small"
        />
        </template>
        </el-table-column>
        <el-table-column label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status ?? 0])">
        {{ SEAT_STATUS_OPTIONS.find((item) => item.value === row.status)?.label || '离线' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
        <template #default="{ row }">
        <a class="danger-link" @click="deleteSeat(row)">移出</a>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="该技能组还没有坐席" />
        </template>
      </el-table>
      </div>
    </el-drawer>
</template>

<style scoped lang="less">
@import './skill-group-shared.less';

.seats__hint {
  margin-bottom: var(--xf-gap);
  font-size: var(--xf-font-xs);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.seats__actions {
  display: flex;
  gap: var(--xf-gap);
  margin: var(--xf-gap-md) 0;
}
</style>
