// Splits the agent's text into the German reply and the English correction lines (after "###").
export interface Correction {
  /** Empty when the line is a general note, such as "Perfect!". */
  wrong: string
  right: string
  why: string
}

const LINE = /^"(.+?)"\s*(?:→|->)\s*"(.+?)"\s*:?\s*(.*)$/

export function parseReply(text: string): { reply: string; corrections: Correction[] } {
  const at = text.indexOf('\n###')
  const split = at >= 0 ? at : text.startsWith('###') ? 0 : -1
  if (split < 0) return { reply: text.trim(), corrections: [] }
  const reply = text.slice(0, split).trim()
  const corrections = text
    .slice(split)
    .replace(/^\n?###/, '')
    .split('\n')
    .map((l) => l.trim().replace(/^[-*•]\s*/, ''))
    .filter((l) => l.length > 0)
    .slice(0, 5)
    .map((l): Correction => {
      const m = LINE.exec(l)
      return m ? { wrong: m[1], right: m[2], why: m[3].trim() } : { wrong: '', right: '', why: l }
    })
  return { reply, corrections }
}
