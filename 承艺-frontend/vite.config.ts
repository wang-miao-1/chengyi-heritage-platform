import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'
import UnoCSS from 'unocss/vite'

// Vite 配置：Vue 插件、UnoCSS、@ 别名，以及把 /api 代理到本地后端
export default defineConfig({
  plugins: [vue(), UnoCSS()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.spec.ts'],
    restoreMocks: true,
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/echarts')) return 'vendor-echarts'
          if (id.includes('node_modules/video.js') || id.includes('node_modules/@videojs')) return 'vendor-video'
          if (id.includes('node_modules/fabric')) return 'vendor-fabric'
          return undefined
        },
      },
    },
  },
  server: {
    port: 5173,
    proxy: {
      // 后端 context-path 已是 /api，这里保持路径原样转发
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
