import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 「重置演示数据」链路：清掉本机演示改动，回到出厂样例。
 * 关键回归点：v2 与 v1 两个存储键都要清掉。只清 v2 时，bootstrap 会把 v1 旧三表
 * （坐席 / 话单 / 外呼）当迁移数据读回来，表现为「重置完旧数据又活了」。
 */

// 与 demo/store.ts 保持一致（v1 键在该文件内未导出）
const KEY_V2 = 'itxinfei-callcenter:demo:admin:v2'
const KEY_V1 = 'itxinfei-callcenter:demo:admin:v1'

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

test('重置演示数据：清空 v2 与 v1 键并回到出厂样例', async ({ page }) => {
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

  // 造出 v1 老数据：只有从 v1 升上来的浏览器才有这个键
  await page.evaluate(
    (key) => window.localStorage.setItem(key, JSON.stringify({ version: 1, seats: [], cdr: [], outbound: [] })),
    KEY_V1
  )
  expect(await page.evaluate((key) => window.localStorage.getItem(key), KEY_V2)).not.toBeNull()
  expect(await page.evaluate((key) => window.localStorage.getItem(key), KEY_V1)).not.toBeNull()

  // 左下角悬浮钮会弹原生 confirm
  page.once('dialog', (dialog) => void dialog.accept())
  await page.locator('#xf-demo-reset').click()
  await page.waitForURL(/#\/calling\/line-provider/)

  const after = page.locator('.xf-table-scroll--x940 .el-table__row').first()
  await after.waitFor({ timeout: 15000 })
  await expect(after.locator('td').nth(2)).toHaveText('assigned')

  // v2 会在刷新后被 bootstrap 用出厂种子重建，存在即正常；必须消失的是 v1
  expect(await page.evaluate((key) => window.localStorage.getItem(key), KEY_V2)).not.toBeNull()
  expect(await page.evaluate((key) => window.localStorage.getItem(key), KEY_V1)).toBeNull()
})
