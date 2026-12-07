import { chromium } from '@playwright/test'
const BASE='http://127.0.0.1:3009'
const b=await chromium.launch(); const p=await b.newPage({viewport:{width:1280,height:900}})
await p.goto(BASE,{waitUntil:'domcontentloaded'})
if(await p.locator('input[placeholder="请输入账号"]').count()){await p.fill('input[placeholder="请输入账号"]','admin');await p.fill('input[placeholder="请输入密码"]','123456');await p.fill('input[placeholder*="租户编码"]','000000');await p.click('button:has-text("登")');await p.waitForURL(u=>!String(u).includes('/login'),{timeout:30000})}
await p.goto(`${BASE}/calling/eval`,{waitUntil:'domcontentloaded'}); await p.waitForTimeout(2500)
console.log('buttons=', JSON.stringify(await p.locator('button').allInnerTexts()))
console.log('save count=', await p.locator('button:has-text("保存")').count())
console.log('formitems=', await p.locator('.ant-form-item').count())
console.log('switch aria=', JSON.stringify(await p.locator('.ant-switch').evaluateAll(els=>els.map(e=>e.getAttribute('aria-checked')))))
await b.close()
