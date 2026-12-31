import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 关键路径层：docs/08 §6-2 要求的五条路径 —— 登录 / 工作台 / 外呼 / 挂断 / 报表。
 *
 * 口径说明：全部跑在演示模式（mock 假数据），证明的是「页面链路走得通、交互有反馈」。
 * 呼叫的真实接通、挂断生效仍须 L5 仿真 / L7 真机验收 —— 本层用演示编排驱动
 * mock 的 originate/hangup 来走完「发起 → 通话中 → 挂断 → 回空闲」的界面闭环。
 *
 * 每例独立 browser context、串行共享 dev server，避免并发互扰。
 */

const SEAT_NAME = '王演示'
const DIAL_TARGET = '13800138000'

test.describe.configure({ mode: 'serial' })

/**
 * 每个用例独立 browser context，演示数据存在 localStorage 里因此天然互不污染，
 * 不需要手工清理；串行执行只为共用一个 dev server、便于看日志。
 */
async function freshLogin(page: import('@playwright/test').Page) {
  await page.goto('/#/login')
  await passDemoGate(page)
  await page.getByPlaceholder('请输入账号').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('123456')
  await page.getByPlaceholder('请输入租户编码，如 000000').fill('DEMO')
  // 演示模式强制图形验证码，读页面暴露的当前码再回填（见 smoke.spec.ts 同口径）
  const code = await page.evaluate(() => (window as any).__DEMO_CAPTCHA_CODE__?.() ?? '')
  await page.getByPlaceholder('输入右图字符').fill(code)
  await page.locator('button.login__submit').click()
  await expect(page).toHaveURL(/#\/dashboard/)
}

/** 按坐席姓名定位在岗表行 */
function seatRow(page: import('@playwright/test').Page, name: string) {
  return page.locator('.el-table__row').filter({ hasText: name })
}

test('路径一：登录进入今日运营概览', async ({ page }) => {
  await freshLogin(page)

  // 概览条六个数字：今日通话 / 接通率…，点哪块进哪页
  const glance = page.locator('.glance')
  await expect(glance).toBeVisible()
  await expect(glance.locator('.glance__label').filter({ hasText: '今日通话' })).toBeVisible()
  await expect(glance.locator('.glance__label').filter({ hasText: '接通率' })).toBeVisible()
})

test('路径二：工作台看到在岗坐席并可切换状态', async ({ page }) => {
  await freshLogin(page)
  await page.goto('/#/calling/workbench')

  // 在岗汇总卡先出来，表格里能看到种子坐席
  await expect(page.locator('.stat-card__label').filter({ hasText: '已签入' })).toBeVisible()
  const row = seatRow(page, '张接听')
  await expect(row).toBeVisible()

  // 小休(3) → 恢复空闲(1)：恢复后该行出现「签出」，说明状态切换生效
  // 按钮文案统一容忍插入空格，换组件库也不用心改正则
  await row.getByRole('button', { name: /恢[\s]*复空闲/ }).click()
  await expect(row.getByRole('button', { name: /签[\s]*出/ })).toBeVisible()
})

test('路径三+四：外呼发起后卡片转通话中，挂断后回空闲', async ({ page }) => {
  await freshLogin(page)
  await page.goto('/#/calling/workbench')

  const row = seatRow(page, SEAT_NAME)
  await expect(row.getByRole('button', { name: /拨[\s]*号/ })).toBeVisible()

  // 外呼：拨号弹层填被叫 → 呼叫 → 提示已发起，卡片出现「挂断」即视为已进入通话中
  await row.getByRole('button', { name: /拨[\s]*号/ }).click()
  const dial = page.locator('.el-dialog:visible')
  await expect(dial.locator('.el-dialog__title')).toContainText('外呼 · 8001')
  await dial.getByPlaceholder('手机号 / 座机号 / 内部分机').fill(DIAL_TARGET)
  await dial.getByRole('button', { name: /呼[\s]*叫/ }).click()
  await expect(page.locator('.el-message--success').filter({ hasText: '发起呼叫' })).toBeVisible()
  await expect(row.getByRole('button', { name: /挂[\s]*断/ })).toBeVisible()

  // 挂断：点挂断 → 成功提示 → 刷新后「挂断」消失，回到可签出/拨号的空闲态
  await row.getByRole('button', { name: /挂[\s]*断/ }).click()
  // 上一句提示还在 DOM 里没走，按文案过滤，避免多元素严格模式报错
  await expect(page.locator('.el-message--success').filter({ hasText: '已挂断' })).toBeVisible()
  // 挂断后页面自动回拉在岗表，不需要手工刷新；接通时的弹屏抽屉会挡指针，故不走工具栏按钮
  await expect(row.getByRole('button', { name: /挂[\s]*断/ })).toHaveCount(0)
  await expect(row.getByRole('button', { name: /拨[\s]*号/ })).toBeVisible()
})

test('路径五：报表页出统计卡与占比并可切维度', async ({ page }) => {
  await freshLogin(page)
  await page.goto('/#/calling/report')

  const labels = page.locator('.stat-card__label')
  await expect(labels.filter({ hasText: '通话总量' })).toBeVisible()
  await expect(labels.filter({ hasText: '接通率' })).toBeVisible()
  await expect(page.locator('.share-card__title')).toHaveText('AI 与人工服务占比')

  // 维度可切换且数据随维度重算（口径与后端 seat/line/queue 三档聚合一致）：默认按坐席/分机
  await expect(page.locator('.stat-card__label').filter({ hasText: '覆盖坐席/分机' })).toBeVisible()
  await expect(page.locator('.el-table__row')).toHaveCount(6) // 5 个分机 + (未分配)

  // 切到按线路：4 条中继线路
  await page.locator('.el-radio-button').filter({ hasText: '按线路' }).click()
  await expect(page.locator('.stat-card__label').filter({ hasText: '覆盖线路' })).toBeVisible()
  await expect(page.locator('.el-table__row')).toHaveCount(4)
  await expect(page.locator('.el-table__row').first().locator('td').first()).toContainText('移动CMCC')

  // 切到按队列：只统计转接腿（一次转接算一条；演示数据仅 1 次转人工）
  await page.locator('.el-radio-button').filter({ hasText: '按队列' }).click()
  await expect(page.locator('.stat-card__label').filter({ hasText: '覆盖转接队列' })).toBeVisible()
  await expect(page.locator('.el-table__row')).toHaveCount(1)
  await expect(page.locator('.el-table__row').first().locator('td').first()).toContainText('售后支持组')
})
