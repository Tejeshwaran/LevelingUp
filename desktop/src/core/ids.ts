// Fixed ids (UUID v5) so phone and PC create the same record offline. Same names as server/src/mission/mission.ts.
import { v5 as uuidv5 } from 'uuid'
import { MISSION } from './config'
import type { TaskKind } from './types'

const ns = MISSION.id_namespace

export const missionDayId = (userId: string, date: string) => uuidv5(`${userId}/${date}/day`, ns)
export const taskId = (userId: string, date: string, kind: TaskKind) => uuidv5(`${userId}/${date}/${kind}`, ns)
export const xpEventId = (userId: string, date: string, reason: string) => uuidv5(`${userId}/${date}/xp:${reason}`, ns)
export const vocabId = (userId: string, german: string) => uuidv5(`${userId}/word:${normalizeGerman(german)}`, ns)

/** "  Der   Feierabend " and "der Feierabend" are the same word. */
export function normalizeGerman(s: string): string {
  return s.normalize('NFC').trim().replace(/\s+/g, ' ').toLowerCase()
}
