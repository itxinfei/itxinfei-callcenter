import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  // 单体模式默认指向 xfhj-boot 9999，微服务模式指向网关 9000
  const target = env.VITE_PROXY_TARGET || 'http://127.0.0.1:9999'

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('src', import.meta.url))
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
      rollupOptions: {
        input: {
          main: fileURLToPath(new URL('index.html', import.meta.url)),
          softphone: fileURLToPath(new URL('softphone.html', import.meta.url))
        }
      }
    }
  }
})
