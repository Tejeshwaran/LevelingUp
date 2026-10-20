// Which scenarios the app uses: a downloaded pack saved on this PC, or else the pack built into the app.
// A saved pack is dropped when the app itself was updated with other built-in scenarios (they may be newer);
// the next update check then offers the server's newest pack again if it differs.
import { existsSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { BUILTIN_PACK, type ContentPack, isScenario } from '@core/content'

interface SavedPack extends ContentPack {
  /** The built-in fingerprint when this pack was saved. */
  builtin_sha256: string
}

export class ContentStore {
  current: ContentPack

  constructor(private file: string, private builtin: ContentPack = BUILTIN_PACK) {
    this.current = this.load() ?? builtin
  }

  private load(): ContentPack | null {
    try {
      if (!existsSync(this.file)) return null
      const saved = JSON.parse(readFileSync(this.file, 'utf8')) as SavedPack
      if (saved.builtin_sha256 !== this.builtin.sha256) return null // the app was updated: use its built-in pack
      if (!Array.isArray(saved.scenarios) || !saved.scenarios.every(isScenario) || !Array.isArray(saved.topics)) return null
      return { version: saved.version, sha256: saved.sha256, scenarios: saved.scenarios, topics: saved.topics }
    } catch {
      return null // a broken file: fall back to the built-in pack
    }
  }

  save(pack: ContentPack) {
    if (pack.sha256 === this.builtin.sha256) {
      // Same content as built in: nothing to keep.
      rmSync(this.file, { force: true })
    } else {
      const saved: SavedPack = { ...pack, builtin_sha256: this.builtin.sha256 }
      writeFileSync(`${this.file}.tmp`, JSON.stringify(saved))
      renameSync(`${this.file}.tmp`, this.file)
    }
    this.current = pack
  }
}
