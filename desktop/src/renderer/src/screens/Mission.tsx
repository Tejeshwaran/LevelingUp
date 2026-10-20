// Today's morning mission: the same 5 tasks as on the phone, plus your own. The PC can tick tasks 2 to 5; the QR scan needs the phone.
import { type FormEvent, type ReactNode, useState } from 'react'
import { MISSION } from '@core/config'
import type { Task } from '@core/types'
import type { Go } from '../App'
import { longDate } from '../lib/format'
import { useLu } from '../lib/useLu'
import { Button, Card, Chip, LevelCard, PageTitle, Tick } from '../ui'

export function Mission({ go }: { go: Go }) {
  const { data: m } = useLu(() => window.lu.mission())
  const [title, setTitle] = useState('')
  if (!m) return null

  const required = m.tasks.filter((t) => t.required)
  const done = required.filter((t) => t.done).length
  const complete = m.missing.length === 0

  function add(e: FormEvent) {
    e.preventDefault()
    if (!title.trim() || !m) return
    void window.lu.addTask(m.date, title)
    setTitle('')
  }

  return (
    <div className="animate-rise">
      <PageTitle title="Morning mission" sub={longDate(m.date)} />

      <Card className="mb-5">
        <div className="flex items-baseline justify-between">
          <p className="font-display text-3xl">{complete ? 'Mission complete' : `${done} of ${required.length} done`}</p>
        </div>
        <div className="mt-4 flex gap-1.5">
          {required.map((t) => (
            <div key={t.id} className={`h-2 flex-1 rounded-full transition-colors duration-300 ${t.done ? 'bg-lantern' : 'bg-mist'}`} />
          ))}
        </div>
        <p className="mt-4 text-sm text-muted">
          {complete
            ? 'Well done. Your phone unlocks once its earliest unlock time has passed.'
            : 'Your phone unlocks when all 5 tasks are done and its earliest unlock time has passed. There is no lock on this PC.'}
        </p>
      </Card>

      <div className="mb-5">
        <LevelCard xp={m.xp} />
      </div>

      <div className="flex flex-col gap-2.5">
        {m.tasks.map((t) => (
          <TaskRow key={t.id} task={t} productiveKind={m.day?.productive_kind ?? null} dueWords={m.dueWords} go={go} />
        ))}
      </div>

      <form onSubmit={add} className="mt-5 flex gap-2">
        <input
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          maxLength={500}
          placeholder="Add your own task (optional)"
          className="flex-1 rounded-full border border-hairline bg-night px-5 py-3 outline-none placeholder:text-muted/60 focus:border-lantern"
        />
        <Button type="submit" kind="outline" disabled={!title.trim()}>Add</Button>
      </form>
    </div>
  )
}

function TaskRow({ task: t, productiveKind, dueWords, go }: { task: Task; productiveKind: string | null; dueWords: number; go: Go }) {
  const toggle = () => void window.lu.toggleTask(t.id)
  let hint: ReactNode = null
  let extra: ReactNode = null
  let clickable = false

  switch (t.kind) {
    case 'qr':
      hint = 'Ticks when you scan your wake-up QR code with the phone'
      break
    case 'water':
      clickable = true
      break
    case 'german':
      hint = 'Ticks when you finish one Unterwegs scenario'
      if (!t.done) extra = <Button onClick={() => go({ name: 'practice' })}>Practice now</Button>
      break
    case 'vocab':
      hint = dueWords > 0 ? `Ticks when you finish one word review (${dueWords} words due)` : 'No words due today, so it ticks by itself'
      if (dueWords > 0) extra = <Button onClick={() => go({ name: 'review' })}>Review now</Button>
      break
    case 'productive':
      clickable = productiveKind !== null
      hint = productiveKind === null ? 'Pick one first:' : 'Click when it is done'
      extra = (
        <div className="flex flex-wrap gap-2">
          {MISSION.productive_kinds.map((k) => (
            <Chip key={k.kind} selected={productiveKind === k.kind} onClick={() => void window.lu.chooseProductive(t.date, k.kind)}>
              {k.title}
            </Chip>
          ))}
        </div>
      )
      break
    case 'custom':
      clickable = true
      hint = "Optional: doesn't block the unlock"
      break
  }

  return (
    <div className={`rounded-3xl border border-hairline px-5 py-4 transition-colors ${t.done ? 'bg-dusk/50' : 'bg-dusk'}`}>
      <div className="flex items-center gap-4">
        <Tick done={t.done} enabled={clickable} onClick={toggle} label={t.done ? `Untick: ${t.title}` : `Tick: ${t.title}`} />
        <div className={`min-w-0 flex-1 ${clickable ? 'cursor-pointer' : ''}`} onClick={clickable ? toggle : undefined}>
          <p className={`text-lg leading-snug ${t.done ? 'text-muted line-through decoration-muted/60' : ''}`}>{t.title}</p>
          {hint && !t.done && <p className="mt-0.5 text-sm text-muted">{hint}</p>}
        </div>
        {t.kind === 'custom' && (
          <button type="button" aria-label={`Delete: ${t.title}`} title="Delete" onClick={() => void window.lu.deleteTask(t.id)} className="grid size-8 place-items-center rounded-full text-muted hover:bg-mist hover:text-coral">
            <svg viewBox="0 0 24 24" className="size-4" fill="none" stroke="currentColor" strokeWidth={2.2} strokeLinecap="round"><path d="M6 6l12 12M18 6L6 18" /></svg>
          </button>
        )}
      </div>
      {extra && !(t.done && t.kind !== 'productive') && <div className="mt-3 pl-13">{extra}</div>}
    </div>
  )
}
