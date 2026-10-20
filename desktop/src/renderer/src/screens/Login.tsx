// Log in (or create an account) with the same email and password as on the phone. Then both show the same data.
import { type FormEvent, useEffect, useState } from 'react'
import { Button } from '../ui'

export function Login() {
  const [server, setServer] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [create, setCreate] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    void window.lu.lastServerUrl().then(setServer)
  }, [])

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    const r = await window.lu.login(server, email.trim(), password, create)
    setBusy(false)
    if (!r.ok) setError(r.error) // on success the app switches to the mission by itself
  }

  const field = 'w-full rounded-xl border border-hairline bg-night px-4 py-3 text-paper outline-none placeholder:text-muted/60 focus:border-lantern'

  return (
    <div className="grid h-full place-items-center px-6">
      <form onSubmit={submit} className="animate-rise w-full max-w-sm">
        <div className="mx-auto mb-5 grid size-14 place-items-center rounded-full bg-lantern text-ink">
          <svg viewBox="0 0 24 24" className="size-7" fill="none" stroke="currentColor" strokeWidth={3} strokeLinecap="round" strokeLinejoin="round">
            <path d="M12 19V5M6 11l6-6 6 6" />
          </svg>
        </div>
        <h1 className="text-center font-display text-4xl">Leveling Up</h1>
        <p className="mb-8 mt-2 text-center text-sm text-muted">
          {create ? 'Create your account.' : 'Log in with the account from your phone.'}
        </p>
        <div className="flex flex-col gap-3">
          <label className="text-xs text-muted">
            Server address
            <input className={`${field} mt-1`} value={server} onChange={(e) => setServer(e.target.value)} spellCheck={false} />
          </label>
          <label className="text-xs text-muted">
            Email
            <input className={`${field} mt-1`} type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} autoFocus />
          </label>
          <label className="text-xs text-muted">
            Password
            <input className={`${field} mt-1`} type="password" autoComplete={create ? 'new-password' : 'current-password'} value={password} onChange={(e) => setPassword(e.target.value)} />
          </label>
          {error && <p className="text-sm text-coral" role="alert">{error}</p>}
          {busy && <p className="text-xs text-muted">The free server sleeps when nobody uses it. Waking up can take up to a minute.</p>}
          <Button type="submit" disabled={busy || !email || password.length < 1} className="mt-2 w-full py-3">
            {busy ? 'One moment…' : create ? 'Create account' : 'Log in'}
          </Button>
          <button type="button" className="text-sm text-muted hover:text-paper" onClick={() => { setCreate(!create); setError(null) }}>
            {create ? 'I have an account. Log in.' : 'New here? Create an account'}
          </button>
        </div>
      </form>
    </div>
  )
}
