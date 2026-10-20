// Small text helpers for dates and times on screen.
import { daysBetween } from '@core/dates'

const at = (date: string) => new Date(`${date}T12:00:00`)

/** "Monday, 19 October" */
export const longDate = (date: string) => at(date).toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' })

/** "Mon" */
export const weekday = (date: string) => at(date).toLocaleDateString('en-GB', { weekday: 'short' })

/** "due today", "tomorrow", "in 3 days", "Tue 3 Nov" */
export function dueLabel(due: string, today: string): string {
  const days = daysBetween(today, due)
  if (days <= 0) return 'due today'
  if (days === 1) return 'tomorrow'
  if (days < 7) return `in ${days} days`
  return at(due).toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' })
}

/** "just now", "5 min ago", "2 h ago", "19 Oct, 07:12" */
export function ago(ms: number | null): string {
  if (!ms) return 'never'
  const mins = Math.round((Date.now() - ms) / 60000)
  if (mins < 1) return 'just now'
  if (mins < 60) return `${mins} min ago`
  if (mins < 24 * 60) return `${Math.round(mins / 60)} h ago`
  return new Date(ms).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })
}
