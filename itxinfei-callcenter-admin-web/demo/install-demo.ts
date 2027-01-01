/**
 * 作者：心飞为你飞
 * 主页：https://gitee.com/itxinfei
 * 仓库：https://gitee.com/itxinfei/callcenter
 * 描述：演示站运行时装配——接管 axios 适配器、清旧令牌、铺水印并挂「重置演示数据」
 */

import axios from 'axios'
import { ElMessage, ElNotification } from 'element-plus'

import http, { authRequest, resourceRequest, systemRequest } from '@/utils/request'
import { clearToken } from '@/utils/auth'
import { resolveDemo } from './mock'
import { isPersistent, resetDemoData } from './store'

/** 是否演示模式（构建时由 VITE_DEMO 决定，真实环境恒为 false） */
export const isDemo = import.meta.env.VITE_DEMO === 'true'

/** 演示账号：全系列唯一口径，登录页预填用 */
export const DEMO_ACCOUNT = { user: 'admin', pwd: '123456', tenantCode: 'DEMO' }

const sleep = (ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms))

/**
 * 演示用静音 WAV：8kHz 单声道 16bit，0.4 秒。
 * 试听与录音回放在演示环境没有真实音频，返回合法音频帧让 <audio> 能加载、进度条能走，
 * 证明「取字节 → objectURL → 播放」链路通，而不是塞一段文本骗过 size 判断。
 */
function buildSilentWavBlob(): Blob {
  const rate = 8000
  const frames = Math.floor(rate * 0.4)
  const buffer = new ArrayBuffer(44 + frames * 2)
  const view = new DataView(buffer)
  const tag = (offset: number, text: string) => {
    for (let i = 0; i < text.length; i++) view.setUint8(offset + i, text.charCodeAt(i))
  }
  tag(0, 'RIFF')
  view.setUint32(4, 36 + frames * 2, true)
  tag(8, 'WAVE')
  tag(12, 'fmt ')
  view.setUint32(16, 16, true)
  view.setUint16(20, 1, true) // PCM
  view.setUint16(22, 1, true) // 单声道
  view.setUint32(24, rate, true)
  view.setUint32(28, rate * 2, true)
  view.setUint16(32, 2, true)
  view.setUint16(34, 16, true)
  tag(36, 'data')
  view.setUint32(40, frames * 2, true)
  // 采样区留 0 即静音
  return new Blob([buffer], { type: 'audio/wav' })
}

/**
 * 演示适配器：所有请求不出网，按接口路径返回本地假数据
 * 返回体保持后端契约 {code,data,msg}，让业务拦截器照常解包
 */
const demoAdapter = async (config: {
  url?: string
  method?: string
  responseType?: string
  data?: unknown
  params?: Record<string, unknown>
}) => {
  // axios 在进 adapter 前会把请求体 transformRequest 成 JSON 字符串；
  // 这里还原回对象/数组，否则写接口拿到的 body 是一串字符，字段全丢（新建项只剩默认值）
  let rawBody: unknown = config.data
  if (typeof rawBody === 'string') {
    const text = rawBody.trim()
    if (text.startsWith('{') || text.startsWith('[')) {
      try {
        rawBody = JSON.parse(text)
      } catch {
        rawBody = config.data
      }
    }
  }

  // 自定义 adapter 绕过了 axios 的 buildURL，params 不会自动拼进 url；
  // 必须显式传给 resolveDemo，否则所有带参 GET 的筛选/分页都会丢参数
  const hit = resolveDemo(
    String(config.url ?? ''),
    String(config.method ?? 'get').toLowerCase(),
    rawBody,
    config.params ?? {}
  )
  const isBinary = config.responseType === 'arraybuffer' || config.responseType === 'blob'

  // 轻微延迟，让表格 loading 有过程，观感更接近真实后端
  await sleep(160 + Math.random() * 240)

  let payload: unknown
  const binaryKind = typeof hit?.binary === 'string' ? hit.binary : ''
  if (binaryKind === 'audio/wav') {
    payload = buildSilentWavBlob()
  } else if (isBinary || binaryKind) {
    // 未标音频的下载（导出等）：给一份文本样例，说明这是演示环境而非真实文件
    payload = new Blob(['心飞呼叫演示环境导出样例\n生成时间：' + new Date().toLocaleString('zh-CN')], {
      type: 'application/octet-stream',
    })
  } else {
    const body = hit && 'data' in hit ? hit.data : {}
    payload = { code: 0, data: body, msg: 'ok' }
  }

  return {
    data: payload,
    status: 200,
    statusText: 'OK',
    headers: {},
    config: config as never,
    request: {},
  }
}

/**
 * 演示站不写 token、不调 Login，保证每次进演示都落在登录页；
 * 只清掉真实环境遗留的令牌，避免带着过期 token 去请求演示数据。
 * demo 自己登录写的 token 每次整页重载都要保留，否则刷新即掉登录。
 */
const DEMO_TOKEN = 'demo-access-token'

function stripOldToken(): void {
  const token = localStorage.getItem('itxinfei-callcenter-token')
  if (token && token !== DEMO_TOKEN) clearToken()
}

/** 注入演示水印：36 个 span 平铺、斜向重复，明示演示环境 */
function injectDemoWatermark(): void {
  if (document.getElementById('xf-demo-watermark')) return
  const layer = document.createElement('div')
  layer.id = 'xf-demo-watermark'
  layer.setAttribute('aria-hidden', 'true')
  layer.style.cssText = 'position:fixed;inset:0;z-index:9999;pointer-events:none;overflow:hidden;'

  const inner = document.createElement('div')
  inner.style.cssText =
    'position:absolute;left:-25%;top:-15%;width:150%;height:130%;display:flex;flex-wrap:wrap;transform:rotate(-24deg);'

  const text = '演示环境 · 心飞软件'
  for (let i = 0; i < 36; i++) {
    const cell = document.createElement('span')
    cell.style.cssText =
      'width:220px;height:104px;display:flex;align-items:center;justify-content:center;font-size:12px;font-weight:600;letter-spacing:1px;color:rgba(15,23,42,0.10);white-space:nowrap;user-select:none;'
    cell.textContent = text
    inner.appendChild(cell)
  }

  layer.appendChild(inner)
  document.body.appendChild(layer)
}

/** 左下角固定一枚「重置演示数据」按钮：演示者把数据点乱了，一键回到出厂样例 */
function injectDemoResetButton(): void {
  if (document.getElementById('xf-demo-reset')) return
  // 手机单列内容本就拥挤，左下悬浮钮会压住卡片字段与分页器；窄屏不挂
  if (window.matchMedia('(max-width: 768px)').matches) return
  const btn = document.createElement('button')
  btn.id = 'xf-demo-reset'
  btn.type = 'button'
  btn.textContent = '重置演示数据'
  btn.title = '清空本机保存的演示数据，回到出厂样例'
  btn.style.cssText = [
    'position:fixed',
    'left:12px',
    'bottom:72px',
    'z-index:10000',
    'padding:6px 12px',
    'border-radius:999px',
    'border:1px solid rgba(15,23,42,0.16)',
    'background:rgba(255,255,255,0.94)',
    'color:#475569',
    'font-size:12px',
    'line-height:18px',
    'cursor:pointer',
    'box-shadow:0 2px 10px rgba(15,23,42,0.12)',
  ].join(';')
  btn.addEventListener('click', () => {
    const confirmed = window.confirm('将清空本机保存的所有演示改动，恢复到样例数据。')
    if (!confirmed) return
    resetDemoData()
    location.reload()
  })
  document.body.appendChild(btn)
}

/**
 * 演示登录页改造：预填三字段 + 插入醒目提示块。
 * 用 DOM 注入而不是改登录页组件，保证业务代码对 demo 完全无感；
 * antd 的 a-input 是受控组件，直接赋 DOM 值必须补发 input 事件，v-model 才会同步。
 */
function fillDemoLoginForm(): void {
  const fill = (placeholder: string, value: string) => {
    const input = document.querySelector<HTMLInputElement>(`input[placeholder="${placeholder}"]`)
    if (!input || input.value === value) return
    // antd a-input 是受控组件：直接赋 DOM value 会被组件接管不生效，
    // 必须走原型链原生 setter，再补发 input 事件，v-model 才同步
    const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set
    setter?.call(input, value)
    input.dispatchEvent(new Event('input', { bubbles: true }))
  }

  fill('请输入账号', DEMO_ACCOUNT.user)
  fill('请输入密码', DEMO_ACCOUNT.pwd)
  fill('请输入租户编码，如 000000', DEMO_ACCOUNT.tenantCode)

  if (document.getElementById('xf-demo-login-hint')) return
  const form = document.querySelector('.login__card')
  if (!form) return
  const hint = document.createElement('div')
  hint.id = 'xf-demo-login-hint'
  hint.setAttribute('role', 'note')
  hint.style.cssText = [
    'margin-bottom:16px',
    'padding:10px 12px',
    'border:1px solid #d48806',
    'border-left:4px solid #d48806',
    'border-radius:6px',
    'background:#fffbe6',
    'font-size:13px',
    'line-height:1.7',
    'color:#614700',
  ].join(';')
  hint.innerHTML =
    '<strong>演示环境 · 心飞软件</strong><br />' +
    '账号已预填：' +
    `<code>${DEMO_ACCOUNT.user}</code> / <code>${DEMO_ACCOUNT.pwd}</code>，租户 <code>${DEMO_ACCOUNT.tenantCode}</code>。<br />` +
    '直接点「登录」即可进入演示后台。'
  form.insertBefore(hint, form.firstChild)
}

/**
 * 演示站没有真实事件源：把 EventSource 换成空实现，
 * 只报一次「已连接」、不推消息、断线不重试。
 * 业务代码照常按真实链路写，不需要任何演示分支。
 */
function installMockEventSource(): void {
  const Native = window.EventSource
  if (!Native) return

  class MockEventSource extends EventTarget {
    static readonly CONNECTING = 0
    static readonly OPEN = 1
    static readonly CLOSED = 2

    readonly CONNECTING = 0
    readonly OPEN = 1
    readonly CLOSED = 2
    readonly url: string
    readonly withCredentials = false
    readyState = 1
    onopen: ((event: Event) => void) | null = null
    onmessage: ((event: MessageEvent) => void) | null = null
    onerror: ((event: Event) => void) | null = null
    private openTimer: number

    constructor(url: string | URL) {
      super()
      this.url = String(url)
      this.openTimer = window.setTimeout(() => {
        if (this.readyState === 2) return
        const event = new Event('open')
        this.onopen?.(event)
        this.dispatchEvent(event)
      }, 60)
    }

    close(): void {
      this.readyState = 2
      window.clearTimeout(this.openTimer)
    }
  }

  window.EventSource = MockEventSource as unknown as typeof EventSource
}

/** 装配演示模式：只在 VITE_DEMO=true 时生效，真实环境调用后立即返回 */
export function setupDemo(): void {
  if (!isDemo) return

  // request.ts 导出的是 Request 包装类，axios 实例在 .instance 上
  http.instance.defaults.adapter = demoAdapter
  authRequest.instance.defaults.adapter = demoAdapter
  resourceRequest.instance.defaults.adapter = demoAdapter
  systemRequest.instance.defaults.adapter = demoAdapter

  // 覆盖 axios.create：systemUser.ts 内部还建了未导出的 userRequest 实例，
  // 包装类无法在外部接管，这里让之后创建的每个实例都默认走演示适配器
  const originalCreate = axios.create.bind(axios)
  axios.create = (config: Record<string, unknown> = {}) =>
    originalCreate({ ...config, adapter: demoAdapter }) as never

  // 原生 fetch 打 SSE 的呼叫事件流（call-control/stream、seat-assistant/stream）不走 axios，
  // demo 下截掉：演示环境没有真实 Asterisk/大模型，空流交给页面走降级展示，避免 404 无限重连
  const originalFetch = window.fetch
  window.fetch = ((input: RequestInfo | URL, init?: RequestInit) => {
    const url = typeof input === 'string' ? input : input instanceof URL ? input.href : input.url
    if (url.includes('/call-control/stream') || url.includes('/seat-assistant/stream')) {
      return Promise.resolve(
        new Response('', { status: 200, headers: { 'Content-Type': 'text/event-stream' } })
      )
    }
    return originalFetch(input as never, init)
  }) as typeof fetch

  installMockEventSource()
  injectDemoWatermark()
  injectDemoResetButton()
  stripOldToken()

  // 登录页表单要等 Vue mount 完才有 DOM，注入放到挂载后；
  // 演示说明只在登录页弹——后台每次整页加载都弹会挡住工具条右端主操作
  setTimeout(() => {
    if (!document.querySelector('.login')) return
    fillDemoLoginForm()
    ElNotification({
      title: '在线演示环境',
      message: isPersistent()
        ? '坐席、通话记录、外呼等模块可以直接新建、修改、取消，数据保存在本机浏览器，刷新不会丢；点左下角「重置演示数据」可回到样例。'
        : '当前浏览器禁用了本地存储，改动只在本次会话内有效。',
      // Element Plus 的 duration 单位是毫秒
      duration: 5000
    })
    ElMessage.info('账号已预填，直接点「登录」即可进入演示后台')
  }, 800)
}
