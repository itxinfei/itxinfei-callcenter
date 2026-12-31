import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 大模型配置：列表渲染、编辑保存、接入检测。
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

test('大模型配置：列表渲染出演示模型', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/model')

  const pane = page.getByRole('tabpanel', { name: '模型' })
  await expect(pane.getByText('通义千问 Qwen3.8-Flash（演示）').first()).toBeVisible()
  await expect(pane.getByText('DeepSeek-V3（演示）').first()).toBeVisible()
  await expect(pane.getByText('Kimi-K3.1-Pro（演示）').first()).toBeVisible()
})

test('大模型配置：编辑模型保存生效', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/model')

  const row = page.locator('.el-table__row').first()
  await row.waitFor({ timeout: 15000 })
  await row.getByText('编辑', { exact: true }).click()

  const drawer = page.locator('.el-drawer:visible')
  await expect(drawer).toBeVisible()
  await expect(drawer).toContainText('编辑模型')
  await drawer.getByPlaceholder('如 实时多模态-主力').fill('演示模型改名')
  await drawer.getByRole('button', { name: '保存', exact: true }).click()

  await expect(page.locator('.el-message').first()).toContainText('模型已更新')
  await expect(page.locator('.el-drawer:visible')).toHaveCount(0)
  await expect(page.getByText('演示模型改名')).toBeVisible()
})

test('大模型配置：厂商与协议下拉取到演示字典', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/model')

  const row = page.locator('.el-table__row').first()
  await row.waitFor({ timeout: 15000 })
  await row.getByText('编辑', { exact: true }).click()

  const drawer = page.locator('.el-drawer:visible')
  await expect(drawer).toBeVisible()

  // 字典接口 /core/dict/getDictListByType 由 demo/mock 提供，页面优先用字典、取不到回落前端常量。
  // filterable select 的 placeholder 不渲染到 input 属性上，只能按表单项标签定位。
  const providerItem = drawer.locator('.el-form-item').filter({ hasText: '厂商' }).first()
  await providerItem.locator('.el-select__wrapper').click()
  const providerMenu = page.locator('.el-select-dropdown:visible').last()
  await expect(providerMenu.getByText('深度求索 DeepSeek')).toBeVisible()
  // 14 = 与前端常量对齐的 13 项 + 演示专属「本地演示网关」，见到它即证明走的是 demo/mock
  await expect(providerMenu.locator('.el-select-dropdown__item')).toHaveCount(14)
  await expect(providerMenu.getByText('本地演示网关（demo-gateway）')).toBeVisible()

  const protocolItem = drawer.locator('.el-form-item').filter({ hasText: '接入协议' }).first()
  await protocolItem.locator('.el-select__wrapper').click()
  const protocolMenu = page.locator('.el-select-dropdown:visible').last()
  await expect(protocolMenu.getByText('级联（ASR+LLM+TTS）')).toBeVisible()
  await expect(protocolMenu.locator('.el-select-dropdown__item')).toHaveCount(5)
})

test('大模型配置：接入检测出结果', async ({ page }) => {
  await login(page)
  await page.goto('/#/ivr/model')

  const row = page.locator('.el-table__row').first()
  await row.waitFor({ timeout: 15000 })
  await row.getByText('检测', { exact: true }).click()

  const dialog = page.locator('.el-dialog:visible')
  await expect(dialog).toBeVisible()
  await expect(dialog).toContainText('检测结果 · ')
  await expect(dialog).toContainText('接入检测通过')
  await dialog.locator('.el-dialog__headerbtn').click()
  await expect(page.locator('.el-dialog:visible')).toHaveCount(0)
})
