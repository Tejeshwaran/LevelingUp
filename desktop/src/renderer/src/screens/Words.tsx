// Words: how many words are due today, how many sit at each step (1, 3, 7, 14 days), and the whole deck.
import { INTERVALS, intervalDays, isDue, SESSION_MAX } from '@core/srs'
import type { Go } from '../App'
import { dueLabel } from '../lib/format'
import { useLu } from '../lib/useLu'
import { Button, Card, PageTitle } from '../ui'

export function Words({ go }: { go: Go }) {
  const { data: words } = useLu(() => window.lu.deck())
  const { data: today } = useLu(() => window.lu.today())
  if (!words || !today) return null

  const due = words.filter((w) => isDue(w, today)).length
  const next = words.find((w) => w.due_date > today)?.due_date
  const steps = [...new Set(INTERVALS)].map((days) => ({ days, count: words.filter((w) => intervalDays(w.stage) === days).length }))

  return (
    <div className="animate-rise">
      <PageTitle title="Words" sub={`${words.length} words in your deck`} />

      <Card tone="glow" className="mb-8">
        {due > 0 ? (
          <>
            <p className="font-display text-3xl">{due} words due today</p>
            {due > SESSION_MAX && <p className="mt-1 text-muted">One review has up to {SESSION_MAX} words. One review is enough for the mission.</p>}
            <Button className="mt-4" onClick={() => go({ name: 'review' })}>Start review</Button>
          </>
        ) : words.length === 0 ? (
          <>
            <p className="font-display text-3xl">Your deck is empty</p>
            <p className="mt-1 text-muted">Finish an Unterwegs scenario. Its words come here, and you review them the next day.</p>
          </>
        ) : (
          <>
            <p className="font-display text-3xl">Nothing due today</p>
            {next && <p className="mt-1 text-muted">Next review: {dueLabel(next, today)}</p>}
          </>
        )}
      </Card>

      {words.length > 0 && (
        <>
          <h2 className="text-lg font-semibold">How well you know them</h2>
          <p className="mb-3 text-sm text-muted">Knew it: the word moves one step right. Missed it: back to the start.</p>
          <div className="mb-8 grid grid-cols-4 gap-2.5">
            {steps.map((s) => (
              <div key={s.days} className="rounded-2xl border border-hairline py-3 text-center">
                <p className="font-display text-3xl">{s.count}</p>
                <p className="text-sm text-muted">{s.days === 1 ? '1 day' : `${s.days} days`}</p>
              </div>
            ))}
          </div>

          <h2 className="mb-3 text-lg font-semibold">All words</h2>
          <div className="flex flex-col gap-2">
            {words.map((w) => (
              <div key={w.id} className="flex items-center gap-4 rounded-2xl border border-hairline bg-dusk px-5 py-3">
                <div className="min-w-0 flex-1">
                  <p>{w.german}</p>
                  <p className="text-sm text-muted">{w.english}</p>
                </div>
                <span className={`text-sm ${isDue(w, today) ? 'text-lantern' : 'text-muted'}`}>{dueLabel(w.due_date, today)}</span>
              </div>
            ))}
          </div>
        </>
      )}
    </div>
  )
}
