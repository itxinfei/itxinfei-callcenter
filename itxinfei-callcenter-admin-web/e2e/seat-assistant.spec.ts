import { expect, test } from '@playwright/test'

/**
 * 坐席实时助手 SSE 的鉴权头回归用例。
 *
 * 背景：SSE 走 fetch 流而不是 axios，拿不到请求拦截器拼的 Authorization；
 * 曾经在这里写死过 `xfjh` 前缀，与全局 token 前缀不一致，导致连接必然 401。
 * 这里在浏览器层拦截 SSE 请求，断言请求头确实使用项目统一的 `itxinfei-callcenter` 前缀。
 */
async function login(page: import('@playwright/test').Page) {
  await page.goto('/#/login')
  await page.getByPlaceholder('请输入账号').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('123456')
  await page.getByPlaceholder('请输入租户编码，如 000000').fill('DEMO')
  const code = await page.evaluate(() => (window as any).__DEMO_CAPTCHA_CODE__?.() ?? '')
  await page.getByPlaceholder('输入右图字符').fill(code)
  await page.locator('button.login__submit').click()
  await expect(page).toHaveURL(/#\/dashboard/)
}

test('实时助手 SSE 使用统一的 token 鉴权前缀', async ({ page }) => {
  const authorizationHeaders: string[] = []
  // 拦截 SSE：只记录请求头，不真的把流挂住
  await page.route('**/seat-assistant/stream*', async (route) => {
    const authorization = route.request().headers()['authorization']
    if (authorization) authorizationHeaders.push(authorization)
    await route.fulfill({ status: 200, contentType: 'text/event-stream', body: 'data: {}\n\n' })
  })

  await login(page)
  await page.goto('/#/calling/workbench')

  // 空闲坐席（demo 种子 8001）→ 拨号 → 接通后行内出现「AI 助手」
  await page.getByRole('button', { name: '拨号' }).first().click()
  await page.getByPlaceholder('手机号 / 座机号 / 内部分机').fill('13800138000')
  await page.locator('.ant-modal-footer .ant-btn-primary').click()

  // 通话建立后会自动弹「来电弹屏」抽屉，遮住列表，先关掉
  const popDrawer = page.locator('.ant-drawer-open')
  await expect(popDrawer).toBeVisible()
  await popDrawer.locator('.ant-drawer-close').click()
  await expect(page.locator('.ant-drawer-open')).toHaveCount(0)

  const assistantEntry = page.getByRole('button', { name: 'AI 助手' }).first()
  await expect(assistantEntry).toBeVisible()
  await assistantEntry.click()

  await expect.poll(() => authorizationHeaders.length).toBeGreaterThan(0)
  expect(authorizationHeaders[0]).toMatch(/^itxinfei-callcenter \S+$/)
})
