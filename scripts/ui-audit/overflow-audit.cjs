// 批量量溢出：每个列表页在多档宽度下，页面有没有横向溢出、表格内部有没有横向滚动
//
// 前置：前端 dev 起在 3008，无头 Chrome 起在 9336，且拿到有效 accessToken：
//   $env:XFHJ_TOKEN = '<accessToken>'; node scripts/ui-audit/overflow-audit.cjs
//   node scripts/ui-audit/overflow-audit.cjs '/calling/cdr,/calling/seat'   # 只跑几个页面
//   $env:WIDTHS = '390,1280,1920'; node scripts/ui-audit/overflow-audit.cjs   # 换档宽
// 结果一行一个 JSON，看 bodyOver（页面级溢出）与 tableOver（表格内部溢出，数组非空即不合格）
// 900 以下走卡片列表的页面 tableCount 应为 0，非 0 说明卡片分支漏了
const fs = require('fs')
const path = require('path')
const CDP = process.env.CDP || 'http://127.0.0.1:9336'
const TOKEN = process.env.XFHJ_TOKEN
  || (fs.existsSync(path.join(__dirname, 'token.txt')) ? fs.readFileSync(path.join(__dirname, 'token.txt'), 'utf8').trim() : '')
if (!TOKEN) {
  console.error('缺少 accessToken：设置环境变量 XFHJ_TOKEN，或在本目录放 token.txt')
  process.exit(1)
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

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
  await ev(`localStorage.setItem('xfhj-token',${JSON.stringify(TOKEN)});'ok'`)
  await sleep(300)

  for (const width of WIDTHS) {
    await send('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false }, s)
    for (const route of PAGES) {
      await send('Page.navigate', { url: 'http://127.0.0.1:3008' + route }, s)
      await sleep(4500)
      const res = await ev(`(() => {
        const vw = window.innerWidth;
        const bodyOver = document.body.scrollWidth - vw;
        const sider = document.querySelector('.ant-layout-sider, .xf-sider, aside');
        const siderW = sider ? Math.round(sider.getBoundingClientRect().width) : null;
        const tables = [...document.querySelectorAll('.ant-table')].map((t) => {
          const content = t.querySelector('.ant-table-content') || t.querySelector('.ant-table-body');
          if (!content) return null;
          return { client: content.clientWidth, scroll: content.scrollWidth, over: content.scrollWidth - content.clientWidth };
        }).filter(Boolean);
        const worstTables = tables.filter(x => x.over > 0).map(x => x.over);
        // 顺带找页面里其它横向溢出的直接容器，便于定位
        const leaky = [...document.querySelectorAll('.xf-card, .xf-page > *, .ant-card')]
          .map(el => ({ cls: (el.className || '').toString().slice(0, 40), over: el.scrollWidth - el.clientWidth }))
          .filter(x => x.over > 1).slice(0, 3);
        return {
          route: '${route}', width: ${width},
          bodyOver, siderW,
          tableCount: tables.length, tableOver: worstTables,
          leaky
        };
      })()`)
      console.log(JSON.stringify(res))
    }
  }
  ws.close()
}

main().catch((e) => { console.error(e.message); process.exit(1) })
