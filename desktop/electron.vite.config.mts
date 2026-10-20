// Build setup for the three parts of the app: main (Node side), preload (the bridge) and renderer (the React UI).
// Everything is bundled, so the installed app needs no node_modules folder.
import { resolve } from 'node:path'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'electron-vite'

const alias = {
  '@shared': resolve('../shared'),
  '@core': resolve('src/core'),
  '@data': resolve('src/data'),
}

export default defineConfig({
  main: {
    resolve: { alias },
    // Built into Electron's Node; the Node that runs the build doesn't know it yet.
    build: { rollupOptions: { external: ['node:sqlite'] } },
  },
  preload: {},
  renderer: {
    resolve: { alias },
    plugins: [react(), tailwindcss()],
    server: {
      fs: { allow: [resolve('..')] }, // the shared scenario files live next to this folder
      watch: { usePolling: true, interval: 250 }, // OneDrive sometimes misses file events
    },
  },
})
