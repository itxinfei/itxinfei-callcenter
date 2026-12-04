import { defineConfig, devices } from '@playwright/test'

/**
 * E2E 配置：演示模式起本地 Vite（端口 3008），请求被 demo/mock 接管，不依赖后端。
 *
 * 只在本地/CI 跑冒烟：登录、页面可达、关键列表渲染、无横向滚动。
 */
export default defineConfig({
  testDir: './e2e',
  timeout: 30_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: 'http://127.0.0.1:3008',
    trace: 'on-first-retry'
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'] } }
  ],
  webServer: {
    command: 'npm run dev:demo',
    url: 'http://127.0.0.1:3008',
    reuseExistingServer: !process.env.CI,
    timeout: 120_000
  }
})
