import {
  ROUTE_DIRECTION_OPTIONS,
  ROUTE_TARGET_OPTIONS,
  type CallRoute,
} from '@/apis/route'
import type { CallSchedule } from '@/apis/schedule'
import type { Seat } from '@/apis/seat'
import type { SkillGroup } from '@/apis/skill'
import type { VoiceFile } from '@/apis/voice'
import type { CallTrunk } from '@/apis/trunk'
import type { Id } from '@/apis/types'

/** 路由列表查询条件（与接口 RouteQuery 同构，本地补默认值） */
export interface RouteListQuery {
  name: string
  routeNum: string
  type: number | undefined
  routeType: number | undefined
  enabled: boolean | undefined
  pageNum: number
  pageSize: number
}

/** 路由页各下拉与回显共用的基础数据：日程、坐席、技能组、放音、中继 */
export interface RouteOptionSets {
  schedules: CallSchedule[]
  seats: Seat[]
  skills: SkillGroup[]
  voices: VoiceFile[]
  trunks: CallTrunk[]
}

/** 方向回显：查不到按呼入处理（与原页一致） */
export function directionLabel(value?: number) {
  return (
    ROUTE_DIRECTION_OPTIONS.find((item) => item.value === value)?.label ??
    '呼入'
  )
}

/** 目标类型回显：查不到按技能组处理（与原页一致） */
export function targetTypeLabel(value?: number) {
  return (
    ROUTE_TARGET_OPTIONS.find((item) => item.value === value)?.label ?? '技能组'
  )
}

/** 目标值回显示中文名，查不到就退回原始 ID / 地址 */
export function targetValueLabel(record: CallRoute, options: RouteOptionSets) {
  const value = record.routeValue
  if (record.routeType === 1) {
    const seat = options.seats.find((item) => String(item.id) === value)
    return seat ? `${seat.name}（${value}）` : value
  }
  if (record.routeType === 4) {
    const skill = options.skills.find((item) => String(item.id) === value)
    return skill ? skill.name : value
  }
  if (record.routeType === 5) {
    const voice = options.voices.find((item) => String(item.id) === value)
    return voice ? voice.name : value
  }
  if (record.routeType === 2) {
    const trunk = options.trunks.find((item) => item.endpoint === value)
    return trunk ? `${trunk.name}（${value}）` : value
  }
  return value
}

/** 生效日程回显：不限 / 名称 / #ID */
export function scheduleLabel(
  id: Id | null | undefined,
  schedules: CallSchedule[],
) {
  if (!id) return '不限'
  return schedules.find((item) => item.id === id)?.name ?? `#${id}`
}
