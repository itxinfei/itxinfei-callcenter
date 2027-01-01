import { expect, test } from '@playwright/test'
import { passDemoGate } from './utils'

/**
 * 演示环境的两个音频端点必须回真二进制（audio/wav），不能是文本 Blob：
 *   - 语音库「试听」走 /voice/{id}/content
 *   - 话单详情「播放录音」走 /cdr/{id}/recording/content
 * 页面拿到的一直是文本 Blob 时，虽然不报错，但播放器里只有乱码，等于功能不可用。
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

/** 0.4 秒 8kHz 单声道静音 WAV：够浏览器解析出元数据即可 */
function silentWavBuffer(): Buffer {
  const dataSize = 8000 * 2 * 0.4
  const buffer = Buffer.alloc(44 + dataSize)
  buffer.write('RIFF', 0)
  buffer.writeUInt32LE(36 + dataSize, 4)
  buffer.write('WAVE', 8)
  buffer.write('fmt ', 12)
  buffer.writeUInt32LE(16, 16)
  buffer.writeUInt16LE(1, 20) // PCM
  buffer.writeUInt16LE(1, 22) // 单声道
  buffer.writeUInt32LE(8000, 24)
  buffer.writeUInt32LE(8000 * 2, 28)
  buffer.writeUInt16LE(2, 32)
  buffer.writeUInt16LE(16, 34)
  buffer.write('data', 36)
  buffer.writeUInt32LE(dataSize, 40)
  return buffer
}

test('语音库：上传音频回填文件ID并保存，试听拿到 audio/wav', async ({ page }) => {
  await login(page)
  await page.goto('/#/calling/voice')

  const rows = page.locator('.xf-page .el-table__row')
  await rows.first().waitFor({ timeout: 15000 })

  /* ---- 试听：mock 的 /voice/{id}/content 必须回真音频 ---- */
  const row = rows.first()
  await row.getByText('更多', { exact: true }).click()
  await page.locator('.el-dropdown-menu__item').filter({ hasText: '试听' }).first().click()

  const preview = page.locator('.el-dialog:visible')
  await expect(preview).toBeVisible()
  const audio = preview.locator('audio')
  await expect(audio).toBeVisible()
  const src = await audio.getAttribute('src')
  expect(src).toMatch(/^blob:/)
  const previewInfo = await page.evaluate(async (url: string) => {
    const res = await fetch(url)
    const blob = await res.blob()
    return { type: blob.type, size: blob.size }
  }, src!)
  expect(previewInfo.type).toBe('audio/wav')
  expect(previewInfo.size).toBeGreaterThan(44)
  await preview.getByRole('button', { name: '确定' }).click()

  /* ---- 上传：走资源服务 /file/upload，回填文件ID后能建档 ---- */
  await page.getByRole('button', { name: '新建语音文件' }).click()
  const dialog = page.locator('.el-dialog:visible')
  await expect(dialog).toBeVisible()
  await dialog.locator('input[type="file"]').setInputFiles({
    name: 'demo-upload.wav',
    mimeType: 'audio/wav',
    buffer: silentWavBuffer()
  })
  await expect(page.locator('.el-message').first()).toContainText('音频已上传')
  const fileId = await dialog.getByPlaceholder('上传后自动回填，也可手填文件记录ID').inputValue()
  expect(fileId).toMatch(/^vf\d+$/)

  await dialog.locator('.el-dialog__footer').getByRole('button', { name: '保存' }).click()
  await expect(page.locator('.el-message').first()).toContainText('已新增')
  await expect(
    page.locator('.xf-page .el-table__row').filter({ hasText: 'demo-upload' }).first()
  ).toBeVisible()
})

test('话单详情：播放录音打开的是 audio/wav 的 blob', async ({ page }) => {
  // 拦住 window.open，直接把地址记下来，避免真的开媒体窗口
  await page.addInitScript(() => {
    ;(window as any).__openedUrls = []
    window.open = (url?: string | URL) => {
      ;(window as any).__openedUrls.push(String(url))
      return null
    }
  })

  await login(page)
  await page.goto('/#/calling/cdr')
  const rows = page.locator('.xf-page .el-table__row')
  await rows.first().waitFor({ timeout: 15000 })

  // 90001 是非 AI、有通话时长的呼入记录，录音标识 rec-90001
  await rows.filter({ hasText: '022-58561234' }).first().getByText('详情', { exact: true }).click()
  const drawer = page.locator('.el-drawer:visible')
  await expect(drawer).toContainText('通话详情')
  const playLink = drawer.getByText('（播放录音）')
  await expect(playLink).toBeVisible()

  await playLink.click()
  // 下载是异步的：等地址真的被记下来再断言
  await page.waitForFunction(() => (window as any).__openedUrls?.length > 0)
  const opened = await page.evaluate(() => (window as any).__openedUrls as string[])
  expect(opened).toHaveLength(1)
  expect(opened[0]).toMatch(/^blob:/)

  const info = await page.evaluate(async (url: string) => {
    const res = await fetch(url)
    const blob = await res.blob()
    return { type: blob.type, size: blob.size }
  }, opened[0])
  expect(info.type).toBe('audio/wav')
  expect(info.size).toBeGreaterThan(44)
})
