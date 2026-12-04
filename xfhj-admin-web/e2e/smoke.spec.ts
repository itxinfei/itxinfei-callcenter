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
  // Ant Design Vue 会自动在两个汉字间插空格，accessible name 是「登 录」，按 class 定位最稳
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
  await expect(page.locator('.toolbar__title')).toHaveText('工单')

  await page.goto('/#/calling/notify')
  await expect(page.locator('.notify-page')).toBeVisible()
  // 演示数据有未读通知
  await expect(page.locator('.notify-row--unread').first()).toBeVisible()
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
