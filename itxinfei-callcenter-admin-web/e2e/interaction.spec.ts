import { expect, test } from '@playwright/test'
import { passDemoGate, waitOverflowStable } from './utils'

/**
 * 交互层：演示模式下关键页面的弹层开合与筛选交互。
 * 只做「存在性与可操作」断言，不提交表单（避免写入演示数据）。
 * 共享同一套演示数据与 dev server，串行执行避免并发互扰。
 */

test.describe.configure({ mode: 'serial' })

async function login(page: import('@playwright/test').Page) {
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

test('字典维护：打开新建类型弹层并关闭', async ({ page }) => {
  await login(page)
  await page.goto('/#/system/dict')

  // 左栏类型树先渲染出来，再点 header 里的「+」图标按钮（tooltip：新增字典类型）
  await expect(page.locator('.dict-types')).toBeVisible()
  await page.locator('.dict-types header button').first().click()

  // Element Plus 弹层：overlay/对话框关闭后会移出 DOM，统一按 :visible 断言
  const modal = page.locator('.el-dialog:visible')
  await expect(modal.locator('.el-dialog__title')).toHaveText('新建字典类型')
  // 必填项有 is-required 标记
  await expect(modal.locator('.el-form-item.is-required').first()).toBeVisible()

  await modal.locator('.el-dialog__headerbtn').click()
  await expect(page.locator('.el-dialog:visible')).toHaveCount(0)
})

test('租户后台对平台管理员开放', async ({ page }) => {
  await login(page)
  await page.goto('/#/platform/tenant')

  // 演示环境固定以平台管理员身份登录（否则租户管理页在路由层被 platformOnly 拦成 404，
  // 演示就看不成完整后台）；真实环境的账号隔离仍由后端 + router 的 platformOnly 保证。
  await expect(page).toHaveURL(/#\/platform\/tenant/)
  await expect(page.locator('.el-table__row').first()).toBeVisible()
})

test('操作日志：筛选区可输入可重置，空态提示正确', async ({ page }) => {
  await login(page)
  await page.goto('/#/system/log')

  // 筛选区两个「全部」输入框：操作标题、操作人
  const operName = page.getByPlaceholder('全部').nth(1)
  await operName.fill('不存在的操作人_zzz')
  await expect(operName).toHaveValue('不存在的操作人_zzz')
  await page.getByRole('button', { name: '查询' }).first().click()

  // 无匹配时表格给出空态提示（演示种子有日志，靠不存在的关键词触发空态）
  await expect(page.locator('.el-table__empty-text')).toContainText('当前筛选条件下没有匹配的操作日志')

  // 重置后恢复出数据
  await page.getByRole('button', { name: /重置$/ }).click()
  await expect(operName).toHaveValue('')
  await expect(page.locator('.el-table__row').first()).toBeVisible()
})

test('多页面在桌面与手机宽度都无横向滚动', async ({ page }) => {
  await login(page)

  const paths = [
    '/#/dashboard',
    '/#/calling/ticket',
    '/#/calling/notify',
    '/#/calling/cdr',
    '/#/calling/outbound',
    '/#/system/dict',
    '/#/platform/tenant',
    '/#/system/log'
  ]
  for (const width of [1280, 390]) {
    await page.setViewportSize({ width, height: 900 })
    for (const path of paths) {
      await page.goto(path)
      const overflow = await waitOverflowStable(page)
      expect(overflow, `${width}px 下 ${path} 横向溢出 ${overflow}px`).toBeLessThanOrEqual(0)
    }
  }
})
