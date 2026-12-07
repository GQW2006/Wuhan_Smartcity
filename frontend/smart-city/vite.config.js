import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'


// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    // 开发环境跨域由 Vite 代理解决，后端无需再开 CORS
    // 后端端口被占用时，可用 VITE_PROXY_TARGET 覆盖代理地址
    proxy: {
      '/api': process.env.VITE_PROXY_TARGET || 'http://127.0.0.1:5000',
    },
  },
})