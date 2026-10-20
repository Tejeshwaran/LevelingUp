// Unterwegs list: "Suggested for you", a B2/C1 filter, and every scenario grouped by topic. Finished ones get a tick.
import { useMemo, useState } from 'react'
import { type Scenario, topicsFor } from '@core/content'
import { suggest } from '@core/player'
import type { Go } from '../App'
import { useLu } from '../lib/useLu'
import { Button, Card, Chip, PageTitle } from '../ui'
import { ContentUpdateBanner } from './UpdateBanners'

export function Practice({ go }: { go: Go }) {
  const { data: finishedList } = useLu(() => window.lu.finishedScenarios())
  const { data: today } = useLu(() => window.lu.today())
  const { data: pack } = useLu(() => window.lu.content())
  const [level, setLevel] = useState<'B2' | 'C1' | null>(null)
  const finished = useMemo(() => new Set(finishedList ?? []), [finishedList])
  if (!finishedList || !today || !pack) return null

  const all = pack.scenarios
  const shown = all.filter((s) => level === null || s.level === level)
  const tip = suggest(all, finished, level, today)
  const open = (s: Scenario) => go({ name: 'player', scenario: s })

  return (
    <div className="animate-rise">
      <PageTitle title="Unterwegs" sub={`${all.filter((s) => finished.has(s.id)).length} of ${all.length} scenarios done${pack.version > 0 ? ` · pack v${pack.version}` : ''}`} />
      <ContentUpdateBanner />

      <div className="mb-5 flex gap-2">
        {([null, 'B2', 'C1'] as const).map((l) => (
          <Chip key={l ?? 'all'} selected={level === l} onClick={() => setLevel(l)}>{l ?? 'All'}</Chip>
        ))}
      </div>

      {tip && (
        <Card tone="glow" className="mb-8">
          <p className="text-xs font-semibold uppercase tracking-wider text-lantern">Suggested for you</p>
          <p className="mt-2 font-display text-2xl">{tip.title}</p>
          <p className="mt-1 text-muted">{tip.goal_en}</p>
          <Button className="mt-4" onClick={() => open(tip)}>Start ({tip.level})</Button>
        </Card>
      )}

      {topicsFor(pack).map((topic) => {
        const list = shown.filter((s) => s.topic === topic.id)
        if (!list.length) return null
        return (
          <section key={topic.id} className="mb-6">
            <h2 className="text-lg font-semibold">{topic.de}</h2>
            <p className="mb-2 text-sm text-muted">{topic.en}</p>
            <div className="flex flex-col gap-2">
              {list.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => open(s)}
                  className="flex items-center gap-4 rounded-2xl border border-hairline bg-dusk px-5 py-3.5 text-left transition-colors hover:bg-mist/70"
                >
                  <div className="min-w-0 flex-1">
                    <p>{s.title}</p>
                    <p className="text-sm text-muted">
                      {s.level} · {s.partner.role}{s.status === 'draft' ? ' · draft' : ''}
                    </p>
                  </div>
                  {finished.has(s.id) && (
                    <span className="grid size-7 place-items-center rounded-full bg-teal text-ink" title="Done">
                      <svg viewBox="0 0 24 24" className="size-4" fill="none" stroke="currentColor" strokeWidth={3} strokeLinecap="round" strokeLinejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
                    </span>
                  )}
                </button>
              ))}
            </div>
          </section>
        )
      })}
    </div>
  )
}
