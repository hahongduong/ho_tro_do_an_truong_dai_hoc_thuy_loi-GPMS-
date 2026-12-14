import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { fileURLToPath, URL } from 'node:url'
import { visualizer } from 'rollup-plugin-visualizer'
import { defineConfig } from 'vitest/config'

export default defineConfig(({ mode }) => {
  const analyzeBundle = mode === 'analyze'

  return {
    test: {
      environment: 'jsdom',
      setupFiles: ['./tests/setup.ts'],
      clearMocks: true,
      fileParallelism: false,
    },
    // Lecturer chạy cổng 5173, Student chạy 5174 — chạy song song được
    server: { port: 5173, strictPort: true },
    preview: { port: 5173, strictPort: true },
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    plugins: [
      tailwindcss(),
      react(),
      ...(analyzeBundle
        ? [
            visualizer({
              filename: 'dist/bundle-analysis.html',
              gzipSize: true,
              brotliSize: true,
              open: false,
            }),
          ]
        : []),
    ],
  }
})
