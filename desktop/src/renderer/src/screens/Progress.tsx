// Progress: level, XP and streaks, the last 7 mornings, emergency exits this week, scenarios done, and your word deck.
import { weekday } from '../lib/format'
import { useLu } from '../lib/useLu'
import { Card, LevelCard, PageTitle } from '../ui'

export function Progress() {
  const { data: p } = useLu(() => window.lu.progress())
  if (!p) return null
  const completeDays = p.week.filter((d) => d.complete).length

  return (
    <div className="animate-rise">
      <PageTitle title="Progress" sub="10 XP per task, +50 for a complete mission. Same numbers as on your phone." />

      <div className="mb-4">
        <LevelCard xp={p.xp} big />
      </div>

      <Card className="mb-4">
        <p className="text-sm text-muted">The last 7 mornings</p>
        <p className="mt-1 font-display text-3xl">{completeDays} of 7 missions complete</p>
        <div className="mt-5 grid grid-cols-7 gap-2">
          {p.week.map((d) => (
            <div key={d.date} className="flex flex-col items-center gap-2">
              <div
                title={d.complete ? 'Mission complete' : `${d.done} of 5 tasks`}
                className={`grid size-11 place-items-center rounded-full border-2 text-sm ${d.complete ? 'border-lantern bg-lantern text-ink' : d.done > 0 ? 'border-lantern/50 text-muted' : 'border-mist text-muted/60'}`}
              >
                {d.complete ? (
                  <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={3} strokeLinecap="round" strokeLinejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
                ) : (
                  `${d.done}/5`
                )}
              </div>
              <span className="text-xs text-muted">{weekday(d.date)}</span>
            </div>
          ))}
        </div>
      </Card>

      <div className="grid grid-cols-2 gap-4">
        <Stat label="Emergency exits this week" value={p.exitsThisWeek} note={p.exitsThisWeek === 0 ? 'None. Good.' : 'Used on the phone to end the lock early.'} />
        <Stat label="Unterwegs scenarios done" value={`${p.scenariosDone} of ${p.scenariosTotal}`} />
        <Stat label="Words in your deck" value={p.words} />
        <Stat label="Word reviews this week" value={p.reviewsThisWeek} note="One line per card you answered." />
      </div>
    </div>
  )
}

function Stat({ label, value, note }: { label: string; value: string | number; note?: string }) {
  return (
    <Card>
      <p className="text-sm text-muted">{label}</p>
      <p className="mt-1 font-display text-4xl">{value}</p>
      {note && <p className="mt-1 text-xs text-muted">{note}</p>}
    </Card>
  )
}
