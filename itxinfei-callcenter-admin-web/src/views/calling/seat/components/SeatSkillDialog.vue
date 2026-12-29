<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  assignSkillSeats,
  listSkillGroups,
  listSkillSeats,
  removeSkillSeat,
  type SkillGroup
} from '@/apis/skill'
import type { Seat } from '@/apis/seat'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  seat: Seat | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const skillLoading = ref(false)
const skillSaving = ref(false)
const skillLoadError = ref(false)
const skillGroups = ref<SkillGroup[]>([])
const skillChecked = ref<string[]>([])
/** 打开时该坐席已在的组，保存时用来算差异 */
const skillOrigin = ref<string[]>([])

async function loadSkills(record: Seat) {
  if (!record.id) return
  skillLoadError.value = false
  skillChecked.value = []
  skillOrigin.value = []
  skillLoading.value = true
  try {
    const res = await listSkillGroups()
    skillGroups.value = res.data ?? []
    const seatId = String(record.id)
    const members = await Promise.all(
      skillGroups.value
        .filter((group) => group.id !== undefined)
        .map(async (group) => {
          try {
            const seats = await listSkillSeats(group.id as Id)
            return { id: String(group.id), member: (seats.data ?? []).some((item) => String(item.seatId) === seatId) }
          } catch {
            return { id: String(group.id), member: false }
          }
        })
    )
    const joined = members.filter((item) => item.member).map((item) => item.id)
    skillChecked.value = joined
    skillOrigin.value = [...joined]
  } catch (e) {
    skillLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    skillLoading.value = false
  }
}

watch(
  () => props.open,
  (open) => {
    if (!open || !props.seat) return
    loadSkills(props.seat)
  }
)

async function submitSkills() {
  const seatId = props.seat?.id
  if (!seatId) return
  skillSaving.value = true
  try {
    for (const group of skillGroups.value) {
      if (group.id === undefined) continue
      const key = String(group.id)
      const want = skillChecked.value.includes(key)
      const had = skillOrigin.value.includes(key)
      if (want && !had) await assignSkillSeats(group.id, [{ seatId, level: 1 }])
      if (!want && had) await removeSkillSeat(group.id, seatId)
    }
    message.success(
      skillChecked.value.length
        ? `已更新 ${skillChecked.value.length} 个技能组`
        : '已移出全部技能组，队列来电不会再派给该坐席'
    )
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    skillSaving.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" width="480px" :title="`技能组 · ${seat?.seatNo ?? ''} ${seat?.name ?? ''}`">
    <p class="tip">坐席必须至少在一个技能组里，队列来电才会派给他；不勾任何组等于只签入不接派单。</p>
    <div class="xf-spin-box" v-loading="skillLoading">
      <div v-if="skillLoadError" class="skill-empty">
        <EmptyState description="技能组没取到，稍后重试">
          <template #action>
            <el-button type="link" @click="loadSkills(seat as Seat)">重新加载</el-button>
          </template>
        </EmptyState>
      </div>
      <div v-else-if="!skillGroups.length" class="skill-empty">
        <EmptyState description="还没有技能组，先去「坐席与技能 → 技能组」建一个" />
      </div>
      <el-checkbox-group v-else v-model="skillChecked" class="skill-group">
        <el-checkbox v-for="group in skillGroups" :key="group.id" :value="String(group.id)">
          {{ group.name }}
          <span class="skill-queue">{{ group.queueName ? ` · 队列 ${group.queueName}` : ' · 未生成队列' }}</span>
        </el-checkbox>
      </el-checkbox-group>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="skillSaving" @click="submitSkills">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';

.skill-group {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
}

.skill-queue {
  color: var(--xf-text-3);
}

.skill-empty {
  padding: var(--xf-gap-lg) 0;
}
</style>
