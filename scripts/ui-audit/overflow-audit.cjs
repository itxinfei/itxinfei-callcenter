// 批量量溢出：每个列表页在多档宽度下，页面有没有横向溢出、表格内部有没有横向滚动
//
// 前置：前端 dev 起在 3008，无头 Chrome 起在 9336，且拿到有效 accessToken：
//   $env:ITXINFEI_CALLCENTER_TOKEN = '<accessToken>'; node scripts/ui-audit/overflow-audit.cjs
//   node scripts/ui-audit/overflow-audit.cjs '/calling/cdr,/calling/seat'   # 只跑几个页面
//   $env:WIDTHS = '390,1280,1920'; node scripts/ui-audit/overflow-audit.cjs   # 换档宽
// 结果一行一个 JSON，看 bodyOver（页面级溢出）与 tableOver（表格内部溢出，数组非空即不合格）
// 900 以下走卡片列表的页面 tableCount 应为 0，非 0 说明卡片分支漏了
const fs = require('fs')
const path = require('path')
const CDP = process.env.CDP || 'http://127.0.0.1:9336'
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
// token 两小时就过期，一批页面跑完常常掉登录（结果是 path=/login、tableCount=0，看着像"全清零"其实是没量到）。
// 所以默认直接找本机后端要一个新的：后端没起时才退回 ITXINFEI_CALLCENTER_TOKEN / token.txt。
async function resolveToken() {
  if (process.env.ITXINFEI_CALLCENTER_TOKEN && process.env.ITXINFEI_CALLCENTER_NO_LOGIN !== '1') return process.env.ITXINFEI_CALLCENTER_TOKEN
  try {
    const res = await fetch('http://127.0.0.1:9999/itxinfei-callcenter-auth/auth/login', {
      method: 'POST',
      headers: { 'itxinfei-callcenter-auth': 'Basic YWRtaW46U0Nld21t', 'content-type': 'application/json' },
      body: JSON.stringify({ loginId: 'root', passWord: '123456', grantType: 'password', tenantCode: '000000' })
    })
    const body = await res.json()
    const token = body && body.data && body.data.accessToken
    if (token) return token
  } catch (e) { /* 后端没起就走本地 token */ }
  const file = path.join(__dirname, 'token.txt')
  if (fs.existsSync(file)) return fs.readFileSync(file, 'utf8').trim()
  throw new Error('没拿到 accessToken：后端 9999 不通，且本目录没有 token.txt')
}

const PAGES = (process.argv[2] ? process.argv[2].split(',') : [
  '/dashboard',
  '/calling/seat',
  '/calling/trunk',
  '/calling/number',
  '/calling/skill',
  '/calling/cdr',
  '/calling/ticket',
  '/calling/quality',
  '/calling/monitor',
  '/calling/workbench',
  '/ivr/model',
  '/system/user',
  '/platform/tenant'
])
const WIDTHS = (process.env.WIDTHS ? process.env.WIDTHS.split(',') : ['1440', '1024']).map(Number)

async function main() {
  const TOKEN = await resolveToken()
  const v = await (await fetch(CDP + '/json/version')).json()
  const ws = new WebSocket(v.webSocketDebuggerUrl)
  let id = 1
  const w = new Map()
  await new Promise((r) => { ws.onopen = r })
  ws.onmessage = (e) => {
    const m = JSON.parse(e.data)
    if (m.id && w.has(m.id)) { w.get(m.id)(m.result); w.delete(m.id) }
  }
  const send = (method, params = {}, sessionId) =>
    new Promise((r) => { const i = id++; w.set(i, r); ws.send(JSON.stringify({ id: i, method, params, sessionId })) })
  const t = await send('Target.createTarget', { url: 'about:blank' })
  const s = (await send('Target.attachToTarget', { targetId: t.targetId, flatten: true })).sessionId
  const ev = async (x) => {
    const r = await send('Runtime.evaluate', { expression: x, awaitPromise: true, returnByValue: true }, s)
    return r.result?.value
  }
  await send('Page.enable', {}, s)
  await send('Page.navigate', { url: 'http://127.0.0.1:3008/login' }, s)
  await sleep(2500)
  // 路由守卫除了 token 还要读用户信息，缺 xfjh-user 会被踢回登录页（页面里连表格都没有，量出来全是 0）
  const USER = process.env.ITXINFEI_CALLCENTER_USER || JSON.stringify({ userId: 1, userName: '心飞', loginId: 'root', tenantCode: '000000' })
  await ev(`localStorage.setItem('itxinfei-callcenter-token',${JSON.stringify(TOKEN)}); localStorage.setItem('itxinfei-callcenter-user',${JSON.stringify(USER)}); 'ok'`)
  await sleep(300)

  // 刚改过的页面 Vite 要现场编译，4500ms 常常量到一片白（siderW/tableCount 都是 null/0），默认给到 7000
  const WAIT = Number(process.env.WAIT || 7000)
  for (const width of WIDTHS) {
    await send('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false }, s)
    for (const route of PAGES) {
      await send('Page.navigate', { url: 'http://127.0.0.1:3008' + route }, s)
      await sleep(WAIT)
      const res = await ev(`(() => {
        const vw = window.innerWidth;
        const bodyOver = document.body.scrollWidth - vw;
        const sider = document.querySelector('.ant-layout-sider, .xf-sider, aside');
        const siderW = sider ? Math.round(sider.getBoundingClientRect().width) : null;
        // 量每个表格：优先取内部滚动容器，空表（离线态没有数据）时退回到 .ant-table 自身，
        // 否则空态下 scrollWidth===clientWidth 会漏掉「表头列宽总和超容器」这种溢出。
        const tables = [...document.querySelectorAll('.ant-table')].map((t) => {
          const content = t.querySelector('.ant-table-content') || t.querySelector('.ant-table-body');
          const own = t.scrollWidth - t.clientWidth;
          const inner = content ? content.scrollWidth - content.clientWidth : 0;
          return { own, inner, over: Math.max(own, inner, 0) };
        }).filter((x) => x.over > 0);
        const measured = document.querySelectorAll('.ant-table').length;
        // 顺带找页面里其它横向溢出的直接容器，便于定位
        const leaky = [...document.querySelectorAll('.xf-card, .xf-page > *, .ant-card')]
          .map(el => ({ cls: (el.className || '').toString().slice(0, 40), over: el.scrollWidth - el.clientWidth }))
          .filter(x => x.over > 1).slice(0, 3);
        return {
          route: '${route}', width: ${width}, path: location.pathname,
          bodyOver, siderW,
          tableCount: measured, tableOver: tables.map((x) => x.over),
          leaky
        };
      })()`)
      console.log(JSON.stringify(res))
    }
  }
  ws.close()
}

main().catch((e) => { console.error(e.message); process.exit(1) })
