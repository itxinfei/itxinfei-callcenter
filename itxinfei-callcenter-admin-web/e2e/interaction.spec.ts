import { expect, test } from '@playwright/test'

/**
 * 交互层：演示模式下关键页面的弹层开合与筛选交互。
 * 只做「存在性与可操作」断言，不提交表单（避免写入演示数据）。
 * 共享同一套演示数据与 dev server，串行执行避免并发互扰。
 */

test.describe.configure({ mode: 'serial' })

async function login(page: import('@playwright/test').Page) {
  await page.goto('/#/login')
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

  const modal = page.locator('.ant-modal-wrap:not([style*="display: none"]) .ant-modal')
  await expect(modal.locator('.ant-modal-title')).toHaveText('新建字典类型')
  // 必填项有星号标记
  await expect(modal.locator('.ant-form-item-required').first()).toBeVisible()

  await modal.locator('.ant-modal-close').click()
  // AntDV 关闭后 wrap 节点仍在、只是隐藏，按可见性断言
  await expect(page.locator('.ant-modal-wrap:not([style*="display: none"])')).toHaveCount(0)
})

test('租户后台对租户账号展示平台管理员门禁', async ({ page }) => {
  await login(page)
  await page.goto('/#/platform/tenant')

  // 演示登录的是租户账号（/tenant/current 返回 platform=false）。
  // 门禁在路由层（router/index.ts platformOnly：拒绝时落 404）——URL 级先拦，
  // 租户页内的「仅平台管理员可访问」卡片是纵深防御，正常链路走不到。
  await expect(page).toHaveURL(/#\/404/)
  await expect(page.locator('.not-found__code')).toHaveText('404')
})

test('操作日志：筛选区可输入可重置，空态提示正确', async ({ page }) => {
  await login(page)
  await page.goto('/#/system/log')

  // 筛选区两个「全部」输入框：操作标题、操作人
  const operName = page.getByPlaceholder('全部').nth(1)
  await operName.fill('admin')
  await expect(operName).toHaveValue('admin')
  await page.getByRole('button', { name: /重置$/ }).click()
  await expect(operName).toHaveValue('')

  // 演示数据没有日志，空态文案在表格内
  await expect(page.locator('.ant-table-tbody')).toContainText('还没有操作日志')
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
      await page.waitForTimeout(350)
      const overflow = await page.evaluate(
        () => document.body.scrollWidth - window.innerWidth
      )
      expect(overflow, `${width}px 下 ${path} 横向溢出 ${overflow}px`).toBeLessThanOrEqual(0)
    }
  }
})
