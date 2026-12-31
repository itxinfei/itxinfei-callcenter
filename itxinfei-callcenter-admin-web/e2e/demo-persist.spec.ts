import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 演示数据持久化（demo/store v2）：写操作落到浏览器 localStorage，刷新后仍在。
 * 自 v2 起所有演示域统一走 store：线路号码、大模型配置、坐席、话单、工单、质检、禁呼名单等。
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

test('演示数据：号码预留刷新后仍是预留状态', async ({ page }) => {
  await login(page)
  await page.goto('/#/calling/line-provider')

  const rows = page.locator('.xf-table-scroll--x940 .el-table__row')
  await rows.first().waitFor({ timeout: 15000 })
  const row = rows.first()
  await expect(row.locator('td').nth(2)).toHaveText('assigned')
  await row.getByText('预留', { exact: true }).click()

  const box = page.locator('.el-message-box')
  await box.locator('.el-message-box__btns').getByRole('button', { name: '预留', exact: true }).click()
  await expect(row.locator('td').nth(2)).toHaveText('reserved')

  await page.reload()
  await page.waitForURL(/#\/calling\/line-provider/)
  const after = page.locator('.xf-table-scroll--x940 .el-table__row').first()
  await after.waitFor({ timeout: 15000 })
  await expect(after.locator('td').nth(2)).toHaveText('reserved')
})

test('演示数据：模型改名刷新后仍生效', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/model')

  const row = page.locator('.el-table__row').first()
  await row.waitFor({ timeout: 15000 })
  await row.getByText('编辑', { exact: true }).click()

  const drawer = page.locator('.el-drawer:visible')
  await drawer.getByPlaceholder('如 实时多模态-主力').fill('持久化验证模型')
  await drawer.getByRole('button', { name: '保存', exact: true }).click()
  await expect(page.locator('.el-message').first()).toContainText('模型已更新')

  await page.reload()
  await page.waitForURL(/#\/ivr\/model/)
  await expect(page.getByText('持久化验证模型').first()).toBeVisible({ timeout: 15000 })
})
