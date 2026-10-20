// Types for Electron's built-in node:sqlite (the Node 20 type package doesn't have them yet). Only what the app uses.
declare module 'node:sqlite' {
  interface StatementSync {
    all(...params: (string | number | null)[]): unknown[]
    get(...params: (string | number | null)[]): unknown
    run(...params: (string | number | null)[]): { changes: number | bigint; lastInsertRowid: number | bigint }
  }
  export class DatabaseSync {
    constructor(path: string)
    exec(sql: string): void
    prepare(sql: string): StatementSync
    close(): void
  }
}
