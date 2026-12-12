/**
 * 守卫：构建产物里不允许出现「外壳宽度上限」（如 max-width:1600px）。
 * 内容区必须铺满侧栏之外的宽度，否则 1920/2560 屏右侧会留一整块空白。
 * 阅读型页面在页内限宽是允许的，所以只看外壳三件套的 CSS。
 */
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const ASSETS = new URL('../dist/assets/', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1');
const SHELL = /BasicLayout-.*\.css$/;
const BAD = /max-width:\s*(\d{3,})px/g;

const bad = [];
for (const name of readdirSync(ASSETS)) {
  if (!SHELL.test(name)) continue;
  const css = readFileSync(join(ASSETS, name), 'utf8');
  for (const m of css.matchAll(BAD)) {
    if (Number(m[1]) >= 600) bad.push(`${name}: ${m[0]}`);
  }
}

if (bad.length) {
  console.error('✗ 外壳被写死宽度上限，宽屏会右侧留白：');
  bad.forEach((b) => console.error('  ' + b));
  process.exit(1);
}
console.log('✓ 外壳宽度无上限（内容区铺满侧栏之外）');
