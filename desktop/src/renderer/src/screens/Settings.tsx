// Settings: your account, sync, start with Windows, the German voice, and log out.
// Wake time, alarm and unlock time are phone settings (the PC has no lock).
import { type ReactNode, useEffect, useState } from 'react'
import type { SyncStatus } from '../../../preload/api'
import { ago } from '../lib/format'
import { speak, useGermanVoice } from '../lib/speech'
import { useLu } from '../lib/useLu'
import { Button, Card, PageTitle } from '../ui'

export function Settings() {
  const { data: session } = useLu(() => window.lu.session())
  const { data: info, reload: reloadInfo } = useLu(() => window.lu.appInfo())
  const { data: pack } = useLu(() => window.lu.content())
  const { data: updates } = useLu(() => window.lu.updates())
  const [checking, setChecking] = useState(false)
  const [sync, setSync] = useState<SyncStatus>()
  const [confirmLogout, setConfirmLogout] = useState(false)
  const voice = useGermanVoice()

  useEffect(() => {
    void window.lu.syncStatus().then(setSync)
    return window.lu.onSync(setSync)
  }, [])

  if (!session || !info) return null

  return (
    <div className="animate-rise">
      <PageTitle title="Settings" />

      <Section title="Account">
        <Row label="Email" value={session.email} />
        <Row label="Server" value={session.serverUrl} />
      </Section>

      <Section title="Sync">
        <p className="text-sm text-muted">
          Your data is saved on this PC first. It goes to the server every few minutes, after each change, and when you click below.
        </p>
        {sync && (
          <>
            <Row label="Last sync" value={sync.state === 'syncing' ? 'Syncing…' : ago(sync.lastSyncAt)} />
            <Row label="Changes waiting" value={String(sync.unsynced)} />
            {sync.error && <p className="text-sm text-coral">{sync.error}</p>}
          </>
        )}
        <Button kind="outline" className="self-start" onClick={() => void window.lu.syncNow()} disabled={sync?.state === 'syncing'}>Sync now</Button>
      </Section>

      <Section title="Start with Windows">
        <label className={`flex items-center gap-3 ${info.canOpenAtLogin ? 'cursor-pointer' : 'opacity-50'}`}>
          <input
            type="checkbox"
            className="size-5 accent-[var(--color-lantern)]"
            checked={info.openAtLogin}
            disabled={!info.canOpenAtLogin}
            onChange={async (e) => { await window.lu.setOpenAtLogin(e.target.checked); reloadInfo() }}
          />
          <span>Open Leveling Up in the tray when Windows starts</span>
        </label>
        {!info.canOpenAtLogin && <p className="text-sm text-muted">Works only in the installed app.</p>}
      </Section>

      <Section title="German voice">
        {voice ? (
          <>
            <Row label="Voice" value={voice} />
            <Button kind="outline" className="self-start" onClick={() => speak('Guten Morgen! Heute schaffst du alles.')}>Play a test sentence</Button>
          </>
        ) : (
          <p className="text-sm text-muted">
            No German voice found. To add one: Windows Settings → Time &amp; language → Speech → Manage voices → Add voices → Deutsch (Deutschland). Then restart this app.
          </p>
        )}
      </Section>

      <Section title="Updates">
        <Row label="App version" value={info.version} />
        {pack && <Row label="Scenarios" value={`${pack.scenarios.length} (${pack.version === 0 ? 'built in' : `pack v${pack.version}`})`} />}
        <Row label="Last check" value={updates?.checkedAt ? ago(updates.checkedAt) : 'not yet'} />
        <p className="text-sm text-muted">The app checks on start and once a day. A banner shows when something new is ready. Nothing installs by itself.</p>
        <Button kind="outline" className="self-start" disabled={checking} onClick={async () => { setChecking(true); await window.lu.checkUpdates(); setChecking(false) }}>
          {checking ? 'Checking…' : 'Check for updates'}
        </Button>
      </Section>

      <Section title="About">
        <p className="text-sm text-muted">Closing the window keeps the app in the tray. The tray icon shows how many tasks are left. Right-click it to quit.</p>
      </Section>

      <div className="mt-8">
        {!confirmLogout ? (
          <Button kind="danger" onClick={() => setConfirmLogout(true)}>Log out</Button>
        ) : (
          <Card>
            <p className="font-display text-xl">Log out of this PC?</p>
            <p className="mt-1 text-sm text-muted">
              The app sends your changes to the server first, then clears this PC.
              {sync && sync.unsynced > 0 && sync.state !== 'ok' && ` ${sync.unsynced} changes are not on the server yet. If the server can't be reached, they are lost.`}
            </p>
            <div className="mt-4 flex gap-2">
              <Button kind="ghost" onClick={() => setConfirmLogout(false)}>Cancel</Button>
              <Button kind="danger" onClick={() => void window.lu.logout()}>Log out</Button>
            </div>
          </Card>
        )}
      </div>
    </div>
  )
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="mb-4">
      <Card className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold">{title}</h2>
        {children}
      </Card>
    </section>
  )
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between gap-4 text-sm">
      <span className="text-muted">{label}</span>
      <span className="truncate">{value}</span>
    </div>
  )
}
