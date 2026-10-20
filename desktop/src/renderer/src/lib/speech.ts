// German text-to-speech with the voices installed in Windows (ported from the old Unterwegs app). Works offline.
import { useEffect, useState } from 'react'

let cached: SpeechSynthesisVoice | null | undefined

function rank(v: SpeechSynthesisVoice): number {
  const n = v.name.toLowerCase()
  let score = 0
  if (v.lang.toLowerCase() === 'de-de') score += 4
  if (n.includes('natural') || n.includes('online')) score += 8
  if (n.includes('katja') || n.includes('amala') || n.includes('seraphina')) score += 2
  if (n.includes('hedda')) score += 1
  return score
}

function pickVoice(): SpeechSynthesisVoice | null {
  if (cached !== undefined) return cached
  if (!('speechSynthesis' in window)) return (cached = null)
  const voices = window.speechSynthesis.getVoices().filter((v) => v.lang.toLowerCase().startsWith('de'))
  if (voices.length === 0) return null // voices may not be loaded yet; try again next call
  voices.sort((a, b) => rank(b) - rank(a))
  return (cached = voices[0])
}

if ('speechSynthesis' in window) {
  window.speechSynthesis.addEventListener?.('voiceschanged', () => {
    cached = undefined
  })
}

/** The German voice's name once one is found, or null. Voices load a moment after start. */
export function useGermanVoice(): string | null {
  const [name, setName] = useState(() => pickVoice()?.name ?? null)
  useEffect(() => {
    const check = () => setName(pickVoice()?.name ?? null)
    check()
    const id = window.setTimeout(check, 600)
    window.speechSynthesis?.addEventListener?.('voiceschanged', check)
    return () => {
      window.clearTimeout(id)
      window.speechSynthesis?.removeEventListener?.('voiceschanged', check)
    }
  }, [])
  return name
}

/** Says a German line. queue = wait for the line before it; otherwise stop what is playing first. */
export function speak(text: string, opts: { queue?: boolean } = {}): void {
  const voice = pickVoice()
  if (!voice) return
  const synth = window.speechSynthesis
  if (!opts.queue) synth.cancel()
  const u = new SpeechSynthesisUtterance(text)
  u.voice = voice
  u.lang = voice.lang
  u.rate = 0.95
  synth.speak(u)
}

export function stopSpeaking(): void {
  if ('speechSynthesis' in window) window.speechSynthesis.cancel()
}
