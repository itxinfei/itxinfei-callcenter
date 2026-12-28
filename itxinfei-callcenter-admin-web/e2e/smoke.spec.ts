import { expect, test } from '@playwright/test'

/**
 * 冒烟：演示模式下登录并打开核心页面，确认渲染与布局口径。
 * 数据全部来自 demo/mock，不需要后端与数据库。
 */

async function login(page: import('@playwright/test').Page) {
  await page.goto('/#/login')
  await page.getByPlaceholder('请输入账号').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('123456')
  await page.getByPlaceholder('请输入租户编码，如 000000').fill('DEMO')
  // 演示模式强制图形验证码：页面把当前码暴露在 window.__DEMO_CAPTCHA_CODE__（仅 localhost），
  // 用例必须读它再回填，否则 onSubmit 会被 isDemo 分支直接拦下、停在登录页（O-T29-01）
  const code = await page.evaluate(() => (window as any).__DEMO_CAPTCHA_CODE__?.() ?? '')
  await page.getByPlaceholder('输入右图字符').fill(code)
  // Element Plus 不会给按钮文案插空格，但按 class 定位不依赖文案，最稳
  await page.locator('button.login__submit').click()
  await expect(page).toHaveURL(/#\/dashboard/)
}

test('登录进入工作台', async ({ page }) => {
  await login(page)
  await expect(page.locator('.hero__title')).toContainText('你好')
})

test('工单页与通知页可达且渲染', async ({ page }) => {
  await login(page)

  await page.goto('/#/calling/ticket')
  // 这页没有 .toolbar__title，页面标识是筛选区右上角的「新建工单」与列表数据
  await expect(page.getByRole('button', { name: '新建工单' })).toBeVisible()
  await expect(page.locator('article').first()).toContainText('TK-')

  await page.goto('/#/calling/notify')
  await expect(page.locator('.notify-page')).toBeVisible()
  // 演示数据有未读通知
  await expect(page.locator('.notify-row--unread').first()).toBeVisible()
})

test('工单详情抽屉可打开并关闭', async ({ page }) => {
  await login(page)

  await page.goto('/#/calling/ticket')
  // 等演示数据渲染完再点行内按钮
  await expect(page.locator('article').first()).toBeVisible()
  // 「详情」是无障碍树里的 generic[cursor=pointer]（非 button role），按文本点
  await page.locator('article').first().getByText('详情', { exact: true }).click()

  // Element Plus 的抽屉关闭后节点可能仍留在 DOM，必须按可见性断言
  const drawer = page.locator('.el-drawer:visible').first()
  await expect(drawer).toBeVisible()
  await expect(drawer.locator('.el-drawer__title')).toHaveText('工单详情')

  await drawer.locator('.el-drawer__close-btn').click()
  await expect(page.locator('.el-drawer:visible')).toHaveCount(0)
})

test('外呼任务页渲染出任务列表', async ({ page }) => {
  await login(page)

  await page.goto('/#/calling/outbound')
  await expect(page.getByRole('button', { name: '新建外呼任务' })).toBeVisible()
  // 演示数据有 3 条任务
  await expect(page.locator('.el-table__row')).toHaveCount(3)
})

test('IVR 流程管理页渲染出流程列表', async ({ page }) => {
  await login(page)

  await page.goto('/#/ivr/flow')
  // 页头与工具栏各有一个「新建流程」，accessible name 相同，取第一个
  await expect(page.getByRole('button', { name: '新建流程', exact: true }).first()).toBeVisible()
  await expect(page.locator('.el-table__row')).toHaveCount(2)
})

test('通话记录页渲染出概览与话单', async ({ page }) => {
  await login(page)

  await page.goto('/#/calling/cdr')
  await expect(page.locator('.stats-head__title')).toHaveText('通话概览')
  // 演示数据有 9 条话单
  await expect(page.locator('.el-table__row')).toHaveCount(9)
})

test('桌面与手机宽度都没有横向滚动', async ({ page }) => {
  await login(page)

  for (const width of [1280, 1440, 390]) {
    await page.setViewportSize({ width, height: 900 })
    for (const path of ['/#/dashboard', '/#/calling/ticket', '/#/calling/notify']) {
      await page.goto(path)
      await page.waitForTimeout(400)
      const overflow = await page.evaluate(
        () => document.body.scrollWidth - window.innerWidth
      )
      expect(overflow, `${width}px 下 ${path} 横向溢出 ${overflow}px`).toBeLessThanOrEqual(0)
    }
  }
})
