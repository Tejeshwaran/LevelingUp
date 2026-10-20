// The bridge between the screens and the app: offers window.lu and nothing else (no Node, no file access).
import { contextBridge, ipcRenderer } from 'electron'
import { CALLS, type LuApi, type SyncStatus } from './api'

const api = Object.fromEntries(CALLS.map((name) => [name, (...args: unknown[]) => ipcRenderer.invoke('lu', name, ...args)])) as Record<string, unknown>

api.onChanged = (cb: () => void) => {
  const h = () => cb()
  ipcRenderer.on('lu:changed', h)
  return () => ipcRenderer.removeListener('lu:changed', h)
}

api.onSync = (cb: (s: SyncStatus) => void) => {
  const h = (_e: unknown, s: SyncStatus) => cb(s)
  ipcRenderer.on('lu:sync', h)
  return () => ipcRenderer.removeListener('lu:sync', h)
}

contextBridge.exposeInMainWorld('lu', api as unknown as LuApi)
