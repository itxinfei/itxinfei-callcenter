import type { Page } from '@playwright/test'

/**
 * 等横向溢出量稳定后再取样。
 *
 * 背景：playwright.config.ts 未指定 workers，多 个 spec 文件会并行跑、共用同一个 Vite
 * dev server；原来用固定 waitForTimeout(350~400) 等渲染，资源竞争下可能等不够，
 * scrollWidth 还在变就取样，导致横向滚动用例偶发假失败（2026-12-30 实测记录）。
 *
 * 做法：先等网络空闲，再轮询 `body.scrollWidth - innerWidth`，连续三次读数相同
 * （累计 ≥80ms）才认为布局稳定。超时返回当前值，由调用方的断言判成败，不在这里吞掉。
 */
export async function waitOverflowStable(page: Page, maxMs = 5000): Promise<number> {
  await page.waitForLoadState('networkidle').catch(() => {})
  const start = Date.now()
  let prev = Number.NaN
  let sameSince = 0
  for (;;) {
    const overflow = await page.evaluate(
      () => document.body.scrollWidth - window.innerWidth
    )
    const now = Date.now()
    if (Number.isNaN(prev)) {
      sameSince = now
    } else if (overflow === prev) {
      if (now - sameSince >= 80) return overflow
    } else {
      sameSince = now
    }
    prev = overflow
    if (now - start >= maxMs) return overflow
    await page.waitForTimeout(60)
  }
}
