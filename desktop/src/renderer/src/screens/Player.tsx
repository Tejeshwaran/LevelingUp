// The scenario player: the dialogue so far (partner lines read aloud), three answers to pick from, feedback, and the result.
// Keys: 1, 2, 3 pick an answer. Enter goes on.
import { useEffect, useRef, useState } from 'react'
import type { Scenario, Turn } from '@core/content'
import { type Answer, finished, isCorrect, nextUserTurn, options, partnerLinesBetween, score } from '@core/player'
import type { FinishResult } from '../../../preload/api'
import type { Go } from '../App'
import { speak, stopSpeaking, useGermanVoice } from '../lib/speech'
import { useKeys } from '../lib/useLu'
import { Button, Card, Kbd, SpeakerButton } from '../ui'

type Phase = 'ask' | 'feedback' | 'done'

export function Player({ scenario, go }: { scenario: Scenario; go: Go }) {
  // The scenario is taken once when the run starts, so a new pack can't change it half-way.
  const [s] = useState<Scenario | undefined>(scenario)
  const [index, setIndex] = useState(() => (s ? nextUserTurn(s, 0) : 0))
  const [phase, setPhase] = useState<Phase>('ask')
  const [answers, setAnswers] = useState<Record<number, Answer>>({})
  const [result, setResult] = useState<FinishResult | null>(null)
  const [confirmClose, setConfirmClose] = useState(false)
  const run = useRef<Promise<string> | null>(null)
  const finishing = useRef(false)
  const bottom = useRef<HTMLDivElement>(null)
  const voice = useGermanVoice()

  const sayLines = (from: number) => {
    if (!s) return
    partnerLinesBetween(s, from).forEach((i, n) => s.turns[i].de && speak(s.turns[i].de!, { queue: n > 0 }))
  }

  useEffect(() => {
    if (!s) return
    if (!run.current) {
      // Once per run (React's test mode mounts screens twice).
      run.current = window.lu.startScenario(s.id)
      if (finished(s, index)) void finish({})
    }
    sayLines(0)
    return stopSpeaking
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  useEffect(() => {
    bottom.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [index, phase])

  async function finish(all: Record<number, Answer>) {
    if (!s || finishing.current) return
    finishing.current = true
    setPhase('done')
    const runId = await run.current!
    setResult(await window.lu.finishScenario(runId, s.id, score(all)))
  }

  function choose(option: string) {
    if (!s || phase !== 'ask') return
    const turn = s.turns[index]
    setAnswers({ ...answers, [index]: { chosen: option, correct: isCorrect(turn, option) } })
    setPhase('feedback')
    if (turn.correct) speak(turn.correct) // hear the right line once more
  }

  function next() {
    if (!s || phase !== 'feedback') return
    sayLines(index + 1)
    const n = nextUserTurn(s, index + 1)
    setIndex(n)
    setPhase('ask')
    if (finished(s, n)) void finish(answers)
  }

  const opts = s && phase === 'ask' && !finished(s, index) ? options(s.id, index, s.turns[index]) : []
  useKeys(
    {
      '1': () => opts[0] && choose(opts[0]),
      '2': () => opts[1] && choose(opts[1]),
      '3': () => opts[2] && choose(opts[2]),
      Enter: () => (phase === 'feedback' ? next() : phase === 'done' && result ? go({ name: 'practice' }) : undefined),
    },
    [phase, index, opts.join('|'), result],
  )

  if (!s) return <p className="text-muted">This scenario could not be loaded.</p>

  const shown = phase === 'ask' ? index : Math.min(index + 1, s.turns.length)
  const close = () => (phase === 'done' ? go({ name: 'practice' }) : setConfirmClose(true))

  return (
    <div className="animate-rise">
      <div className="mb-4 flex items-start gap-3">
        <button type="button" onClick={close} aria-label="Close" className="mt-1 grid size-9 place-items-center rounded-full text-muted hover:bg-mist hover:text-paper">
          <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={2.2} strokeLinecap="round"><path d="M6 6l12 12M18 6L6 18" /></svg>
        </button>
        <div>
          <h1 className="font-display text-3xl">{s.title}</h1>
          <p className="text-sm text-muted">{s.partner.name} · {s.partner.role} · {s.level}</p>
        </div>
      </div>
      <div className="mb-5 h-1.5 overflow-hidden rounded-full bg-mist">
        <div className="h-full bg-lantern transition-[width] duration-500" style={{ width: `${(shown / s.turns.length) * 100}%` }} />
      </div>

      <p className="mb-4 text-sm text-muted">Goal: {s.goal_en}</p>
      {!voice && (
        <p className="mb-4 text-sm text-coral">
          No German voice on this PC, so lines are shown but not read aloud. Settings in this app shows how to add one.
        </p>
      )}

      <div className="flex flex-col gap-3">
        {s.turns.slice(0, shown).map((t, i) =>
          t.type === 'partner' ? <PartnerLine key={i} turn={t} /> : <UserLine key={i} turn={t} answer={answers[i]} />,
        )}
      </div>

      <div className="mt-6">
        {phase === 'ask' && opts.length > 0 && (
          <div className="flex flex-col gap-2.5">
            <p className="text-sm text-muted">Your turn. Pick what you would say:</p>
            {opts.map((o, n) => (
              <button
                key={o}
                type="button"
                onClick={() => choose(o)}
                className="flex items-center gap-3 rounded-2xl border border-hairline bg-dusk px-5 py-3.5 text-left transition-colors hover:border-lantern/60 hover:bg-mist/60"
              >
                <Kbd>{n + 1}</Kbd>
                <span>{o}</span>
              </button>
            ))}
          </div>
        )}
        {phase === 'feedback' && <Feedback turn={s.turns[index]} answer={answers[index]} onNext={next} />}
        {phase === 'done' && <Done result={result} onClose={() => go({ name: 'practice' })} />}
      </div>
      <div ref={bottom} className="h-6" />

      {confirmClose && (
        <div className="fixed inset-0 z-10 grid place-items-center bg-night/70 px-6" role="dialog" aria-modal="true">
          <Card className="w-full max-w-sm">
            <p className="font-display text-2xl">Stop this scenario?</p>
            <p className="mt-2 text-sm text-muted">Your answers so far are not kept. German practice ticks only when you finish one.</p>
            <div className="mt-5 flex justify-end gap-2">
              <Button kind="ghost" onClick={() => setConfirmClose(false)}>Keep going</Button>
              <Button kind="danger" onClick={() => go({ name: 'practice' })}>Stop</Button>
            </div>
          </Card>
        </div>
      )}
    </div>
  )
}

function PartnerLine({ turn }: { turn: Turn }) {
  const [english, setEnglish] = useState(false)
  return (
    <div className="animate-rise max-w-[85%] self-start rounded-3xl rounded-tl-md bg-mist px-5 py-3.5">
      <div className="flex items-start gap-2">
        <p className="flex-1 text-[17px] leading-relaxed">{turn.de}</p>
        <SpeakerButton onClick={() => turn.de && speak(turn.de)} label="Say it again" />
      </div>
      {english ? (
        <p className="mt-1 text-sm text-muted">{turn.en}</p>
      ) : (
        <button type="button" className="mt-1 text-xs text-muted underline-offset-2 hover:text-paper hover:underline" onClick={() => setEnglish(true)}>
          Show English
        </button>
      )}
    </div>
  )
}

function UserLine({ turn, answer }: { turn: Turn; answer?: Answer }) {
  const ok = answer?.correct
  return (
    <div className="animate-rise max-w-[85%] self-end rounded-3xl rounded-tr-md border border-lantern/30 bg-lantern/12 px-5 py-3.5">
      <p className="text-[17px] leading-relaxed">{turn.correct}</p>
      {answer && <p className={`mt-1 text-xs ${ok ? 'text-teal' : 'text-coral'}`}>{ok ? '✓ Your answer' : '✗ You picked another line'}</p>}
    </div>
  )
}

function Feedback({ turn, answer, onNext }: { turn: Turn; answer?: Answer; onNext: () => void }) {
  const ok = answer?.correct
  return (
    <Card className="animate-rise">
      <p className={`font-display text-2xl ${ok ? 'text-teal' : 'text-coral'}`}>{ok ? 'Richtig!' : 'Not quite.'}</p>
      {!ok && answer && <p className="mt-2 text-sm text-muted line-through">{answer.chosen}</p>}
      <p className="mt-2">{turn.correct}</p>
      {turn.note_en && <p className="mt-2 text-sm text-muted">{turn.note_en}</p>}
      <Button className="mt-4" onClick={onNext}>Weiter <Kbd>Enter</Kbd></Button>
    </Card>
  )
}

function Done({ result, onClose }: { result: FinishResult | null; onClose: () => void }) {
  return (
    <Card className="animate-rise">
      <p className="font-display text-3xl text-lantern">Geschafft!</p>
      {!result ? (
        <p className="mt-2 text-muted">Saving…</p>
      ) : (
        <>
          <p className="mt-2">{result.correct} of {result.total} right the first time.</p>
          <p className="mt-1 text-teal">German practice is ticked for today.</p>
          {result.newWords.length > 0 && (
            <>
              <p className="mt-4 text-sm text-muted">New words in your deck (review tomorrow):</p>
              <div className="mt-2 flex flex-wrap gap-2">
                {result.newWords.map((w) => <span key={w} className="rounded-full border border-hairline px-3 py-1 text-sm">{w}</span>)}
              </div>
            </>
          )}
        </>
      )}
      <Button className="mt-5" onClick={onClose} disabled={!result}>Done</Button>
    </Card>
  )
}
