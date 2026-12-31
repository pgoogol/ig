import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// Front woła adresy względne i nie zna żadnego hosta. W obrazie rozdziela je Caddy, a tutaj
// serwer deweloperski.
const proxy = { '/reels/api/v1': 'http://localhost:8083' }

export default defineConfig({
  plugins: [react()],
  resolve: { tsconfigPaths: true },
  server: { port: 5174, proxy },
  preview: { port: 5174, proxy },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
  },
})
