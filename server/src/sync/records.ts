// What each synced record looks like on the wire (JSON), and conversion to and from database rows.
// Devices may push to-dos and vocabulary. Conversations and messages are written only by the server.
import { z } from 'zod'
import type { ConversationsTable, MessagesTable, TodoItemsTable, VocabularyItemsTable } from '../db/schema.js'

const Day = z.string().regex(/^\d{4}-\d{2}-\d{2}$/)

export const TodoRecord = z.object({
  id: z.uuid(),
  date: Day,
  kind: z.enum(['water', 'german', 'vocab', 'custom']),
  title: z.string().min(1).max(500),
  done: z.boolean(),
  done_at: z.number().int().nullable(),
  sort_order: z.number().int(),
  updated_at: z.number().int().positive(),
  deleted: z.boolean(),
})
export type TodoRecord = z.infer<typeof TodoRecord>

export const VocabRecord = z.object({
  id: z.uuid(),
  german: z.string().min(1).max(200),
  english: z.string().min(1).max(300),
  example: z.string().max(500),
  stage: z.number().int().min(0).max(10),
  due_date: Day,
  last_reviewed_at: z.number().int().nullable(),
  source_conversation_id: z.uuid().nullable(),
  created_at: z.number().int().positive(),
  updated_at: z.number().int().positive(),
  deleted: z.boolean(),
})
export type VocabRecord = z.infer<typeof VocabRecord>

const bool = (n: number) => n === 1
const int = (b: boolean) => (b ? 1 : 0)

export const todoToRow = (r: TodoRecord, userId: string, seq: number): TodoItemsTable => ({
  ...r, user_id: userId, done: int(r.done), deleted: int(r.deleted), server_seq: seq,
})
export const rowToTodo = ({ user_id: _u, ...row }: TodoItemsTable) => ({ ...row, done: bool(row.done), deleted: bool(row.deleted) })

export const vocabToRow = (r: VocabRecord, userId: string, seq: number): VocabularyItemsTable => ({
  ...r, user_id: userId, deleted: int(r.deleted), server_seq: seq,
})
export const rowToVocab = ({ user_id: _u, ...row }: VocabularyItemsTable) => ({ ...row, deleted: bool(row.deleted) })

export const rowToConversation = ({ user_id: _u, api_history: _h, ...row }: ConversationsTable) => ({
  ...row,
  ended: bool(row.ended),
  deleted: bool(row.deleted),
  summary: row.summary ? (JSON.parse(row.summary) as { new_words: string[]; mistakes: string[] }) : null,
})

export const rowToMessage = ({ user_id: _u, ...row }: MessagesTable) => ({
  ...row,
  deleted: bool(row.deleted),
  corrections: JSON.parse(row.corrections) as { wrong: string; right: string; why: string }[],
  new_words: JSON.parse(row.new_words) as string[],
})
