// Tests for the rules and the data layer. They run in plain Node, without Electron.
import { resolve } from 'node:path'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  resolve: {
    alias: {
      '@shared': resolve('../shared'),
      '@core': resolve('src/core'),
      '@data': resolve('src/data'),
    },
  },
  test: { include: ['tests/**/*.test.ts'], environment: 'node' },
})
