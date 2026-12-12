import { defineConfig, devices } from '@playwright/test'

/**
 * E2E 配置：演示模式起本地 Vite（端口 3009），请求被 demo/mock 接管，不依赖后端。
 *
 * 只在本地/CI 跑冒烟：登录、页面可达、关键列表渲染、无横向滚动。
 * 默认用 3009 而不是 3008：3008 是本机日常正式 dev，strictPort 下会抢口失败。
 */
// 端口可用 E2E_PORT 覆盖（例如换一台机器或并行跑两套实例时）
const port = Number(process.env.E2E_PORT || 3009)
const baseURL = `http://127.0.0.1:${port}`

export default defineConfig({
  testDir: './e2e',
  timeout: 30_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL,
    trace: 'on-first-retry'
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'] } }
  ],
  webServer: {
    command: `npm run dev:demo -- --port ${port} --strictPort`,
    url: baseURL,
    reuseExistingServer: !process.env.CI,
    timeout: 120_000
  }
})
