import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 技能组（/calling/skill）在演示环境的完整闭环：新建 / 改名 / 坐席分配 / 删除。
 * 这些写分支原先缺 mock 实现，页面点了保存也不落盘；现在断言刷新后仍在。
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

async function openSkillPage(page: import('@playwright/test').Page) {
  await page.goto('/#/calling/skill')
  // 页面只有一张卡片，列表行以种子技能组收尾
  await expect(page.getByText('售前咨询组')).toBeVisible()
}

test('技能组：新建、改名、分配坐席、删除全链路且刷新后保留', async ({ page }) => {
  await login(page)
  await openSkillPage(page)

  const rows = page.locator('.xf-page > .xf-card .el-table__row')
  await expect(rows).toHaveCount(3)

  /* ---- 新建 ---- */
  await page.getByRole('button', { name: '新建技能组' }).click()
  const drawer = page.locator('.el-drawer:visible')
  await expect(drawer).toBeVisible()
  await drawer.getByPlaceholder('如：售后一组').fill('验收技能组')
  await drawer.locator('.xf-drawer-footer').getByRole('button', { name: '保存' }).click()
  await expect(page.locator('.el-message').first()).toContainText('已新增')

  const created = page.locator('.xf-page > .xf-card .el-table__row').filter({ hasText: '验收技能组' })
  await expect(created).toHaveCount(1)

  /* ---- 改名 ---- */
  await created.getByText('编辑', { exact: true }).click()
  const editDrawer = page.locator('.el-drawer:visible')
  await expect(editDrawer).toContainText('编辑技能组')
  await editDrawer.getByPlaceholder('如：售后一组').fill('验收技能组-改名')
  await editDrawer.locator('.xf-drawer-footer').getByRole('button', { name: '保存' }).click()
  await expect(page.locator('.el-message').first()).toContainText('已更新')

  const renamed = page.locator('.xf-page > .xf-card .el-table__row').filter({ hasText: '验收技能组-改名' })
  await expect(renamed).toHaveCount(1)

  /* ---- 分配坐席并验证持久化 ---- */
  await renamed.getByText('坐席', { exact: true }).click()
  const seatsDrawer = page.locator('.el-drawer:visible')
  await expect(seatsDrawer).toContainText('坐席分配')
  await seatsDrawer.locator('.el-select').first().click()
  const option = page.locator('.el-select-dropdown:visible .el-select-dropdown__item').first()
  await option.click()
  // 收起下拉，再点保存
  await seatsDrawer.locator('.seats__hint').click()
  await seatsDrawer.getByRole('button', { name: '保存分配' }).click()
  await expect(page.locator('.el-message').first()).toContainText('已保存坐席分配')
  const seatRows = seatsDrawer.locator('.el-table__row')
  await expect(seatRows.first()).toBeVisible()

  // 关掉抽屉刷新页面：成员关系必须还在（写分支真落盘，不是只改内存）
  await seatsDrawer.locator('.el-drawer__close-btn').click()
  await page.reload()
  await openSkillPage(page)
  await page
    .locator('.xf-page > .xf-card .el-table__row')
    .filter({ hasText: '验收技能组-改名' })
    .getByText('坐席', { exact: true })
    .click()
  const reopened = page.locator('.el-drawer:visible')
  await expect(reopened.locator('.el-table__row').first()).toBeVisible()
  await reopened.locator('.el-drawer__close-btn').click()

  /* ---- 删除（级联清成员关系） ---- */
  await page
    .locator('.xf-page > .xf-card .el-table__row')
    .filter({ hasText: '验收技能组-改名' })
    .getByText('删除', { exact: true })
    .click()
  const box = page.locator('.el-message-box')
  await expect(box).toBeVisible()
  await expect(box).toContainText('确认删除「验收技能组-改名」')
  await box.locator('.el-message-box__btns').getByRole('button', { name: '删除', exact: true }).click()
  await expect(page.locator('.el-message').first()).toContainText('已删除技能组')
  await expect(page.locator('.xf-page > .xf-card .el-table__row').filter({ hasText: '验收技能组-改名' })).toHaveCount(0)
})
