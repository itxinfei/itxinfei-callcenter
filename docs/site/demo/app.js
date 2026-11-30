/* 心飞呼叫 · 在线演示数据与交互（纯静态 mock，无任何真实业务逻辑） */

'use strict';

/* ================= 模拟数据 ================= */
const DB = {
  seats: [
    { no: 'XF1001', name: '王敏', ext: '2002', sip: 'xf1001@pbx', skill: '售前咨询组', conc: 2, status: 'online', device: 'MicroSIP · 已注册' },
    { no: 'XF1002', name: '李强', ext: '2003', sip: 'xf1002@pbx', skill: '售前咨询组', conc: 2, status: 'calling', device: 'WebRTC · 2002web' },
    { no: 'XF1003', name: '张倩', ext: '2004', sip: 'xf1003@pbx', skill: '售后支持组', conc: 1, status: 'idle', device: '硬话机 · Yealink' },
    { no: 'XF1004', name: '刘洋', ext: '2005', sip: 'xf1004@pbx', skill: '售后支持组', conc: 1, status: 'busy', device: '—' },
    { no: 'XF1005', name: '陈晨', ext: '2006', sip: 'xf1005@pbx', skill: '订单查询组', conc: 3, status: 'online', device: 'MicroSIP · 已注册' },
    { no: 'XF1006', name: '赵磊', ext: '2007', sip: 'xf1006@pbx', skill: '订单查询组', conc: 2, status: 'idle', device: 'WebRTC · 2007web' },
    { no: 'XF1007', name: '孙丽', ext: '2008', sip: 'xf1008@pbx', skill: '技术支持组', conc: 1, status: 'calling', device: '硬话机 · Fanvil' },
    { no: 'XF1008', name: '周涛', ext: '2009', sip: 'xf1009@pbx', skill: '技术支持组', conc: 1, status: 'online', device: '—' },
    { no: 'XF1009', name: '吴芳', ext: '2010', sip: 'xf1010@pbx', skill: 'VIP 专线组', conc: 2, status: 'offline', device: '未注册' },
    { no: 'XF1010', name: '郑浩', ext: '2011', sip: 'xf1011@pbx', skill: 'VIP 专线组', conc: 2, status: 'online', device: 'MicroSIP · 已注册' },
    { no: 'XF1011', name: '冯雪', ext: '2012', sip: 'xf1012@pbx', skill: '售前咨询组', conc: 1, status: 'idle', device: 'WebRTC · 2012web' },
    { no: 'XF1012', name: '何军', ext: '2013', sip: 'xf1013@pbx', skill: '订单查询组', conc: 2, status: 'busy', device: '—' },
    { no: 'XF1013', name: '郭静', ext: '2014', sip: 'xf1014@pbx', skill: '售后支持组', conc: 1, status: 'offline', device: '未注册' },
    { no: 'XF1014', name: '高远', ext: '2015', sip: 'xf1015@pbx', skill: '技术支持组', conc: 2, status: 'online', device: 'MicroSIP · 已注册' }
  ],
  skills: [
    { name: '售前咨询组', queue: 'Q-SALES', agents: 4, sla: '80% / 20s', avg: '1分12秒', status: 'enable' },
    { name: '售后支持组', queue: 'Q-AFTER', agents: 3, sla: '75% / 30s', avg: '2分05秒', status: 'enable' },
    { name: '订单查询组', queue: 'Q-ORDER', agents: 3, sla: '85% / 15s', avg: '58秒', status: 'enable' },
    { name: '技术支持组', queue: 'Q-TECH', agents: 2, sla: '70% / 60s', avg: '4分18秒', status: 'enable' },
    { name: 'VIP 专线组', queue: 'Q-VIP', agents: 2, sla: '95% / 10s', avg: '1分46秒', status: 'enable' },
    { name: '夜间值守组', queue: 'Q-NIGHT', agents: 0, sla: '—', avg: '—', status: 'disable' }
  ],
  queues: [
    { name: 'Q-SALES', skill: '售前咨询组', waiting: 3, longest: '00:42', online: 8, status: 'running' },
    { name: 'Q-AFTER', skill: '售后支持组', waiting: 1, longest: '00:15', online: 5, status: 'running' },
    { name: 'Q-ORDER', skill: '订单查询组', waiting: 0, longest: '00:00', online: 6, status: 'running' },
    { name: 'Q-TECH', skill: '技术支持组', waiting: 2, longest: '01:08', online: 3, status: 'running' },
    { name: 'Q-VIP', skill: 'VIP 专线组', waiting: 0, longest: '00:00', online: 4, status: 'paused' }
  ],
  numbers: [
    { type: 'DID', value: '0571-8888-6666', target: '路由 R-IN-01（售前）', tenant: '心飞科技', status: 'enable' },
    { type: 'DID', value: '0571-8888-6677', target: '路由 R-IN-02（售后）', tenant: '心飞科技', status: 'enable' },
    { type: '中继', value: 'trunk_01 · SIP', target: 'outbound-dialer 出局', tenant: '心飞科技', status: 'enable' },
    { type: '直连号', value: '8888', target: 'AI 智能体 · 售后助手', tenant: '心飞科技', status: 'enable' },
    { type: '会议号', value: '70001', target: '会议桥 · 10 方', tenant: '心飞科技', status: 'enable' },
    { type: '内部分机', value: '2001 ~ 2015', target: '坐席工位', tenant: '心飞科技', status: 'enable' },
    { type: 'DID', value: '021-6666-8888', target: '路由 R-HK-01（VIP 专线）', tenant: '华康客服中心', status: 'enable' },
    { type: '中继', value: 'trunk_02 · SIP', target: 'outbound-dialer 出局', tenant: '华康客服中心', status: 'disable' },
    { type: 'DID', value: '0755-3355-9999', target: '路由 R-SD-01（售前）', tenant: '速达物流', status: 'enable' },
    { type: '内部分机', value: '3001 ~ 3010', target: '坐席工位', tenant: '速达物流', status: 'enable' }
  ],
  outtasks: [
    { id: 'T-1024', name: '双十二活动通知 · 第一轮', total: 50000, dialed: 38650, answered: 21320, conc: 12, gap: '30s', window: '09:00 - 20:00', status: 'running', fail: [{ k: '无人接听', v: 58 }, { k: '占线', v: 21 }, { k: '空号', v: 9 }, { k: '其他', v: 12 }] },
    { id: 'T-1023', name: '存量客户回访 · 华东区', total: 12000, dialed: 12000, answered: 6980, conc: 8, gap: '45s', window: '全天', status: 'done', fail: [{ k: '无人接听', v: 61 }, { k: '拒接', v: 18 }, { k: '空号', v: 8 }, { k: '其他', v: 13 }] },
    { id: 'T-1022', name: '会员日邀请 · VIP 客户', total: 8000, dialed: 3200, answered: 2410, conc: 6, gap: '60s', window: '10:00 - 18:00', status: 'paused', fail: [{ k: '无人接听', v: 55 }, { k: '占线', v: 24 }, { k: '空号', v: 6 }, { k: '其他', v: 15 }] },
    { id: 'T-1021', name: '新客首单提醒', total: 30000, dialed: 0, answered: 0, conc: 10, gap: '40s', window: '09:30 - 20:30', status: 'waiting', fail: [] },
    { id: 'T-1020', name: '满意度调查 · 9 月', total: 6000, dialed: 6000, answered: 2874, conc: 6, gap: '90s', window: '全天', status: 'done', fail: [{ k: '无人接听', v: 66 }, { k: '拒接', v: 15 }, { k: '空号', v: 5 }, { k: '其他', v: 14 }] },
    { id: 'T-1019', name: '欠费提醒 · B 端客户', total: 4500, dialed: 2100, answered: 1390, conc: 4, gap: '120s', window: '13:00 - 17:00', status: 'running', fail: [{ k: '无人接听', v: 52 }, { k: '占线', v: 27 }, { k: '空号', v: 7 }, { k: '其他', v: 14 }] }
  ],
  agents: [
    { name: '售后助手', vendor: '百炼', model: 'qwen3.8-flash', voice: 'zhixiaoxia', on: true, today: 1842, intent: '规则匹配 + AI' },
    { name: '售前咨询', vendor: '百炼', model: 'qwen-max', voice: 'zhiyan', on: true, today: 926, intent: 'AI' },
    { name: '订单查询', vendor: '百炼', model: 'qwen-plus', voice: 'aida', on: true, today: 1204, intent: 'AI' },
    { name: '夜间值班', vendor: 'OpenAI', model: 'gpt-4o-mini', voice: 'alloy', on: false, today: 0, intent: '待配置 Key' },
    { name: '回访调研', vendor: '百炼', model: 'qwen-turbo', voice: 'zhimiao', on: true, today: 433, intent: 'AI' },
    { name: '多语种专线', vendor: 'Anthropic', model: 'claude-haiku', voice: '—', on: false, today: 0, intent: '待配置 Key' }
  ],
  models: [
    { vendor: '百炼', model: 'qwen3.8-flash', kind: '对话补全', realtime: false, key: 'configured', on: true },
    { vendor: '百炼', model: 'qwen3-asr-flash-realtime', kind: '实时识别', realtime: true, key: 'configured', on: true },
    { vendor: '百炼', model: 'qwen3-tts-flash-realtime', kind: '实时合成', realtime: true, key: 'configured', on: true },
    { vendor: 'OpenAI', model: 'gpt-4o-mini', kind: '对话补全', realtime: false, key: 'missing', on: false },
    { vendor: 'Anthropic', model: 'claude-haiku-4.5', kind: '对话补全', realtime: false, key: 'missing', on: false }
  ],
  tenants: [
    { name: '心飞科技（默认）', ext: 15, queue: 5, did: 2, trunk: 1, quota: 68, status: 'enable', expire: '长期' },
    { name: '华康客服中心', ext: 10, queue: 3, did: 1, trunk: 1, quota: 42, status: 'enable', expire: '2027-06-30' },
    { name: '速达物流', ext: 8, queue: 2, did: 1, trunk: 0, quota: 25, status: 'enable', expire: '2027-03-31' },
    { name: '明州体检', ext: 6, queue: 2, did: 1, trunk: 0, quota: 12, status: 'disable', expire: '2026-12-31' },
    { name: '江南物业', ext: 4, queue: 1, did: 0, trunk: 0, quota: 8, status: 'enable', expire: '2026-11-30' },
    { name: '试用租户 A', ext: 2, queue: 1, did: 0, trunk: 0, quota: 2, status: 'expired', expire: '已过期' }
  ],
  audits: [
    { time: '14:32:08', user: 'admin@xinfei', tenant: '平台', action: '新增坐席', object: 'XF1014 高远', ip: '10.20.1.15', result: '成功' },
    { time: '14:18:52', user: 'hk_admin', tenant: '华康客服中心', action: '修改路由', object: 'R-HK-01', ip: '10.20.3.88', result: '成功' },
    { time: '13:57:31', user: 'sd_admin', tenant: '速达物流', action: '导入外呼名单', object: '新客首单提醒 · 30000 条', ip: '10.20.4.21', result: '去重 1204 条' },
    { time: '13:41:02', user: 'admin@xinfei', tenant: '平台', action: '停用租户', object: '明州体检', ip: '10.20.1.15', result: '成功' },
    { time: '13:12:44', user: 'system', tenant: '平台', action: '作用域令牌签发', object: 'token ****3f2a', ip: '服务网关', result: '成功' },
    { time: '12:58:19', user: 'hk_admin', tenant: '华康客服中心', action: '删除技能组', object: '临时促销组', ip: '10.20.3.88', result: '已拒绝 · 存在坐席' },
    { time: '12:30:05', user: 'admin@xinfei', tenant: '平台', action: '新增 DID', object: '0755-3355-9999', ip: '10.20.1.15', result: '成功' },
    { time: '11:52:37', user: 'system', tenant: '平台', action: '跨租户写入拦截', object: 'queue:Q-VIP', ip: '10.20.4.21', result: '401' },
    { time: '11:20:11', user: 'admin@xinfei', tenant: '平台', action: '调整并发上限', object: 'Q-SALES · 12', ip: '10.20.1.15', result: '成功' },
    { time: '10:47:56', user: 'sd_admin', tenant: '速达物流', action: '暂停外呼任务', object: 'T-1021', ip: '10.20.4.21', result: '成功' },
    { time: '10:05:23', user: 'admin@xinfei', tenant: '平台', action: '重置 SIP 凭据', object: '2009', ip: '10.20.1.15', result: '成功' },
    { time: '09:31:40', user: 'system', tenant: '平台', action: 'AMI 事件补偿', object: 'afterId=88412', ip: '话务内核', result: '成功' }
  ],
  cdrs: [
    { uid: '1764812201.88412', dir: '呼入', from: '0571-88**6621', to: '8888', seat: 'AI 智能体', start: '14:32:08', ring: '3s', dur: '2\'05"', disp: 'ANSWERED' },
    { uid: '1764812201.88413', dir: '呼入', from: '0571-88**6633', to: '2002', seat: '王敏', start: '14:29:41', ring: '5s', dur: '4\'48"', disp: 'ANSWERED' },
    { uid: '1764812200.88409', dir: '外呼', from: '2003', to: '138****2210', seat: '李强', start: '14:12:19', ring: '11s', dur: '1\'36"', disp: 'ANSWERED' },
    { uid: '1764812200.88408', dir: '呼入', from: '021-66**8888', to: 'Q-VIP', seat: '郑浩', start: '14:05:52', ring: '2s', dur: '3\'12"', disp: 'ANSWERED' },
    { uid: '1764812200.88407', dir: '外呼', from: '2005', to: '139****7788', seat: '陈晨', start: '13:58:30', ring: '26s', dur: '—', disp: 'NO_ANSWER' },
    { uid: '1764812199.88406', dir: '内部', from: '2002', to: '3001', seat: '王敏', start: '13:47:03', ring: '1s', dur: '52"', disp: 'ANSWERED' },
    { uid: '1764812199.88405', dir: '呼入', from: '0571-88**6645', to: '2008', seat: '孙丽', start: '13:39:44', ring: '4s', dur: '6\'04"', disp: 'ANSWERED' },
    { uid: '1764812199.88404', dir: '外呼', from: '2010', to: '137****3321', seat: '郑浩', start: '13:22:16', ring: '9s', dur: '2\'21"', disp: 'ANSWERED' },
    { uid: '1764812198.88403', dir: '呼入', from: '136****9012', to: 'Q-TECH', seat: '周涛', start: '13:11:58', ring: '8s', dur: '—', disp: 'BUSY' },
    { uid: '1764812198.88402', dir: '外呼', from: '2006', to: '150****4432', seat: '赵磊', start: '12:54:27', ring: '31s', dur: '—', disp: 'NO_ANSWER' },
    { uid: '1764812197.88401', dir: '呼入', from: '0755-33**9999', to: '2005', seat: '陈晨', start: '12:40:13', ring: '3s', dur: '1\'47"', disp: 'ANSWERED' },
    { uid: '1764812197.88400', dir: '呼入', from: '158****2266', to: '8888', seat: 'AI 智能体', start: '12:31:40', ring: '2s', dur: '3\'36"', disp: 'ANSWERED' },
    { uid: '1764812196.88399', dir: '外呼', from: '2002', to: '186****5501', seat: '王敏', start: '12:12:05', ring: '14s', dur: '—', disp: 'FAILED' },
    { uid: '1764812196.88398', dir: '内部', from: '2012', to: '70001', seat: '冯雪', start: '11:58:47', ring: '1s', dur: '8\'12"', disp: 'ANSWERED' },
    { uid: '1764812195.88397', dir: '呼入', from: '0571-88**6677', to: '2004', seat: '张倩', start: '11:41:22', ring: '6s', dur: '5\'29"', disp: 'ANSWERED' },
    { uid: '1764812195.88396', dir: '外呼', from: '2007', to: '135****8847', seat: '孙丽', start: '11:20:09', ring: '7s', dur: '1\'03"', disp: 'ANSWERED' },
    { uid: '1764812194.88395', dir: '呼入', from: '133****4410', to: 'Q-SALES', seat: '王敏', start: '11:02:36', ring: '4s', dur: '2\'58"', disp: 'ANSWERED' },
    { uid: '1764812194.88394', dir: '呼入', from: '131****7725', to: '2006', seat: '赵磊', start: '10:45:51', ring: '12s', dur: '—', disp: 'CANCEL' }
  ],
  inboundTrend: [82, 64, 41, 33, 28, 35, 62, 96, 132, 158, 146, 128, 138, 152, 160, 149, 126, 118, 132, 141, 116, 88, 66, 45],
  outboundTrend: [30, 22, 15, 12, 10, 18, 45, 90, 168, 244, 268, 232, 251, 276, 289, 262, 218, 196, 172, 148, 110, 72, 48, 30],
  eventPool: [
    ['14:32:08', 'NewChannel', '2002 → 8888 振铃'],
    ['14:32:11', 'BridgeEnter', '2002 × 8888 桥接成功'],
    ['14:31:57', 'QueueCallerJoin', 'Q-SALES 排队 +1（第 3 位）'],
    ['14:31:44', 'OriginateSent', '外呼任务 T-1024 起呼 138****2210'],
    ['14:31:20', 'CdrWritten', 'uniqueid 1764812201.88412 已落库'],
    ['14:30:58', 'DTMF', '客户 138****2210 按键「2」'],
    ['14:30:31', 'AgentStateChange', '3001 状态：示闲 → 通话中'],
    ['14:30:02', 'QueueMemberPause', '2009 示忙（小休）'],
    ['14:29:47', 'Registration', '2002web WebRTC 注册刷新成功'],
    ['14:29:15', 'Hangup', '2012 通话结束，时长 52″']
  ]
};

/* ================= 小工具 ================= */
const $ = (s, root) => (root || document).querySelector(s);
const $$ = (s, root) => Array.from((root || document).querySelectorAll(s));
const icon = id => `<svg><use href="#${id}"/></svg>`;

const STATUS_MAP = {
  online: ['success', '在线'], idle: ['brand', '示闲'], calling: ['warn', '通话中'],
  busy: ['muted', '示忙'], offline: ['muted', '离线'],
  running: ['success', '运行中'], paused: ['warn', '已暂停'], done: ['muted', '已完成'],
  waiting: ['brand', '待执行'], enable: ['success', '启用'], disable: ['muted', '停用'],
  expired: ['danger', '已过期'], configured: ['success', 'Key 已配置'], missing: ['warn', '未配置 Key']
};
const bdg = k => { const [c, t] = STATUS_MAP[k] || ['muted', k]; return `<span class="bdg ${c}">${t}</span>`; };
const RESULT_MAP = {
  ANSWERED: ['success', '已接通'], NO_ANSWER: ['warn', '无人接听'],
  BUSY: ['warn', '占线'], FAILED: ['danger', '失败'], CANCEL: ['muted', '取消']
};
const resultBdg = k => { const [c, t] = RESULT_MAP[k] || ['muted', k]; return `<span class="bdg ${c}">${t}</span>`; };

const MONEY = n => n.toLocaleString('zh-CN');
const meter = (pct, label) => `
  <div class="meter">
    <div class="meter-track"><div class="meter-fill" style="--val:${pct}%"></div></div>
    <span class="meter-text">${label || pct + '%'}</span>
  </div>`;

function toast(msg) {
  const el = document.createElement('div');
  el.className = 'toast';
  el.textContent = msg;
  $('#toastRoot').appendChild(el);
  setTimeout(() => el.remove(), 2600);
}

/* ================= 弹层 ================= */
function openModal(title, bodyHTML, footBtns) {
  $('#modalTitle').textContent = title;
  $('#modalBody').innerHTML = bodyHTML;
  const foot = $('#modalFoot');
  foot.innerHTML = '';
  footBtns.forEach(b => {
    const btn = document.createElement('button');
    btn.className = 'btn' + (b.primary ? ' primary' : '');
    btn.textContent = b.text;
    btn.onclick = () => { if (b.onClick) b.onClick(); if (!b.keep) closeModal(); };
    foot.appendChild(btn);
  });
  $('#modalMask').classList.add('open');
}
function closeModal() { $('#modalMask').classList.remove('open'); }

function openDrawer(title, bodyHTML) {
  $('#drawerTitle').textContent = title;
  $('#drawerBody').innerHTML = bodyHTML;
  $('#drawerMask').classList.add('open');
}
function closeDrawer() { $('#drawerMask').classList.remove('open'); }

/* ================= 分页 ================= */
function paginate(rows, pageSize) {
  return {
    total: rows.length,
    pages: Math.max(1, Math.ceil(rows.length / pageSize)),
    slice: (page, size) => rows.slice((page - 1) * (size || pageSize), (page - 1) * (size || pageSize) + (size || pageSize))
  };
}
function pagerHTML(state, pageKey) {
  const { page, pages } = state;
  let html = `<div class="pagination"><span>共 ${state.total} 条</span>`;
  html += `<button class="pg${page <= 1 ? ' disabled' : ''}" data-page="${page - 1}" data-key="${pageKey}"${page <= 1 ? ' disabled' : ''}>‹</button>`;
  for (let i = 1; i <= pages; i++) {
    html += `<button class="pg${i === page ? ' active' : ''}" data-page="${i}" data-key="${pageKey}">${i}</button>`;
  }
  html += `<button class="pg${page >= pages ? ' disabled' : ''}" data-page="${page + 1}" data-key="${pageKey}"${page >= pages ? ' disabled' : ''}>›</button></div>`;
  return html;
}

/* ================= 页面定义 ================= */
const MENUS = [
  { group: '运营总览', items: [['dashboard', '工作台', 'i-dashboard']] },
  { group: '话务资源', items: [['seats', '坐席管理', 'i-seat'], ['skills', '技能组', 'i-skill'], ['queues', '队列监控', 'i-queue'], ['numbers', '号码与中继', 'i-number'], ['cdr', '话单记录', 'i-cdr']] },
  { group: '外呼经营', items: [['outbound', '外呼任务', 'i-outbound']] },
  { group: 'AI 能力', items: [['agents', '智能体', 'i-agent'], ['models', '模型配置', 'i-model']] },
  { group: '平台运营', items: [['tenants', '多租户', 'i-tenant'], ['audit', '操作审计', 'i-audit']] },
  { group: '坐席端', items: [['workbench', '坐席工作台', 'i-workbench']] }
];

const viewState = {};

function linePoints(arr, W, H, P) {
  const max = Math.max.apply(null, arr);
  return arr.map((v, i) => {
    const x = P + i * (W - 2 * P) / (arr.length - 1);
    const y = H - P - (v / max) * (H - 2 * P);
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  }).join(' ');
}

const VIEWS = {
  /* ---------- 工作台 ---------- */
  dashboard: {
    title: '工作台', crumb: ['运营总览', '工作台'],
    render() {
      const d = new Date();
      const hm = `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
      return `
      <div class="grid c4">
        <div class="card stat-card"><div class="stat-label">今日通话</div><div class="stat-value">1,286</div><div class="stat-foot">较昨日 <b class="up">+8.4%</b></div></div>
        <div class="card stat-card"><div class="stat-label">AI 完成率</div><div class="stat-value">68.2<small>%</small></div><div class="stat-foot">AI 独立接听 876 通</div></div>
        <div class="card stat-card"><div class="stat-label">在线坐席</div><div class="stat-value">24<small>/31</small></div><div class="stat-foot">通话中 9 · 示闲 15</div></div>
        <div class="card stat-card"><div class="stat-label">平均通话时长</div><div class="stat-value">3'42"</div><div class="stat-foot">较上周 <b class="down">-6″</b></div></div>
      </div>
      <div class="grid c2 stack-gap">
        <div class="card">
          <h3 class="card-title">24 小时话务趋势
            <span class="chart-legend"><span><i class="legend-line"></i>呼入</span><span><i class="legend-line muted"></i>外呼</span></span>
          </h3>
          <svg class="chart-svg" viewBox="0 0 720 220" role="img" aria-label="话务趋势图">
            <g class="chart-grid">${[0, 1, 2, 3].map(i => `<line x1="20" y1="${20 + i * 50}" x2="700" y2="${20 + i * 50}"/>`).join('')}</g>
            <polygon class="chart-area-in" points="20,200 ${linePoints(DB.inboundTrend, 720, 220, 20)} 700,200"/>
            <polyline class="chart-line-in" points="${linePoints(DB.inboundTrend, 720, 220, 20)}"/>
            <polyline class="chart-line-out" points="${linePoints(DB.outboundTrend, 720, 220, 20)}"/>
            ${[0, 6, 12, 18, 23].map(h => `<text class="chart-text" x="${20 + h * (680 / 23)}" y="216" text-anchor="middle">${String(h).padStart(2, '0')}:00</text>`).join('')}
          </svg>
        </div>
        <div class="card">
          <h3 class="card-title">队列状态 <button class="btn sm" data-go="queues">全部队列</button></h3>
          <div class="table-wrap flat">
            <table>
              <thead><tr><th>队列</th><th>排队</th><th>最长等待</th><th>在线</th></tr></thead>
              <tbody>${DB.queues.map(q => `<tr><td class="cell-main">${q.name}</td><td>${q.waiting ? `<b class="num-warn">${q.waiting}</b>` : '0'}</td><td>${q.longest}</td><td>${q.online}</td></tr>`).join('')}</tbody>
            </table>
          </div>
        </div>
      </div>
      <div class="card stack-gap">
        <h3 class="card-title">实时事件流 <span class="bdg success">AMI · ${hm}</span><button class="btn sm" id="feedToggle">暂停</button></h3>
        <ul class="feed" id="feed"></ul>
      </div>`;
    }
  },

  /* ---------- 坐席管理 ---------- */
  seats: {
    title: '坐席管理', crumb: ['话务资源', '坐席管理'],
    actions: [{ text: '新建坐席', primary: true, icon: 'i-plus', onClick: () => seatForm() }],
    render() {
      const st = viewState.seats || (viewState.seats = { q: '', status: '', page: 1, size: 8 });
      return `
      <div class="toolbar">
        <label class="search-box">${icon('i-search')}<input type="text" id="seatQ" placeholder="姓名 / 工号 / 分机" value="${st.q}"></label>
        <select id="seatStatus">
          <option value="">全部状态</option>
          ${['online', 'idle', 'calling', 'busy', 'offline'].map(k => `<option value="${k}"${st.status === k ? ' selected' : ''}>${STATUS_MAP[k][1]}</option>`).join('')}
        </select>
        <div class="spacer"></div>
        <span class="bdg brand">在岗 ${DB.seats.filter(s => s.status !== 'offline').length} / ${DB.seats.length}</span>
      </div>
      <div id="seatBox">${seatTableHTML(st)}</div>`;
    }
  },

  /* ---------- 技能组 ---------- */
  skills: {
    title: '技能组', crumb: ['话务资源', '技能组'],
    render() {
      return `
      <div class="notice">技能组决定路由分派顺序，坐席按技能组归属参与排队；夜间值守组当前无坐席，呼入将回退到 AI 智能体。</div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>技能组</th><th>归属队列</th><th class="num">坐席数</th><th>服务级别 SLA</th><th>平均接听</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${DB.skills.map(s => `
            <tr><td class="cell-main">${s.name}</td><td>${s.queue}</td><td class="num">${s.agents}</td><td>${s.sla}</td><td>${s.avg}</td><td>${bdg(s.status)}</td>
            <td><button class="btn link">配置</button></td></tr>`).join('')}</tbody>
        </table>
      </div>`;
    }
  },

  /* ---------- 队列监控 ---------- */
  queues: {
    title: '队列监控', crumb: ['话务资源', '队列监控'],
    render() {
      return `
      <div class="grid c2">
        <div class="card">
          <h3 class="card-title">实时队列</h3>
          <div class="table-wrap flat">
          <table>
            <thead><tr><th>队列</th><th>排队</th><th>最长等待</th><th>在线坐席</th><th>状态</th></tr></thead>
            <tbody>${DB.queues.map(q => `
              <tr><td class="cell-main">${q.name}<span class="sub">${q.skill}</span></td>
              <td>${q.waiting ? `<b class="num-warn">${q.waiting}</b>` : '0'}</td>
              <td>${q.longest}</td><td>${q.online}</td><td>${bdg(q.status)}</td></tr>`).join('')}</tbody>
          </table>
          </div>
        </div>
        <div class="card">
          <h3 class="card-title">服务水平（近 30 分钟）</h3>
          ${DB.skills.map(s => `
            <div class="mb-3">
              <div class="sla-row">
                <span>${s.name}</span><span class="muted-cell">${s.sla}</span>
              </div>
              ${meter(Math.max(40, parseInt(s.sla) || 0))}
            </div>`).join('')}
        </div>
      </div>`;
    }
  },

  /* ---------- 号码与中继 ---------- */
  numbers: {
    title: '号码与中继', crumb: ['话务资源', '号码与中继'],
    render() {
      const st = viewState.numbers || (viewState.numbers = { page: 1, size: 8 });
      const pg = paginate(DB.numbers, st.size);
      const page = Math.min(st.page, pg.pages);
      return `
      <div class="toolbar"><span class="bdg brand">共 ${DB.numbers.length} 个号码 / 中继资源</span><div class="spacer"></div><button class="btn primary">接入新 DID</button></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>类型</th><th>号码 / 端点</th><th>路由指向</th><th>归属租户</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${pg.slice(page, st.size).map(n => `
            <tr><td><span class="bdg">${n.type}</span></td><td class="cell-main tnum">${n.value}</td>
            <td>${n.target}</td><td>${n.tenant}</td><td>${bdg(n.status)}</td>
            <td><button class="btn link">路由配置</button></td></tr>`).join('')}</tbody>
        </table>
      </div>
      ${pagerHTML({ page, pages: pg.pages, total: DB.numbers.length }, 'numbers')}`;
    }
  },

  /* ---------- 话单记录 ---------- */
  cdr: {
    title: '话单记录', crumb: ['话务资源', '话单记录'],
    render() {
      const st = viewState.cdr || (viewState.cdr = { q: '', disp: '', page: 1, size: 8 });
      return `
      <div class="toolbar">
        <label class="search-box">${icon('i-search')}<input type="text" id="cdrQ" placeholder="主叫 / 被叫 / 坐席" value="${st.q}"></label>
        <select id="cdrDisp">
          <option value="">全部结果</option>
          ${[['ANSWERED', '已接通'], ['NO_ANSWER', '无人接听'], ['BUSY', '占线'], ['FAILED', '失败'], ['CANCEL', '取消']].map(([k, t]) => `<option value="${k}"${st.disp === k ? ' selected' : ''}>${t}</option>`).join('')}
        </select>
        <div class="spacer"></div>
        <span class="bdg">今日已落库 1,286 条</span>
      </div>
      <div id="cdrBox">${cdrTableHTML(st)}</div>`;
    }
  },

  /* ---------- 外呼任务 ---------- */
  outbound: {
    title: '外呼任务', crumb: ['外呼经营', '外呼任务'],
    render() {
      return `
      <div class="grid c4">
        <div class="card stat-card"><div class="stat-label">进行中</div><div class="stat-value">2</div><div class="stat-foot">当前占用并发 16 路</div></div>
        <div class="card stat-card"><div class="stat-label">今日已拨</div><div class="stat-value">9,420</div><div class="stat-foot">接通率 58.6%</div></div>
        <div class="card stat-card"><div class="stat-label">待执行</div><div class="stat-value">1</div><div class="stat-foot">到时间窗自动起呼</div></div>
        <div class="card stat-card"><div class="stat-label">超时回收</div><div class="stat-value">36</div><div class="stat-foot">已释放线路并标记重呼</div></div>
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>任务</th><th class="num">名单</th><th class="num">已拨 / 接通</th><th class="num">并发</th><th>间隔</th><th>时间窗</th><th class="col-meter">进度</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${DB.outtasks.map(t => {
            const pct = Math.round(t.dialed / t.total * 100);
            return `<tr>
              <td class="cell-main">${t.name}<span class="sub">${t.id}</span></td>
              <td class="num">${MONEY(t.total)}</td>
              <td class="num">${MONEY(t.dialed)} / ${MONEY(t.answered)}</td>
              <td class="num">${t.conc}</td><td>${t.gap}</td><td>${t.window}</td>
              <td>${meter(pct)}</td>
              <td>${bdg(t.status)}</td>
              <td><div class="cell-actions"><button class="btn link" data-task="${t.id}">详情</button><button class="btn link danger">暂停</button></div></td>
            </tr>`;
          }).join('')}</tbody>
        </table>
      </div>`;
    }
  },

  /* ---------- 智能体 ---------- */
  agents: {
    title: '智能体', crumb: ['AI 能力', '智能体'],
    render() {
      return `
      <div class="notice">未配置大模型 Key 的厂商已在启动时整体排除，话务、坐席、工单、话单不受影响；意图识别、情绪分析、槽位抽取退化为规则匹配，配好 Key 重启即自动装载。</div>
      <div class="grid c3">
        ${DB.agents.map(a => `
        <div class="card agent-card">
          <div class="agent-head">
            <span class="agent-icon">${icon('i-agent')}</span>
            <div><div class="agent-name">${a.name}</div><div class="agent-meta">${a.vendor} · ${a.model}</div></div>
            <span class="push-right"><button class="switch${a.on ? ' on' : ''}" data-agent-toggle="${a.name}" aria-label="启用开关"></button></span>
          </div>
          <div class="agent-meta">音色 ${a.voice} · ${a.intent}</div>
          <div class="agent-stats"><span>今日调用 <b>${MONEY(a.today)}</b></span></div>
          <div class="agent-foot"><span class="bdg ${a.on ? 'success' : 'muted'}">${a.on ? '运行中' : '已停用'}</span><button class="btn sm">编排提示词</button></div>
        </div>`).join('')}
      </div>`;
    }
  },

  /* ---------- 模型配置 ---------- */
  models: {
    title: '模型配置', crumb: ['AI 能力', '模型配置'],
    render() {
      return `
      <div class="toolbar"><span class="bdg warn">环境变量 DASHSCOPE_API_KEY 未配置的厂商不加载</span><div class="spacer"></div><button class="btn">探测连通性</button></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>厂商</th><th>模型</th><th>类型</th><th>实时能力</th><th>Key 状态</th><th>启用</th></tr></thead>
          <tbody>${DB.models.map(m => `
            <tr><td class="cell-main">${m.vendor}</td><td class="tnum">${m.model}</td>
            <td>${m.kind}</td><td>${m.realtime ? '<span class="bdg brand">WebSocket</span>' : '<span class="bdg muted">—</span>'}</td>
            <td>${bdg(m.key)}</td><td><button class="switch${m.on ? ' on' : ''}" data-model-toggle="${m.model}" aria-label="启用开关"></button></td></tr>`).join('')}</tbody>
        </table>
      </div>`;
    }
  },

  /* ---------- 多租户 ---------- */
  tenants: {
    title: '多租户', crumb: ['平台运营', '多租户'],
    render() {
      return `
      <div class="notice">队列、分机、中继、DID 全部带租户命名空间；跨租户写返回 401、停用租户返回 403，作用域令牌全程留审计。</div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>租户</th><th class="num">分机</th><th class="num">队列</th><th class="num">DID</th><th class="num">中继</th><th>坐席配额</th><th>到期</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${DB.tenants.map(t => `
            <tr><td class="cell-main">${t.name}</td><td class="num">${t.ext}</td><td class="num">${t.queue}</td><td class="num">${t.did}</td><td class="num">${t.trunk}</td>
            <td>${meter(t.quota)}</td><td>${t.expire}</td><td>${bdg(t.status)}</td>
            <td><button class="btn link">资源详情</button></td></tr>`).join('')}</tbody>
        </table>
      </div>`;
    }
  },

  /* ---------- 操作审计 ---------- */
  audit: {
    title: '操作审计', crumb: ['平台运营', '操作审计'],
    render() {
      const st = viewState.audit || (viewState.audit = { page: 1, size: 8 });
      const pg = paginate(DB.audits, st.size);
      const page = Math.min(st.page, pg.pages);
      return `
      <div class="toolbar"><label class="search-box">${icon('i-search')}<input type="text" placeholder="操作人 / 对象（演示未启用）"></label>
      <div class="spacer"></div><button class="btn">导出 CSV</button></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>时间</th><th>操作人</th><th>租户</th><th>动作</th><th>对象</th><th>来源 IP</th><th>结果</th></tr></thead>
          <tbody>${pg.slice(page, st.size).map(a => `
            <tr><td class="tnum">${a.time}</td><td>${a.user}</td><td>${a.tenant}</td>
            <td><span class="bdg ${/拦截|拒绝/.test(a.result) ? 'danger' : ''}">${a.action}</span></td><td>${a.object}</td>
            <td class="tnum muted-cell">${a.ip}</td><td>${a.result}</td></tr>`).join('')}</tbody>
        </table>
      </div>
      ${pagerHTML({ page, pages: pg.pages, total: DB.audits.length }, 'audit')}`;
    }
  },

  /* ---------- 坐席工作台 ---------- */
  workbench: {
    title: '坐席工作台', crumb: ['坐席端', '坐席工作台'],
    render() {
      return `
      <div class="workbench">
        <div class="wb-block wb-left">
          <h4>坐席签入</h4>
          <div class="wb-seat">
            <span class="avatar">敏</span>
            <div><div class="name-strong">王敏 · XF1001</div><div class="agent-meta">分机 2002 · 售前咨询组</div></div>
          </div>
          <div class="state-btns">
            <button class="btn ${wb.state === 'idle' ? 'active' : ''}" data-wb-state="idle">示闲</button>
            <button class="btn busy ${wb.state === 'busy' ? 'active' : ''}" data-wb-state="busy">示忙</button>
            <button class="btn primary" id="wbSignIn">${wb.signedIn ? '签出' : '签入'}</button>
          </div>
          <div class="hint mt-3">签入后分机 2002 向 Asterisk 注册；未签入时拨号盘不可用。</div>
        </div>
        <div class="wb-block wb-mid">
          <h4>拨号</h4>
          <div class="dial-display small" id="dialNum">请输入号码</div>
          <div class="dial-pad">
            ${['1', '2', '3', '4', '5', '6', '7', '8', '9', '*', '0', '#'].map(k => `<button class="dial-key" data-key="${k}">${k}</button>`).join('')}
            <button class="dial-key fn" data-key="back">删除</button>
          </div>
          <div class="dial-actions">
            <button class="btn primary" id="dialCall">${icon('i-phone')} 拨打</button>
            <button class="btn danger-solid" id="dialHangup">${icon('i-hangup')} 挂断</button>
          </div>
        </div>
        <div class="wb-block wb-right">
          <h4>当前通话</h4>
          <div id="callPanel">${callPanelHTML()}</div>
        </div>
      </div>
      <div class="card stack-gap">
        <h3 class="card-title">今日通话记录</h3>
        <div class="table-wrap flat">
          <table>
            <thead><tr><th>时间</th><th>方向</th><th>对方号码</th><th class="num">时长</th><th>结果</th></tr></thead>
            <tbody id="wbRecords">
              <tr><td>14:29:41</td><td>呼入</td><td>0571-88**6633</td><td class="num">4'48"</td><td>已接通</td></tr>
              <tr><td>14:12:19</td><td>外呼</td><td>138****2210</td><td class="num">1'36"</td><td>已接通</td></tr>
              <tr><td>13:47:03</td><td>内部</td><td>3001</td><td class="num">52"</td><td>已接通</td></tr>
            </tbody>
          </table>
        </div>
      </div>`;
    }
  }
};

/* ================= 坐席工作台状态机 ================= */
const wb = { signedIn: false, state: 'idle', call: null, num: '', timer: null, sec: 0 };

function callPanelHTML() {
  if (!wb.call) {
    return `<div class="wb-call"><div class="status mt-4">暂无通话</div>
      <div class="hint">签入后拨打 4 位分机互拨、70001 进会议、8888 直连 AI 智能体</div></div>`;
  }
  if (wb.call.phase === 'ringing') {
    return `<div class="wb-call"><div class="num">${wb.call.num}</div><div class="status">正在呼叫 …</div>
      <button class="btn" id="cancelCall">取消</button></div>`;
  }
  return `<div class="wb-call">
    <div class="num">${wb.call.num}</div>
    <div class="status">${wb.call.holding ? '已保持 · 等待恢复' : '通话中'} · ${wb.call.target}</div>
    <div class="timer" id="callTimer">${fmtDur(wb.sec)}</div>
    <div class="popup-card">
      <dl>
        <dt>客户</dt><dd>张女士 · 138****2210</dd>
        <dt>归属地</dt><dd>浙江杭州</dd>
        <dt>历史工单</dt><dd>3 件 · 最近：物流时效咨询</dd>
        <dt>标签</dt><dd>VIP · 复购客户</dd>
      </dl>
    </div>
    <div class="call-controls">
      <button class="btn${wb.call.holding ? ' active' : ''}" id="holdBtn">保持</button>
      <button class="btn" id="transferBtn">转接</button>
      <button class="btn danger-solid" id="endBtn">结束</button>
    </div>
  </div>`;
}

function fmtDur(sec) {
  return `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(sec % 60).padStart(2, '0')}`;
}

function refreshCallPanel() {
  const panel = $('#callPanel');
  if (panel) panel.innerHTML = callPanelHTML();
  bindCallControls();
}

function startCall(num) {
  if (!wb.signedIn) { toast('请先签入后再拨号'); return; }
  if (!num) { toast('请输入号码'); return; }
  if (wb.call) { toast('已有进行中的通话'); return; }
  wb.call = { num, phase: 'ringing', holding: false, target: num === '8888' ? 'AI 智能体 · 售后助手' : /^7\d{4}$/.test(num) ? '会议桥 · 10 方' : '内部分机' };
  refreshCallPanel();
  setTimeout(() => {
    if (!wb.call) return;
    wb.call.phase = 'talk';
    wb.sec = 0;
    wb.timer = setInterval(() => { wb.sec++; const t = $('#callTimer'); if (t) t.textContent = fmtDur(wb.sec); }, 1000);
    refreshCallPanel();
  }, 1500);
}

function endCall() {
  if (!wb.call) return;
  clearInterval(wb.timer);
  const rec = `<tr><td>${new Date().toTimeString().slice(0, 8)}</td><td>外呼</td><td class="tnum">${wb.call.num}</td><td class="num">${fmtDur(wb.sec)}</td><td>已接通</td></tr>`;
  const tbody = $('#wbRecords');
  if (tbody) tbody.insertAdjacentHTML('afterbegin', rec);
  toast(`通话结束 · 时长 ${fmtDur(wb.sec)}，话单已落库（演示）`);
  wb.call = null;
  refreshCallPanel();
}

function bindCallControls() {
  const cancel = $('#cancelCall');
  if (cancel) cancel.onclick = () => { wb.call = null; refreshCallPanel(); toast('已取消呼叫'); };
  const hold = $('#holdBtn');
  if (hold) hold.onclick = () => { wb.call.holding = !wb.call.holding; refreshCallPanel(); };
  const transfer = $('#transferBtn');
  if (transfer) transfer.onclick = () => toast('转接需要输入目标分机（演示未启用）');
  const end = $('#endBtn');
  if (end) end.onclick = endCall;
}

/* ================= 坐席表单 / 详情 ================= */
function seatForm() {
  openModal('新建坐席', `
    <div class="form-grid">
      <div class="form-item"><label>姓名 <i>*</i></label><input type="text" placeholder="坐席姓名"></div>
      <div class="form-item"><label>工号 <i>*</i></label><input type="text" placeholder="XF10xx"></div>
      <div class="form-item"><label>分机号 <i>*</i></label><input type="text" placeholder="2xxx" maxlength="4"></div>
      <div class="form-item"><label>SIP 密码</label><input type="text" placeholder="留空自动生成"></div>
      <div class="form-item"><label>技能组</label><select><option>售前咨询组</option><option>售后支持组</option><option>订单查询组</option><option>技术支持组</option><option>VIP 专线组</option></select></div>
      <div class="form-item"><label>并发上限</label><select><option>1</option><option>2</option><option>3</option></select></div>
      <div class="form-item full"><label>备注</label><textarea rows="3" placeholder="选填"></textarea></div>
    </div>`,
    [{ text: '取消' }, { text: '保存', primary: true, onClick: () => toast('坐席已创建（演示）') }]);
}

function taskDetail(id) {
  const t = DB.outtasks.find(x => x.id === id);
  if (!t) return;
  openDrawer(`任务详情 · ${t.id}`, `
    <div class="stat-card card"><div class="stat-label">${t.name}</div>
      <div class="stat-row">
        <div><div class="stat-value">${MONEY(t.total)}</div><div class="stat-foot">名单总数</div></div>
        <div><div class="stat-value">${MONEY(t.dialed)}</div><div class="stat-foot">已拨打</div></div>
        <div><div class="stat-value">${MONEY(t.answered)}</div><div class="stat-foot">接通</div></div>
        <div><div class="stat-value">${Math.round(t.answered / (t.dialed || 1) * 100)}%</div><div class="stat-foot">接通率</div></div>
      </div>
    </div>
    <h4 class="drawer-h4">拨打参数</h4>
    <div class="popup-card"><dl>
      <dt>并发上限</dt><dd>${t.conc} 路</dd>
      <dt>呼叫间隔</dt><dd>${t.gap}</dd>
      <dt>时间窗</dt><dd>${t.window}</dd>
      <dt>状态</dt><dd>${STATUS_MAP[t.status][1]}</dd>
    </dl></div>
    ${t.fail.length ? `<h4 class="drawer-h4">失败原因分布</h4>
    <div class="popup-card">${t.fail.map(f => `<div class="mb-2">${meter(f.v, f.k + ' ' + f.v + '%')}</div>`).join('')}</div>` : ''}`);
}

function playRecord(uid) {
  const bars = Array.from({ length: 36 }, (_, i) => {
    const lv = Math.abs(Math.sin(i * 1.7));
    const cls = lv < .25 ? 'wh1' : lv < .45 ? 'wh2' : lv < .6 ? 'wh3' : lv < .75 ? 'wh4' : lv < .9 ? 'wh5' : 'wh6';
    return `<i class="${cls}"></i>`;
  }).join('');
  openDrawer('录音回放', `
    <div class="player">
      <button class="icon-btn sm" aria-label="播放">${icon('i-play')}</button>
      <div class="wave">${bars}</div>
      <time>02:05</time>
    </div>
    <div class="popup-card mt-4"><dl>
      <dt>Unique ID</dt><dd>${uid}</dd>
      <dt>编码</dt><dd>PCMU · 8 kHz · 64 Kbit/s</dd>
      <dt>存储</dt><dd>MinIO · bucket=calls-recordings</dd>
      <dt>保留期</dt><dd>90 天</dd>
    </dl></div>`);
}

/* ================= 坐席 / 话单局部表格（筛选与分页只刷新表格，不重建输入框） ================= */
function seatTableHTML(st) {
  const rows = DB.seats.filter(s =>
    (!st.q || s.name.includes(st.q) || s.ext.includes(st.q) || s.no.toLowerCase().includes(st.q.toLowerCase())) &&
    (!st.status || s.status === st.status));
  const pg = paginate(rows, st.size);
  const page = Math.min(st.page, pg.pages);
  return `
      <div class="table-wrap">
        <table>
          <thead><tr><th>工号</th><th>姓名</th><th>分机</th><th>SIP 账号</th><th>技能组</th><th class="num">并发</th><th>状态</th><th>注册设备</th><th>操作</th></tr></thead>
          <tbody>${pg.slice(page, st.size).map(s => `
            <tr>
              <td>${s.no}</td>
              <td class="cell-main">${s.name}</td>
              <td>${s.ext}</td>
              <td>${s.sip}</td>
              <td>${s.skill}</td>
              <td class="num">${s.conc}</td>
              <td>${bdg(s.status)}</td>
              <td><span class="sub">${s.device}</span></td>
              <td><div class="cell-actions">
                <button class="btn link" data-seat-edit="${s.no}">编辑</button>
                <button class="btn link danger" data-seat-toggle="${s.no}">${s.status === 'offline' ? '启用' : '禁用'}</button>
              </div></td>
            </tr>`).join('')}</tbody>
        </table>
        ${rows.length ? '' : emptyHTML('没有匹配的坐席')}
      </div>
      ${pagerHTML({ page, pages: pg.pages, total: rows.length }, 'seats')}`;
}

function cdrTableHTML(st) {
  const rows = DB.cdrs.filter(c =>
    (!st.q || c.from.includes(st.q) || c.to.includes(st.q) || c.seat.includes(st.q)) &&
    (!st.disp || c.disp === st.disp));
  const pg = paginate(rows, st.size);
  const page = Math.min(st.page, pg.pages);
  return `
      <div class="table-wrap">
        <table>
          <thead><tr><th>Unique ID</th><th>方向</th><th>主叫</th><th>被叫</th><th>坐席 / 队列</th><th>开始</th><th class="num">振铃</th><th class="num">通话</th><th>结果</th><th>操作</th></tr></thead>
          <tbody>${pg.slice(page, st.size).map(c => `
            <tr>
              <td class="tnum muted-cell">${c.uid}</td>
              <td><span class="bdg ${c.dir === '呼入' ? 'brand' : c.dir === '外呼' ? '' : 'muted'}">${c.dir}</span></td>
              <td class="tnum">${c.from}</td>
              <td class="tnum">${c.to}</td>
              <td>${c.seat}</td><td>${c.start}</td><td class="num">${c.ring}</td><td class="num">${c.dur}</td>
              <td>${resultBdg(c.disp)}</td>
              <td><button class="btn link" data-play="${c.uid}">录音</button></td>
            </tr>`).join('')}</tbody>
        </table>
        ${rows.length ? '' : emptyHTML('没有匹配的话单')}
      </div>
      ${pagerHTML({ page, pages: pg.pages, total: rows.length }, 'cdr')}`;
}

/* 局部框内分页绑定 */
function pagersIn(root) {
  $$('.pg[data-key]', root).forEach(btn => btn.addEventListener('click', () => {
    if (btn.disabled) return;
    const k = btn.dataset.key;
    if (!viewState[k]) return;
    viewState[k].page = Math.max(1, parseInt(btn.dataset.page, 10));
    const box = document.getElementById(k + 'Box');
    if (!box) return;
    box.innerHTML = k === 'seats' ? seatTableHTML(viewState.seats) : cdrTableHTML(viewState.cdr);
    pagersIn(box);
  }));
}

/* ================= 空态 ================= */
function emptyHTML(text) {
  return `<div class="empty">${icon('i-search')}<p>${text}</p></div>`;
}

/* ================= 路由与渲染 ================= */
let feedTimer = null;

function renderMenu(active) {
  $('#menu').innerHTML = MENUS.map(g => `
    <div class="menu-group">${g.group}</div>
    ${g.items.map(([key, label, ic]) => `<a class="menu-item${key === active ? ' active' : ''}" href="#/${key}">${icon(ic)}<span>${label}</span></a>`).join('')}
  `).join('');
}

function startFeed() {
  stopFeed();
  const feed = $('#feed');
  if (!feed) return;
  const pool = DB.eventPool.slice();
  let idx = 0;
  const push = flash => {
    if (!$('#feed')) { stopFeed(); return; }
    const [time, ev, text] = pool[idx++ % pool.length];
    const li = document.createElement('li');
    if (flash) li.className = 'new';
    li.innerHTML = `<time>${time}</time><span class="ev">${ev}</span><span>${text}</span>`;
    feed.prepend(li);
    while (feed.children.length > 8) feed.lastChild.remove();
  };
  for (let i = 0; i < 5; i++) push(false);
  feedTimer = setInterval(() => push(true), 5000);
  const t = $('#feedToggle');
  if (t) { t.textContent = '暂停'; t.onclick = () => { stopFeed(); t.textContent = '继续'; t.onclick = startFeed; }; }
}
function stopFeed() { if (feedTimer) { clearInterval(feedTimer); feedTimer = null; } }

function route() {
  const key = (location.hash || '#/dashboard').replace('#/', '');
  const view = VIEWS[key] || VIEWS.dashboard;
  stopFeed();
  renderMenu(key);
  $('#pageTitle').textContent = view.title;
  $('#crumbs').innerHTML = view.crumb.map(c => `<span>${c}</span>`).join('');
  const actions = $('#pageActions');
  actions.innerHTML = '';
  (view.actions || []).forEach(a => {
    const btn = document.createElement('button');
    btn.className = 'btn' + (a.primary ? ' primary' : '');
    btn.innerHTML = `${a.icon ? icon(a.icon) : ''}${a.text}`;
    btn.onclick = a.onClick;
    actions.appendChild(btn);
  });
  $('#view').innerHTML = view.render();
  bindView(key);
  if (key === 'dashboard') startFeed();
  closeNav();
}

/* 行内动作绑定（用于 #view 与局部 box） */
function bindRowActions(root) {
  $$('[data-seat-toggle]', root).forEach(b => b.addEventListener('click', () => {
    const s = DB.seats.find(x => x.no === b.dataset.seatToggle);
    if (s) toast(`${s.name} 已${s.status === 'offline' ? '启用' : '禁用'}（演示）`);
  }));
  $$('[data-seat-edit]', root).forEach(b => b.addEventListener('click', () => {
    const s = DB.seats.find(x => x.no === b.dataset.seatEdit);
    toast(`编辑坐席 ${s.name}（演示）`);
  }));
  $$('[data-play]', root).forEach(b => b.addEventListener('click', () => playRecord(b.dataset.play)));
}

function bindView(key) {
  /* 坐席 / 话单：筛选只刷新表格框，输入框不被重建、焦点与输入值保留 */
  const seatBox = $('#seatBox');
  if (seatBox) {
    const applySeats = () => { seatBox.innerHTML = seatTableHTML(viewState.seats); pagersIn(seatBox); bindRowActions(seatBox); };
    $('#seatQ').addEventListener('input', e => { viewState.seats.q = e.target.value.trim(); viewState.seats.page = 1; applySeats(); });
    $('#seatStatus').addEventListener('change', e => { viewState.seats.status = e.target.value; viewState.seats.page = 1; applySeats(); });
    pagersIn(seatBox);
    bindRowActions(seatBox);
  }
  const cdrBox = $('#cdrBox');
  if (cdrBox) {
    const applyCdr = () => { cdrBox.innerHTML = cdrTableHTML(viewState.cdr); pagersIn(cdrBox); bindRowActions(cdrBox); };
    $('#cdrQ').addEventListener('input', e => { viewState.cdr.q = e.target.value.trim(); viewState.cdr.page = 1; applyCdr(); });
    $('#cdrDisp').addEventListener('change', e => { viewState.cdr.disp = e.target.value; viewState.cdr.page = 1; applyCdr(); });
    pagersIn(cdrBox);
    bindRowActions(cdrBox);
  }
  /* 分页（局部框内的由 pagersIn 负责，这里管其余整页分页） */
  $$('.pg[data-key]').forEach(btn => btn.addEventListener('click', () => {
    if (btn.disabled) return;
    if (btn.closest('#seatBox') || btn.closest('#cdrBox')) return;
    const k = btn.dataset.key;
    const next = parseInt(btn.dataset.page, 10);
    if (next < 1) return;
    viewState[k].page = next;
    rerender();
  }));
  $$('[data-task]').forEach(b => b.addEventListener('click', () => taskDetail(b.dataset.task)));
  /* seats 的录音按钮与行内动作同处表格框，统一在局部刷新后重绑 */
  $$('[data-agent-toggle]').forEach(sw => sw.addEventListener('click', () => { sw.classList.toggle('on'); toast('智能体状态已切换（演示）'); }));
  $$('[data-model-toggle]').forEach(sw => sw.addEventListener('click', () => { sw.classList.toggle('on'); toast('模型启用状态已切换（演示）'); }));
  $$('[data-go]').forEach(b => b.addEventListener('click', () => { location.hash = '#/' + b.dataset.go; }));

  if (key === 'workbench') {
    $$('.dial-key[data-key]').forEach(k => k.addEventListener('click', () => {
      if (!wb.signedIn) { toast('请先签入'); return; }
      const v = k.dataset.key;
      if (v === 'back') wb.num = wb.num.slice(0, -1);
      else if (wb.num.length < 12) wb.num += v;
      const d = $('#dialNum');
      if (d) d.textContent = wb.num || '请输入号码';
    }));
    $('#dialCall').addEventListener('click', () => startCall(wb.num));
    $('#dialHangup').addEventListener('click', endCall);
    $('#wbSignIn').addEventListener('click', () => {
      if (wb.signedIn && wb.call) endCall();
      wb.signedIn = !wb.signedIn;
      toast(wb.signedIn ? '签入成功 · 分机 2002 已注册' : '已签出');
      rerender();
    });
    $$('[data-wb-state]').forEach(b => b.addEventListener('click', () => {
      if (!wb.signedIn) { toast('请先签入'); return; }
      wb.state = b.dataset.wbState;
      toast(wb.state === 'busy' ? '已示忙 · 不再接入呼入' : '已示闲 · 等待接入');
      rerender();
    }));
    bindCallControls();
  }
}

function rerender() {
  const key = (location.hash || '#/dashboard').replace('#/', '');
  const view = VIEWS[key] || VIEWS.dashboard;
  $('#view').innerHTML = view.render();
  bindView(key);
}

/* ================= 顶栏与导航 ================= */
function closeNav() {
  $('#sidenav').classList.remove('open');
  $('#navMask').classList.remove('show');
}

function initChrome() {
  $('#navToggle').addEventListener('click', () => {
    const open = $('#sidenav').classList.toggle('open');
    $('#navMask').classList.toggle('show', open);
  });
  $('#navMask').addEventListener('click', closeNav);
  $('#bannerClose').addEventListener('click', () => $('#demoBanner').classList.add('hide'));
  $('#bellBtn').addEventListener('click', () => toast('3 条未读通知：2 个队列超阈值、1 条外呼任务失败（演示）'));
  $('#tenantSelect').addEventListener('change', e => toast(`已切换到租户：${e.target.value}`));
  $('#modalClose').addEventListener('click', closeModal);
  $('#modalMask').addEventListener('click', e => { if (e.target.id === 'modalMask') closeModal(); });
  $('#drawerClose').addEventListener('click', closeDrawer);
  $('#drawerMask').addEventListener('click', e => { if (e.target.id === 'drawerMask') closeDrawer(); });
}

window.addEventListener('hashchange', route);

initChrome();
route();
