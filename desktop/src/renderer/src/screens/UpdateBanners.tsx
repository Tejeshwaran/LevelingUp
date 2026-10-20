// The two update banners. Nothing installs or changes by itself: you click to download.
//   App: "Leveling Up 0.2.0 is ready" with what's new, Download (opens your browser) and Later.
//   Content: "New scenarios available" on the Practice screen, with Download (the new pack is used right away;
//   a scenario you are in keeps its own copy).
import { useState } from 'react'
import { useLu } from '../lib/useLu'
import { Button } from '../ui'

export function AppUpdateBanner() {
  const { data: u } = useLu(() => window.lu.updates())
  const app = u?.app
  if (!app || (!app.required && u?.dismissedAppVersion === app.version)) return null
  return (
    <div className={`animate-rise mb-6 rounded-3xl border px-5 py-4 ${app.required ? 'border-coral/50 bg-coral/10' : 'border-teal/40 bg-teal/10'}`} role="status">
      <p className="font-semibold">
        {app.required ? `Please update: this version is too old. Leveling Up ${app.version} is ready.` : `Leveling Up ${app.version} is ready.`}
      </p>
      {app.changelog && <p className="mt-1 whitespace-pre-line text-sm text-muted">{app.changelog}</p>}
      <p className="mt-1 text-xs text-muted">Download opens your browser. Then run the new installer. Your data stays.</p>
      <div className="mt-3 flex gap-2">
        <Button onClick={() => void window.lu.openAppDownload()}>Download</Button>
        {!app.required && <Button kind="ghost" onClick={() => void window.lu.dismissAppUpdate()}>Later</Button>}
      </div>
    </div>
  )
}

export function ContentUpdateBanner() {
  const { data: u } = useLu(() => window.lu.updates())
  const [busy, setBusy] = useState(false)
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null)

  async function download() {
    setBusy(true)
    const r = await window.lu.downloadContent()
    setBusy(false)
    setMsg(r.ok ? { ok: true, text: `Updated: ${r.count} scenarios (pack v${r.version}).` } : { ok: false, text: r.error })
  }

  if (msg) return <p className={`mb-5 text-sm ${msg.ok ? 'text-teal' : 'text-coral'}`} role="status">{msg.text}</p>
  const c = u?.content
  if (!c) return null
  return (
    <div className="animate-rise mb-5 flex items-center gap-4 rounded-3xl border border-lantern/40 bg-lantern/10 px-5 py-4" role="status">
      <div className="flex-1">
        <p className="font-semibold">New scenarios available</p>
        <p className="text-sm text-muted">Pack v{c.version} with {c.count} scenarios. Your progress stays.</p>
      </div>
      <Button onClick={() => void download()} disabled={busy}>{busy ? 'Downloading…' : 'Download'}</Button>
    </div>
  )
}
