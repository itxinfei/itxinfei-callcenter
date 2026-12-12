/**
 * 守卫：模板里禁止出现静态 style="..."（DESIGN.md §8）。
 * 动态绑定 :style 与伪元素无关，允许；宽的写法改 .xf-w-*，间距改 .xf-mb-* 等工具类。
 */
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

const ROOT = new URL('../src/', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1');

const files = [];
(function walk(dir) {
  for (const name of readdirSync(dir)) {
    const full = join(dir, name);
    if (statSync(full).isDirectory()) walk(full);
    else if (full.endsWith('.vue')) files.push(full);
  }
})(ROOT);

const hits = [];
for (const file of files) {
  const lines = readFileSync(file, 'utf8').split('\n');
  const scriptAt = lines.findIndex((l) => l.trim().startsWith('<script'));
  const end = scriptAt === -1 ? lines.length : scriptAt;
  for (let i = 0; i < end; i += 1) {
    // 只抓静态属性：style="..."，排除 :style 与 v-bind:style
    const m = lines[i].match(/(^|[\s"'`])(style)="([^"]*)"/);
    if (m) hits.push(`${relative(process.cwd(), file)}:${i + 1}  style="${m[3].slice(0, 40)}"`);
  }
}

if (hits.length) {
  console.error(`✗ 模板内联样式 ${hits.length} 处，改用 .xf-w-* / .xf-mb-* 等工具类：`);
  hits.slice(0, 30).forEach((h) => console.error('  ' + h));
  process.exit(1);
}
console.log('✓ 模板内联样式 0 处');
