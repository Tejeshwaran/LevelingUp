// The app's main process: the window, the tray icon, the local database, sync, and the answers to the screens' calls.
// There is no lock on the PC. The PC shows the same mission as the phone and can tick tasks 2 to 5.
import { join } from 'node:path'
import { app, BrowserWindow, ipcMain, Menu, nativeImage, powerMonitor, shell, Tray } from 'electron'
import { type Scenario, scenarioById } from '@core/content'
import { localDate } from '@core/dates'
import { PRODUCTIVE_KINDS } from '@core/mission'
import type { ProductiveKind } from '@core/types'
import { Api, ApiError } from '@data/api'
import { ContentStore } from '@data/content-store'
import { Repo } from '@data/repo'
import { SqliteStore } from '@data/sqlite-store'
import { SyncEngine } from '@data/sync'
import { Updater } from '@data/updates'
import type { CallName, LoginResult, LuApi, SyncStatus } from '../preload/api'
import { CALLS } from '../preload/api'
import appIcon from '../../build/icon.png?asset'
import { Config } from './config'
import { badge } from './png'

const SYNC_EVERY_MS = 5 * 60 * 1000
const CHECK_UPDATES_EVERY_MS = 24 * 60 * 60 * 1000
const startHidden = process.argv.includes('--hidden')

// Dev only: a separate data folder for test runs, so they never touch your real data.
if (!app.isPackaged && process.env.LU_USER_DATA) app.setPath('userData', process.env.LU_USER_DATA)
if (!app.requestSingleInstanceLock()) app.quit()
app.setAppUserModelId('com.example.levelingup')

let win: BrowserWindow | null = null
let tray: Tray | null = null
let quitting = false

app.whenReady().then(() => {
  const dir = app.getPath('userData')
  const config = new Config(join(dir, 'config.json'))
  const store = new SqliteStore(join(dir, 'levelingup.sqlite'))
  const content = new ContentStore(join(dir, 'content-pack.json'))
  const repo = new Repo({ store, userId: () => config.data.userId, content: () => content.current })
  const api = new Api(() => config.data.serverUrl)
  const updater = new Updater(api, app.getVersion(), () => content.current)
  /** Each running scenario keeps the copy it started with, even if a new pack arrives meanwhile. */
  const runs = new Map<string, Scenario>()
  const engine = new SyncEngine(store, api, {
    token: () => config.token(),
    cursor: () => config.data.cursor,
    saveSync: (c, at) => config.saveSync(c, at),
    expire: () => config.expireToken(),
  })

  // ---- Sync ----

  let syncState: SyncStatus['state'] = 'idle'
  const status = (): SyncStatus => ({
    state: syncState, lastSyncAt: config.data.lastSyncAt, unsynced: store.countDirty(), error: engine.lastError,
  })
  const sendSync = () => win?.webContents.send('lu:sync', status())

  async function runSync(): Promise<SyncStatus> {
    if (!config.token()) return status()
    syncState = 'syncing'
    sendSync()
    const wasLoggedIn = !!config.token()
    syncState = await engine.run()
    if (syncState === 'offline') syncSoon(60_000) // try again in a minute, not only at the next 5-minute round
    if (engine.changedLocal || (wasLoggedIn && !config.token())) changed(false)
    sendSync()
    return status()
  }

  let syncTimer: NodeJS.Timeout | undefined
  const syncSoon = (delay = 2000) => {
    clearTimeout(syncTimer)
    syncTimer = setTimeout(() => void runSync(), delay) // a few quick ticks become one sync
  }

  /** Data changed: screens reload, the tray updates, and (for changes made here) a sync is queued. */
  function changed(local: boolean) {
    win?.webContents.send('lu:changed')
    updateTray()
    if (local) syncSoon()
  }

  // ---- Answers to the screens ----

  const str = (v: unknown, max = 500) => {
    if (typeof v !== 'string' || v.length > max) throw new Error('Bad input')
    return v
  }
  const date = (v: unknown) => {
    const d = str(v, 10)
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) throw new Error('Bad date')
    return d
  }

  async function login(urlIn: unknown, emailIn: unknown, passwordIn: unknown, create: unknown): Promise<LoginResult> {
    const url = str(urlIn).trim().replace(/\/+$/, '')
    if (!/^https?:\/\/[^\s/]+/.test(url)) return { ok: false, error: 'The server address must start with http:// or https://' }
    const loginApi = new Api(() => url)
    try {
      const res = create ? await loginApi.register(str(emailIn), str(passwordIn, 200)) : await loginApi.login(str(emailIn), str(passwordIn, 200))
      if (config.data.userId !== res.user.id) {
        store.clear() // a different account: start with an empty cache
        config.data.cursor = 0
        config.data.lastSyncAt = null
      }
      config.saveLogin(res.token, res.user.id, res.user.email, url)
      changed(false)
      void runSync()
      return { ok: true }
    } catch (e) {
      return { ok: false, error: e instanceof ApiError ? e.message : 'Something went wrong. Try again.' }
    }
  }

  const handlers: { [K in CallName]: (...args: unknown[]) => ReturnType<LuApi[K]> | Awaited<ReturnType<LuApi[K]>> } = {
    session: () => {
      const { userId, email, serverUrl } = config.data
      return config.token() && userId && email ? { userId, email, serverUrl } : null
    },
    lastServerUrl: () => config.data.serverUrl,
    login: (u, e, p, c) => login(u, e, p, c),
    logout: async () => {
      await runSync() // last chance to send changes made here
      store.clear()
      config.clearLogin()
      changed(false)
    },
    today: () => localDate(),

    mission: () => repo.mission(),
    toggleTask: (id) => mutate(() => repo.toggleTask(str(id))),
    chooseProductive: (d, kind) => mutate(() => {
      if (!PRODUCTIVE_KINDS.some((k) => k.kind === kind)) throw new Error('Bad kind')
      repo.chooseProductive(date(d), kind as ProductiveKind)
    }),
    addTask: (d, title) => mutate(() => repo.addCustom(date(d), str(title))),
    deleteTask: (id) => mutate(() => repo.deleteTask(str(id))),

    finishedScenarios: () => repo.finishedScenarioIds(),
    startScenario: (id) => mutate(() => {
      const s = scenarioById(str(id, 64), content.current.scenarios)
      if (!s) throw new Error('Unknown scenario')
      const run = repo.startScenario(s)
      runs.set(run, s)
      return run
    }),
    finishScenario: (run, id, correct) => mutate(() => {
      if (typeof correct !== 'number' || correct < 0 || correct > 100) throw new Error('Bad score')
      const s = runs.get(str(run)) ?? scenarioById(str(id, 64), content.current.scenarios) ?? scenarioById(str(id, 64))
      if (!s) throw new Error('Unknown scenario')
      runs.delete(str(run))
      return repo.finishScenario(str(run), s, Math.floor(correct))
    }),

    content: () => content.current,
    updates: () => ({ ...updater.info, dismissedAppVersion: config.data.dismissedAppVersion }),
    checkUpdates: () => checkUpdates(),
    downloadContent: async () => {
      try {
        const pack = await updater.downloadContent()
        content.save(pack)
        changed(false)
        return { ok: true, version: pack.version, count: pack.scenarios.length }
      } catch (e) {
        return { ok: false, error: e instanceof Error ? e.message : 'Something went wrong. Try again.' }
      }
    },
    openAppDownload: () => {
      const url = updater.info.app?.url
      if (url?.startsWith('https://')) void shell.openExternal(url) // the browser downloads it; nothing installs by itself
    },
    dismissAppUpdate: () => {
      config.data.dismissedAppVersion = updater.info.app?.version ?? null
      config.save()
      changed(false)
    },

    deck: () => repo.deck(),
    reviewSession: (d) => repo.reviewSession(date(d)),
    answerWord: (id, knew, d) => mutate(() => repo.answerWord(str(id), knew === true, date(d))),
    finishReview: (d) => mutate(() => repo.finishReview(date(d))),

    progress: () => repo.progress(),

    syncNow: () => runSync(),
    syncStatus: () => status(),
    appInfo: () => ({ version: app.getVersion(), openAtLogin: app.getLoginItemSettings().openAtLogin, canOpenAtLogin: app.isPackaged }),
    setOpenAtLogin: (on) => {
      if (app.isPackaged) app.setLoginItemSettings({ openAtLogin: on === true, args: ['--hidden'] })
    },
  }

  async function checkUpdates() {
    await updater.check()
    changed(false)
    return { ...updater.info, dismissedAppVersion: config.data.dismissedAppVersion }
  }

  function mutate<R>(fn: () => R): R {
    const out = fn()
    changed(true)
    return out
  }

  ipcMain.handle('lu', async (event, name: unknown, ...args: unknown[]) => {
    // Only our own window may call.
    if (!win || event.sender !== win.webContents) throw new Error('Not allowed')
    if (typeof name !== 'string' || !(CALLS as readonly string[]).includes(name)) throw new Error('Unknown call')
    return handlers[name as CallName](...args)
  })

  // ---- Tray ----

  tray = new Tray(nativeImage.createEmpty())
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Open Leveling Up', click: () => showWindow() },
    { label: 'Sync now', click: () => void runSync() },
    { type: 'separator' },
    { label: 'Quit', click: () => { quitting = true; app.quit() } },
  ]))
  tray.on('click', () => showWindow())

  function updateTray() {
    if (!tray) return
    const loggedIn = !!config.token() && !!config.data.userId
    const m = loggedIn ? repo.mission() : null
    const left = m ? m.missing.length : null
    const streak = m && m.xp.current > 0 ? ` · ${m.xp.current}-day streak` : ''
    const AMBER: [number, number, number] = [244, 184, 96]
    const TEAL: [number, number, number] = [79, 182, 176]
    const GREY: [number, number, number] = [120, 116, 140]
    const INK: [number, number, number] = [30, 27, 46]
    const draw = (size: number) =>
      left === null ? badge(size, GREY, INK, '0') : left === 0 ? badge(size, TEAL, INK, 'tick') : badge(size, AMBER, INK, String(Math.min(left, 9)))
    const img = nativeImage.createFromBuffer(draw(32), { scaleFactor: 2 })
    img.addRepresentation({ scaleFactor: 1, buffer: draw(16) })
    tray.setImage(img)
    tray.setToolTip(
      left === null ? 'Leveling Up: log in to see your mission'
        : left === 0 ? `Leveling Up: mission complete${streak}`
          : `Leveling Up: ${left} of 5 tasks left${streak}`,
    )
  }

  // ---- Window ----

  function createWindow(show: boolean) {
    win = new BrowserWindow({
      width: 1100, height: 760, minWidth: 820, minHeight: 600, show: false,
      backgroundColor: '#0f1020', title: 'Leveling Up', icon: appIcon, autoHideMenuBar: true,
      webPreferences: {
        preload: join(__dirname, '../preload/index.js'),
        contextIsolation: true, sandbox: true, nodeIntegration: false, spellcheck: false,
      },
    })
    Menu.setApplicationMenu(null)
    win.on('ready-to-show', () => { if (show) win?.show() })
    win.on('close', (e) => {
      if (quitting) return
      e.preventDefault() // closing the window keeps the app in the tray
      win?.hide()
      if (!config.data.trayHintShown) {
        tray?.displayBalloon({ title: 'Leveling Up is still running', content: 'It waits in the tray, bottom right. Right-click the icon to quit.' })
        config.data.trayHintShown = true
        config.save()
      }
    })
    // Links open in the normal browser; the app window never leaves its own pages.
    win.webContents.setWindowOpenHandler(({ url }) => {
      if (url.startsWith('https://')) void shell.openExternal(url)
      return { action: 'deny' }
    })
    win.webContents.on('will-navigate', (e) => e.preventDefault())
    if (!app.isPackaged && process.env.ELECTRON_RENDERER_URL) void win.loadURL(process.env.ELECTRON_RENDERER_URL)
    else void win.loadFile(join(__dirname, '../renderer/index.html'))
  }

  function showWindow() {
    if (!win) createWindow(true)
    win?.show()
    if (win?.isMinimized()) win.restore()
    win?.focus()
    changed(false) // a new day may have started while hidden
  }

  app.on('second-instance', () => showWindow())
  app.on('before-quit', () => { quitting = true })
  app.on('window-all-closed', () => { /* stay in the tray */ })

  createWindow(!startHidden)
  updateTray()
  void runSync()
  setInterval(() => void runSync(), SYNC_EVERY_MS)
  setInterval(updateTray, 60 * 1000) // catches a new day and keeps the count right
  setTimeout(() => void checkUpdates(), 5000) // on start, then once a day
  setInterval(() => void checkUpdates(), CHECK_UPDATES_EVERY_MS)
  powerMonitor.on('resume', () => syncSoon(5000))
  app.on('will-quit', () => store.close())
})
