// Word review: a flashcard (German → English and example), then "Missed it" or "Knew it". Each answer is saved at once.
// Keys: Space shows the meaning. 1 or ← = Missed it. 2 or → = Knew it.
import { useEffect, useRef, useState } from 'react'
import type { Vocab } from '@core/types'
import type { Go } from '../App'
import { speak, stopSpeaking } from '../lib/speech'
import { useKeys } from '../lib/useLu'
import { Button, Card, Kbd, SpeakerButton } from '../ui'

export function Review({ go }: { go: Go }) {
  const [date, setDate] = useState<string>()
  const [words, setWords] = useState<Vocab[]>()
  const [index, setIndex] = useState(0)
  const [flipped, setFlipped] = useState(false)
  const [known, setKnown] = useState(0)
  const [moreDue, setMoreDue] = useState<number | null>(null)
  // Answers are saved one after another; the session ends only after the last one is saved.
  const saving = useRef<Promise<unknown>>(Promise.resolve())

  async function start() {
    const d = date ?? (await window.lu.today())
    setDate(d)
    setWords(await window.lu.reviewSession(d)) // the list is fixed for this session
    setIndex(0)
    setKnown(0)
    setFlipped(false)
    setMoreDue(null)
  }

  useEffect(() => {
    void start()
    return stopSpeaking
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const word = words?.[index]
  const done = moreDue !== null

  function answer(knew: boolean) {
    if (!word || !flipped || !date || !words) return // flip first, so a double click can't skip a word
    const last = index + 1 >= words.length
    setIndex(index + 1)
    setFlipped(false)
    if (knew) setKnown((k) => k + 1)
    saving.current = saving.current.then(() => window.lu.answerWord(word.id, knew, date))
    if (last) saving.current = saving.current.then(async () => setMoreDue(await window.lu.finishReview(date)))
  }

  useKeys(
    {
      ' ': () => setFlipped(true),
      '1': () => answer(false),
      ArrowLeft: () => answer(false),
      '2': () => answer(true),
      ArrowRight: () => answer(true),
      Enter: () => (done ? go({ name: 'words' }) : setFlipped(true)),
    },
    [word?.id, flipped, done, date],
  )

  if (!words) return null

  return (
    <div className="animate-rise">
      <div className="mb-4 flex items-center gap-3">
        <button type="button" onClick={() => go({ name: 'words' })} aria-label="Close" className="grid size-9 place-items-center rounded-full text-muted hover:bg-mist hover:text-paper">
          <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={2.2} strokeLinecap="round"><path d="M6 6l12 12M18 6L6 18" /></svg>
        </button>
        <div>
          <h1 className="font-display text-3xl">Word review</h1>
          {words.length > 0 && !done && <p className="text-sm text-muted">{Math.min(index + 1, words.length)} of {words.length}</p>}
        </div>
      </div>
      {words.length > 0 && (
        <div className="mb-6 h-1.5 overflow-hidden rounded-full bg-mist">
          <div className="h-full bg-lantern transition-[width] duration-500" style={{ width: `${(index / words.length) * 100}%` }} />
        </div>
      )}

      {words.length === 0 ? (
        <Card className="text-center">
          <p className="font-display text-2xl">Nothing to review right now.</p>
          <p className="mx-auto mt-2 max-w-md text-muted">New words come from finished Unterwegs scenarios. Each word comes back after 1, 3, 7 and then every 14 days.</p>
          <Button className="mt-5" onClick={() => go({ name: 'words' })}>Back</Button>
        </Card>
      ) : done ? (
        <Card className="animate-rise">
          <p className="font-display text-3xl text-lantern">Fertig!</p>
          <p className="mt-2">You knew {known} of {words.length} words.</p>
          <p className="mt-1 text-teal">Word review is ticked for today.</p>
          <p className="mt-2 text-sm text-muted">Words you knew come back later. Words you missed come back tomorrow.</p>
          {moreDue! > 0 && <p className="mt-4">{moreDue} more words are due. You can do them now or later.</p>}
          <div className="mt-5 flex gap-2">
            <Button onClick={() => go({ name: 'words' })}>Done</Button>
            {moreDue! > 0 && <Button kind="outline" onClick={() => void start()}>Review more</Button>}
          </div>
        </Card>
      ) : word ? (
        <>
          {/* A div, not a button: it holds the speaker buttons. Space and Enter flip it too (see the keys above). */}
          <div
            role="button"
            aria-label={flipped ? undefined : 'Show the meaning'}
            onClick={() => setFlipped(true)}
            className={`flex min-h-80 w-full flex-col items-center justify-center gap-4 rounded-3xl border border-hairline bg-dusk px-8 py-10 text-center ${flipped ? '' : 'cursor-pointer hover:bg-mist/40'}`}
          >
            <div className="flex items-center gap-2">
              <span className="font-display text-4xl">{word.german}</span>
              <span onClick={(e) => e.stopPropagation()}><SpeakerButton onClick={() => speak(word.german)} /></span>
            </div>
            {!flipped ? (
              <span className="text-muted">Do you know what it means?</span>
            ) : (
              <>
                <span className="h-px w-2/3 bg-hairline" />
                <span className="animate-rise font-display text-3xl text-lantern">{word.english}</span>
                {word.example && (
                  <span className="flex items-center gap-1 italic">
                    {word.example}
                    <span onClick={(e) => e.stopPropagation()}><SpeakerButton onClick={() => speak(word.example)} label="Say the example" /></span>
                  </span>
                )}
              </>
            )}
          </div>
          <div className="mt-5">
            {!flipped ? (
              <Button className="w-full py-3" onClick={() => setFlipped(true)}>Show the meaning <Kbd>Space</Kbd></Button>
            ) : (
              <div className="grid grid-cols-2 gap-3">
                <Button kind="outline" className="py-3" onClick={() => answer(false)}>Missed it <Kbd>1</Kbd></Button>
                <Button className="py-3" onClick={() => answer(true)}>Knew it <Kbd>2</Kbd></Button>
              </div>
            )}
          </div>
        </>
      ) : (
        <p className="text-muted">Saving…</p>
      )}
    </div>
  )
}
