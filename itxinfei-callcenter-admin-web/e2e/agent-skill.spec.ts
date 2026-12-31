import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 智能体技能：分页渲染与试跑评估。
 * 数据来自 demo/mock，不需要后端与数据库。
 */

async function login(page: import('@playwright/test').Page) {
  await page.goto('/#/login')
  await passDemoGate(page)
  await page.getByPlaceholder('请输入账号').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('123456')
  await page.getByPlaceholder('请输入租户编码，如 000000').fill('DEMO')
  const code = await page.evaluate(() => (window as any).__DEMO_CAPTCHA_CODE__?.() ?? '')
  await page.getByPlaceholder('输入右图字符').fill(code)
  await page.locator('button.login__submit').click()
  await page.waitForURL(/#\/dashboard/)
}

test('智能体技能：分页渲染出演示技能', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/skill')

  await expect(page.getByText('退款关键词拦截')).toBeVisible()
  await expect(page.locator('.el-table__row')).toHaveCount(4)
})

test('智能体技能：试跑给出命中结论', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/skill')

  const row = page.locator('.el-table__row').first()
  await row.waitFor({ timeout: 15000 })
  await row.getByText('更多', { exact: true }).click()

  const menu = page.locator('.el-dropdown-menu:visible')
  await expect(menu).toBeVisible()
  await menu.getByText('试跑', { exact: true }).click()

  const dialog = page.locator('.el-dialog:visible')
  await expect(dialog).toBeVisible()
  await dialog.getByPlaceholder('如 我要退订这个套餐').fill('我要退款')
  await dialog.getByRole('button', { name: '开始试跑', exact: true }).click()

  const alert = dialog.locator('.el-alert')
  await expect(alert).toBeVisible()
  await expect(alert).toContainText('条件命中')
})
