// Small building blocks used by every screen: buttons, cards, chips, page titles.
import type { ButtonHTMLAttributes, ReactNode } from 'react'
import type { XpSummary } from '@core/xp'

type Kind = 'primary' | 'outline' | 'ghost' | 'danger'

const KIND: Record<Kind, string> = {
  primary: 'bg-lantern text-ink hover:brightness-105 active:brightness-95',
  outline: 'border border-hairline text-paper hover:bg-mist/60',
  ghost: 'text-muted hover:text-paper hover:bg-mist/50',
  danger: 'border border-coral/50 text-coral hover:bg-coral/10',
}

export function Button({ kind = 'primary', className = '', ...rest }: ButtonHTMLAttributes<HTMLButtonElement> & { kind?: Kind }) {
  return (
    <button
      type="button"
      {...rest}
      className={`inline-flex items-center justify-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold transition-[filter,background-color] duration-150 disabled:cursor-not-allowed disabled:opacity-40 ${KIND[kind]} ${className}`}
    />
  )
}

export function Card({ children, className = '', tone = 'plain' }: { children: ReactNode; className?: string; tone?: 'plain' | 'glow' }) {
  const bg = tone === 'glow' ? 'bg-lantern/12 border-lantern/25' : 'bg-dusk border-hairline'
  return <div className={`rounded-3xl border p-5 ${bg} ${className}`}>{children}</div>
}

export function Chip({ selected, onClick, children }: { selected: boolean; onClick: () => void; children: ReactNode }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`rounded-full border px-3.5 py-1.5 text-sm transition-colors ${selected ? 'border-lantern bg-lantern/20 text-paper' : 'border-hairline text-muted hover:text-paper'}`}
    >
      {children}
    </button>
  )
}

export function PageTitle({ title, sub, right }: { title: string; sub?: ReactNode; right?: ReactNode }) {
  return (
    <div className="mb-6 flex items-end justify-between gap-4">
      <div>
        <h1 className="font-display text-4xl font-medium tracking-tight">{title}</h1>
        {sub && <p className="mt-1 text-sm text-muted">{sub}</p>}
      </div>
      {right}
    </div>
  )
}

/** A circle that shows a tick when done. */
export function Tick({ done, enabled, onClick, label }: { done: boolean; enabled: boolean; onClick?: () => void; label: string }) {
  return (
    <button
      type="button"
      aria-label={label}
      aria-pressed={done}
      disabled={!enabled}
      onClick={onClick}
      className={`grid size-9 shrink-0 place-items-center rounded-full border-2 transition-colors ${done ? 'border-lantern bg-lantern text-ink' : 'border-lantern/80 text-transparent'} ${enabled ? 'cursor-pointer hover:bg-lantern/20' : 'cursor-default'} ${done && enabled ? 'hover:bg-lantern' : ''}`}
    >
      {done && (
        <svg key="t" viewBox="0 0 24 24" className="animate-pop size-5" fill="none" stroke="currentColor" strokeWidth={3} strokeLinecap="round" strokeLinejoin="round">
          <path d="M5 12.5l4.5 4.5L19 7.5" />
        </svg>
      )}
    </button>
  )
}

export function SpeakerButton({ onClick, label = 'Say it' }: { onClick: () => void; label?: string }) {
  return (
    <button type="button" onClick={onClick} aria-label={label} title={label} className="grid size-8 shrink-0 place-items-center rounded-full text-muted hover:bg-mist hover:text-paper">
      <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round">
        <path d="M11 5L6 9H3v6h3l5 4V5z" />
        <path d="M15.5 8.5a5 5 0 010 7M18.5 5.5a9 9 0 010 13" />
      </svg>
    </button>
  )
}

export function Kbd({ children }: { children: ReactNode }) {
  // Takes the colour of the text around it, so it reads on dark rows and on yellow buttons alike.
  return <kbd className="rounded-md border border-current/35 px-1.5 py-0.5 font-sans text-[11px] opacity-70">{children}</kbd>
}

/** Level with its XP bar, today's XP and the streaks. Counted from the ticked tasks, so the phone shows the same. */
export function LevelCard({ xp, big = false }: { xp: XpSummary; big?: boolean }) {
  return (
    <Card>
      <div className="flex items-baseline justify-between gap-4">
        <p className={`font-display ${big ? 'text-4xl' : 'text-2xl'}`}>Level {xp.level}</p>
        <p className="text-sm text-muted">{xp.into} / {xp.next} XP to level {xp.level + 1}</p>
      </div>
      <div className="mt-3 h-2 overflow-hidden rounded-full bg-mist">
        <div className="h-full rounded-full bg-teal transition-[width] duration-500" style={{ width: `${(xp.into / xp.next) * 100}%` }} />
      </div>
      <div className="mt-4 flex flex-wrap items-center gap-x-6 gap-y-2 text-sm">
        <span>+{xp.todayXp} XP today</span>
        <span className="flex items-center gap-1.5" title="Days in a row with a complete mission">
          <svg viewBox="0 0 24 24" className="size-4 text-lantern" fill="currentColor"><path d="M12 2c1 3.5 5 5.8 5 10.5A5 5 0 0 1 7 12.6c0-1.9 1-3.4 2.2-4.4-.1 1.6.6 2.8 1.8 3.3C10.6 8 11.5 4.7 12 2z" /></svg>
          {xp.current === 1 ? '1-day streak' : `${xp.current}-day streak`}
        </span>
        <span className="text-muted">Best streak: {xp.best}</span>
        {big && <span className="text-muted">Total: {xp.total} XP</span>}
      </div>
    </Card>
  )
}
