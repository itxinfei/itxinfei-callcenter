import { expect, test, type Page } from '@playwright/test'
import { passDemoGate, waitOverflowStable } from './utils'

/**
 * 布局巡检：全站路由 × 三档宽度，量化「横向溢出 / 卡片溢出 / 表格横滚 / 工具条折行 / 行操作折行」。
 *
 * 为什么单独一份：smoke.spec.ts 只盯 3 个页面的横向滚动，做一次 UI 规范化要逐页看，
 * 人工点一遍太慢，这里把量法固定下来，改完样式跑一条命令就能回归。
 *
 * 用法：npm run ui:audit
 * 口径（判定为失败，必须修）：
 *   - docOver > 0      页面级横向滚动，说明内容比视口宽
 *   - cardOver > 0     移动卡片内容溢出卡片右边界
 * 只作为提示打印（不算失败，需人工判断是否可接受）：
 *   - tableHScroll     表格容器内部横向滚动（窄屏表格列宽总和超容器）
 *   - toolbarRows      工具条按钮占了几行（>1 说明这一行放不下）
 *   - actionTall       行操作单元格高度 > 40px（内容折行）
 */

/** 路由清单与 src/router/index.ts 保持一致（去掉 /、/login、/:pathMatch 与布局重定向） */
const PAGES = [
  '/dashboard',
  '/calling/workbench',
  '/calling/seat',
  '/calling/seat-schedule',
  '/calling/skill',
  '/calling/trunk',
  '/calling/line-provider',
  '/calling/number',
  '/calling/did',
  '/calling/voice',
  '/calling/schedule',
  '/calling/route',
  '/calling/cdr',
  '/calling/monitor',
  '/calling/monitor-wallboard',
  '/calling/outbound',
  '/calling/dnc',
  '/calling/dnc-override',
  '/calling/quiet-period',
  '/calling/intercept-log',
  '/calling/billing-rate',
  '/calling/billing-budget',
  '/calling/report',
  '/calling/summary',
  '/calling/sla',
  '/calling/worktime',
  '/calling/quality',
  '/calling/quality-sample',
  '/calling/eval',
  '/calling/customer',
  '/calling/notify',
  '/calling/ticket',
  '/ivr/flow',
  '/ivr/agent',
  '/ivr/skill',
  '/ivr/knowledge',
  '/ivr/model',
  '/ivr/prompt',
  '/ivr/variable',
  '/ivr/profile',
  '/platform/tenant',
  '/system/user',
  '/system/role',
  '/system/menu',
  '/system/org',
  '/system/dict',
  '/system/param',
  '/system/webhook',
  '/system/log',
  '/system/monitor-setting'
]

const TIERS = [
  { name: '1440', width: 1440, height: 900 },
  { name: '777', width: 777, height: 1000 },
  { name: '390', width: 390, height: 844 }
]

interface Row {
  page: string
  tier: string
  docOver: number
  cardOver: number
  tableHScroll: number
  toolbarRows: number
  actionTall: number
  fails: string[]
}

async function login(page: Page) {
  await page.goto('/#/login')
  await passDemoGate(page)
  await page.getByPlaceholder('请输入账号').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('123456')
  await page.getByPlaceholder('请输入租户编码，如 000000').fill('DEMO')
  const code = await page.evaluate(() => (window as any).__DEMO_CAPTCHA_CODE__?.() ?? '')
  await page.getByPlaceholder('输入右图字符').fill(code)
  await page.locator('button.login__submit').click()
  await expect(page).toHaveURL(/#\/dashboard/)
}

async function measure(page: Page, path: string, tier: string): Promise<Row> {
  await page.goto(`/#${path}`)
  const docOver = await waitOverflowStable(page)
  const extra = await page.evaluate(() => {
    const cards = Array.from(document.querySelectorAll('article.mobile-card'))
    const cardOver = cards.filter((c) => c.scrollWidth - c.clientWidth > 1).length
    const tableHScroll = Array.from(document.querySelectorAll('.el-table__body-wrapper'))
      .map((w) => w.scrollWidth - w.clientWidth)
      .filter((v) => v > 1).length
    // 只按「按钮」计行，并把 top 相差 8px 内的算同一行：
    // 输入框/筛选块各占一整行属正常，行内 baseline 的 6px 差也不是换行
    const btns = Array.from(document.querySelectorAll('.toolbar .el-button, .toolbar .el-dropdown'))
      .filter((b) => b.getBoundingClientRect().width > 0)
      .filter((b) => !b.closest('.el-dropdown-menu'))
      // .xf-help 是筛选区左侧的说明图标，比按钮矮 4~16px，算进去会把单行报成两行
      .filter((b) => !b.closest('.xf-help'))
      .map((b) => b.getBoundingClientRect().top)
      .sort((a, b) => a - b)
    let toolbarRows = 0
    let lastTop = Number.NEGATIVE_INFINITY
    for (const top of btns) {
      if (top - lastTop > 8) {
        toolbarRows += 1
        lastTop = top
      }
    }
    const actionTall = Array.from(document.querySelectorAll('.action-cell')).filter(
      (c) => c.getBoundingClientRect().height > 40
    ).length
    return { cardOver, tableHScroll, toolbarRows, actionTall }
  })
  const fails: string[] = []
  if (docOver > 0) fails.push(`页面横向溢出 ${docOver}px`)
  if (extra.cardOver > 0) fails.push(`${extra.cardOver} 张卡片内容溢出`)
  return { page: path, tier, docOver: Math.max(0, docOver), ...extra, fails }
}

async function auditTier(page: Page, tier: (typeof TIERS)[number]) {
  await page.setViewportSize({ width: tier.width, height: tier.height })
  const rows: Row[] = []
  for (const path of PAGES) {
    rows.push(await measure(page, path, tier.name))
  }
  // 提示项只打印不判失败，避免把「内容多按钮就多一行」这类取舍当成缺陷
  const noisy = rows.filter((r) => r.tableHScroll > 0 || r.toolbarRows > 1 || r.actionTall > 0)
  if (noisy.length) {
    console.log(`\n[${tier.name}px] 需要人工确认的提示项：`)
    console.table(
      noisy.map((r) => ({
        页面: r.page,
        表格横滚: r.tableHScroll,
        工具条行数: r.toolbarRows,
        行操作折行: r.actionTall
      }))
    )
  }
  const fails = rows.filter((r) => r.fails.length > 0)
  expect(
    fails.map((r) => `${r.tier}px ${r.page}: ${r.fails.join('、')}`),
    `${tier.name}px 下存在布局缺陷`
  ).toEqual([])
  return rows.length
}

for (const tier of TIERS) {
  test(`布局巡检 ${tier.name}px（${PAGES.length} 个页面）`, async ({ page }) => {
    test.setTimeout(600_000)
    await login(page)
    await auditTier(page, tier)
  })
}
