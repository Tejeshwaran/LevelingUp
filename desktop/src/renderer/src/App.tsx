// The app frame: the login screen when logged out; otherwise a side menu, the sync status, and the current screen.
import { useEffect, useState } from 'react'
import type { Scenario } from '@core/content'
import type { SyncStatus } from '../../preload/api'
import { ago } from './lib/format'
import { useLu } from './lib/useLu'
import { Login } from './screens/Login'
import { Mission } from './screens/Mission'
import { Player } from './screens/Player'
import { Practice } from './screens/Practice'
import { Progress } from './screens/Progress'
import { Review } from './screens/Review'
import { Settings } from './screens/Settings'
import { Words } from './screens/Words'
import { AppUpdateBanner } from './screens/UpdateBanners'

export type Route =
  | { name: 'mission' }
  | { name: 'practice' }
  | { name: 'words' }
  | { name: 'progress' }
  | { name: 'settings' }
  | { name: 'player'; scenario: Scenario }
  | { name: 'review' }

export type Go = (r: Route) => void

const NAV: { name: Route['name']; label: string; icon: string }[] = [
  { name: 'mission', label: 'Mission', icon: 'M5 12.5l4.5 4.5L19 7.5' },
  { name: 'practice', label: 'Practice', icon: 'M4 6h12a3 3 0 013 3v5a3 3 0 01-3 3h-5l-4 3v-3H4a1 1 0 01-1-1V7a1 1 0 011-1z' },
  { name: 'words', label: 'Words', icon: 'M7 4h10a2 2 0 012 2v12a2 2 0 01-2 2H7a2 2 0 01-2-2V6a2 2 0 012-2zM9 9h6M9 13h4' },
  { name: 'progress', label: 'Progress', icon: 'M4 19V10M10 19V5M16 19v-6M22 19H2' },
  { name: 'settings', label: 'Settings', icon: 'M12 15a3 3 0 100-6 3 3 0 000 6zM19.4 15a1.6 1.6 0 00.3 1.8l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.6 1.6 0 00-1.8-.3 1.6 1.6 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.6 1.6 0 00-1-1.5 1.6 1.6 0 00-1.8.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.6 1.6 0 00.3-1.8 1.6 1.6 0 00-1.5-1H3a2 2 0 110-4h.1a1.6 1.6 0 001.5-1 1.6 1.6 0 00-.3-1.8l-.1-.1a2 2 0 112.8-2.8l.1.1a1.6 1.6 0 001.8.3H9a1.6 1.6 0 001-1.5V3a2 2 0 114 0v.1a1.6 1.6 0 001 1.5 1.6 1.6 0 001.8-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.6 1.6 0 00-.3 1.8V9a1.6 1.6 0 001.5 1H21a2 2 0 110 4h-.1a1.6 1.6 0 00-1.5 1z' },
]

export function App() {
  const { data: session } = useLu(() => window.lu.session())
  if (session === undefined) return null
  return session ? <Shell key={session.userId} /> : <Login />
}

function Shell() {
  const [route, setRoute] = useState<Route>({ name: 'mission' })
  const active = route.name === 'player' ? 'practice' : route.name === 'review' ? 'words' : route.name
  return (
    <div className="flex h-full">
      <aside className="flex w-56 shrink-0 flex-col border-r border-hairline bg-dusk/60 px-3 py-5">
        <div className="mb-8 flex items-center gap-2.5 px-3">
          <div className="grid size-8 place-items-center rounded-full bg-lantern text-ink">
            <svg viewBox="0 0 24 24" className="size-4" fill="none" stroke="currentColor" strokeWidth={3} strokeLinecap="round" strokeLinejoin="round">
              <path d="M12 19V5M6 11l6-6 6 6" />
            </svg>
          </div>
          <span className="font-display text-lg">Leveling Up</span>
        </div>
        <nav className="flex flex-col gap-1">
          {NAV.map((n) => (
            <button
              key={n.name}
              type="button"
              onClick={() => setRoute({ name: n.name } as Route)}
              className={`flex items-center gap-3 rounded-xl px-3 py-2.5 text-left text-sm transition-colors ${active === n.name ? 'bg-mist text-paper' : 'text-muted hover:bg-mist/50 hover:text-paper'}`}
            >
              <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round">
                <path d={n.icon} />
              </svg>
              {n.label}
            </button>
          ))}
        </nav>
        <div className="mt-auto px-3">
          <SyncLine />
        </div>
      </aside>
      <main className="flex-1 overflow-y-auto">
        <div className="mx-auto max-w-3xl px-8 py-8">
          <AppUpdateBanner />
          <Screen route={route} go={setRoute} />
        </div>
      </main>
    </div>
  )
}

function Screen({ route, go }: { route: Route; go: Go }) {
  switch (route.name) {
    case 'mission': return <Mission go={go} />
    case 'practice': return <Practice go={go} />
    case 'player': return <Player key={route.scenario.id} scenario={route.scenario} go={go} />
    case 'words': return <Words go={go} />
    case 'review': return <Review go={go} />
    case 'progress': return <Progress />
    case 'settings': return <Settings />
  }
}

/** "Synced 2 min ago", "Syncing…", or why it didn't work. */
function SyncLine() {
  const [s, setS] = useState<SyncStatus>()
  const [, tick] = useState(0)
  useEffect(() => {
    void window.lu.syncStatus().then(setS)
    const off = window.lu.onSync(setS)
    const id = window.setInterval(() => tick((n) => n + 1), 30_000) // keeps "x min ago" fresh
    return () => {
      off()
      window.clearInterval(id)
    }
  }, [])
  if (!s) return null
  const dot = s.state === 'syncing' ? 'bg-lantern animate-pulse' : s.state === 'ok' || s.state === 'idle' ? 'bg-teal' : 'bg-coral'
  const text =
    s.state === 'syncing' ? 'Syncing…'
      : s.state === 'offline' ? 'Offline. Changes wait.'
        : s.state === 'failed' ? 'Sync failed'
          : `Synced ${ago(s.lastSyncAt)}`
  return (
    <button type="button" onClick={() => void window.lu.syncNow()} title="Sync now" className="flex w-full items-center gap-2 text-left text-xs text-muted hover:text-paper">
      <span className={`size-2 shrink-0 rounded-full ${dot}`} />
      <span>
        {text}
        {s.unsynced > 0 && s.state !== 'syncing' && <span className="block text-muted/70">{s.unsynced} change{s.unsynced === 1 ? '' : 's'} to send</span>}
      </span>
    </button>
  )
}
