import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv, type Plugin } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * demo 构建专用入口注入：装配层放在项目根 demo/（不进 src），
 * 只有 --mode demo 才给 src/main.ts 顶部补两行；真实构建源码无任何 demo 引用。
 */
function demoBoot(isDemo: boolean): Plugin {
  return {
    name: 'xf-demo-boot',
    enforce: 'pre',
    transform(code, id) {
      if (!isDemo) return null
      const file = id.split('?')[0]
      if (!/[/\\]src[/\\]main\.ts$/.test(file)) return null
      return `import { setupDemo } from '@demo/install-demo'\nsetupDemo()\n${code}`
    },
    // 标题只在 demo 构建里改成「演示」，真实产物保持正式站名
    transformIndexHtml(html) {
      if (!isDemo) return html
      return html.replace(
        '<title>心飞呼叫 · 云呼叫中心管理后台</title>',
        '<title>心飞呼叫 · 管理端演示</title>'
      )
    }
  }
}

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  // 单体模式默认指向 itxinfei-callcenter-boot 9999，微服务模式指向网关 9000
  const target = env.VITE_PROXY_TARGET || 'http://127.0.0.1:9999'

  // demo 构建：base 走子路径（两站同 URL），产物落 dist-demo，不与 dist 混用
  const isDemo = env.VITE_DEMO === 'true'

  return {
    // demo 走绝对前缀 /itxinfei-callcenter/demo/admin/（对齐 GitHub Pages 子路径，CF 由 _redirects 抹平）
    base: isDemo ? env.VITE_BASE || '/' : '/',
    plugins: [vue(), demoBoot(isDemo)],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('src', import.meta.url)),
        // 演示装配层：与 src 同级，只有 demo 模式插件注入时才会被引用
        '@demo': fileURLToPath(new URL('demo', import.meta.url))
      }
    },
    server: {
      port: 3008,
      host: true,
      proxy: {
        '/api': {
          target,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, '')
        }
      }
    },
    build: {
      // demo 产物落 dist-demo，不覆盖常规 dist；两页入口保持后台 + 软电话
      outDir: isDemo ? 'dist-demo' : 'dist',
      rollupOptions: {
        input: {
          main: fileURLToPath(new URL('index.html', import.meta.url)),
          softphone: fileURLToPath(new URL('softphone.html', import.meta.url))
        }
      }
    }
  }
})
