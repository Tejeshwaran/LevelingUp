// window.lu: the app's calls, offered by the preload script.
import type { LuApi } from '../../preload/api'

declare global {
  interface Window {
    lu: LuApi
  }
}

export {}
