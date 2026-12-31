import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 线路供应商号码资源：行内「预留 / 释放」的二次确认链。
 * 数据来自 demo/mock，不需要后端与数据库。
 */

async function login(page: import('@playwright/test').Page) {
  await page.goto('/#/login')
  await passDemoGate(page)
  await page.getByPlaceholder('请输入账号').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('123456')
  await page.getByPlaceholder('请输入租户编码，如 000000').fill('DEMO')
  // 演示模式强制图形验证码，码由页面暴露在 window.__DEMO_CAPTCHA_CODE__（仅 localhost）
  const code = await page.evaluate(() => (window as any).__DEMO_CAPTCHA_CODE__?.() ?? '')
  await page.getByPlaceholder('输入右图字符').fill(code)
  await page.locator('button.login__submit').click()
  await page.waitForURL(/#\/dashboard/)
}

test('号码资源：行内预留走二次确认并生效', async ({ page }) => {
  await login(page)
  await page.goto('/#/calling/line-provider')

  const rows = page.locator('.xf-table-scroll--x940 .el-table__row')
  await rows.first().waitFor({ timeout: 15000 })
  await expect(rows).toHaveCount(6)

  const row = rows.first()
  await expect(row.locator('td').nth(2)).toHaveText('assigned')
  await row.getByText('预留', { exact: true }).click()

  const box = page.locator('.el-message-box')
  await expect(box).toBeVisible()
  await expect(box).toContainText('确认预留「022-58560001」')
  await box
    .locator('.el-message-box__btns')
    .getByRole('button', { name: '预留', exact: true })
    .click()

  await expect(page.locator('.el-message').first()).toContainText('号码已预留（干跑）')
  await expect(row.locator('td').nth(2)).toHaveText('reserved')
})

test('号码资源：行内释放走二次确认并生效', async ({ page }) => {
  await login(page)
  await page.goto('/#/calling/line-provider')

  const rows = page.locator('.xf-table-scroll--x940 .el-table__row')
  await rows.first().waitFor({ timeout: 15000 })

  // 取一个已预留的号码（演示数据里 CMCC-REF-0002 为 reserved）
  const row = rows.filter({ hasText: 'CMCC-REF-0002' }).first()
  await expect(row.locator('td').nth(2)).toHaveText('reserved')
  await row.getByText('释放', { exact: true }).click()

  const box = page.locator('.el-message-box')
  await expect(box).toBeVisible()
  await expect(box).toContainText('确认释放「022-58560002」')
  await box
    .locator('.el-message-box__btns')
    .getByRole('button', { name: '释放', exact: true })
    .click()

  await expect(page.locator('.el-message').first()).toContainText('号码已释放（干跑）')
  await expect(row.locator('td').nth(2)).toHaveText('released')
})

test('线路供应商：状态卡渲染与线路测试弹层', async ({ page }) => {
  await login(page)
  await page.goto('/#/calling/line-provider')

  await expect(page.getByText('移动固话接入')).toBeVisible()
  await expect(page.getByText(/状态：/)).toBeVisible()

  await page.getByRole('button', { name: '线路测试' }).click()
  const dialog = page.locator('.el-dialog:visible')
  await expect(dialog).toBeVisible()
  await dialog.locator('.el-dialog__headerbtn').click()
  await expect(page.locator('.el-dialog:visible')).toHaveCount(0)
})
