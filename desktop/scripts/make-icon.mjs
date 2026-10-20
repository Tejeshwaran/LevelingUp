// Draws the app icon (build/icon.png, 256 × 256): an amber circle with an upward arrow on the dusk background.
// Run with "npm run icon". The installer turns this PNG into the Windows .ico file.
import { mkdirSync, writeFileSync } from 'node:fs'
import { deflateSync } from 'node:zlib'

const SIZE = 256
const px = new Float32Array(SIZE * SIZE * 4) // RGBA, 0..1

const DUSK = [0x1c / 255, 0x1a / 255, 0x2e / 255]
const LANTERN = [0xf4 / 255, 0xb8 / 255, 0x60 / 255]
const INK = [0x1e / 255, 0x1b / 255, 0x2e / 255]

/** Paints colour c over pixel (x, y) with coverage a. */
function paint(x, y, c, a) {
  const i = (y * SIZE + x) * 4
  const under = px[i + 3]
  const out = a + under * (1 - a)
  if (out === 0) return
  for (let k = 0; k < 3; k++) px[i + k] = (c[k] * a + px[i + k] * under * (1 - a)) / out
  px[i + 3] = out
}

/** Fills a shape given as "is this point inside?", with 4 × 4 samples per pixel for smooth edges. */
function fill(inside, c) {
  for (let y = 0; y < SIZE; y++) for (let x = 0; x < SIZE; x++) {
    let hit = 0
    for (let sy = 0; sy < 4; sy++) for (let sx = 0; sx < 4; sx++) if (inside(x + (sx + 0.5) / 4, y + (sy + 0.5) / 4)) hit++
    if (hit) paint(x, y, c, hit / 16)
  }
}

const roundedSquare = (x, y) => {
  const r = 56, m = 8, lo = m + r, hi = SIZE - m - r
  const cx = Math.min(Math.max(x, lo), hi), cy = Math.min(Math.max(y, lo), hi)
  return x >= m && y >= m && x <= SIZE - m && y <= SIZE - m && (x - cx) ** 2 + (y - cy) ** 2 <= r * r
}
const circle = (x, y) => (x - 128) ** 2 + (y - 128) ** 2 <= 84 * 84

// Distance from point p to segment a-b.
const seg = (px_, py, ax, ay, bx, by) => {
  const dx = bx - ax, dy = by - ay
  const t = Math.max(0, Math.min(1, ((px_ - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
  return Math.hypot(px_ - (ax + t * dx), py - (ay + t * dy))
}
const arrow = (x, y) => seg(x, y, 128, 176, 128, 84) <= 13 || seg(x, y, 88, 124, 128, 84) <= 13 || seg(x, y, 168, 124, 128, 84) <= 13

fill(roundedSquare, DUSK)
fill(circle, LANTERN)
fill(arrow, INK)

// Encode as PNG.
const CRC = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0 })
const crc32 = (buf) => { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0 }
const chunk = (type, data) => {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length)
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data])
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(body))
  return Buffer.concat([len, body, crc])
}
const header = Buffer.alloc(13)
header.writeUInt32BE(SIZE, 0); header.writeUInt32BE(SIZE, 4); header[8] = 8; header[9] = 6
const raw = Buffer.alloc(SIZE * (SIZE * 4 + 1))
for (let y = 0; y < SIZE; y++) for (let x = 0; x < SIZE; x++) for (let k = 0; k < 4; k++) {
  raw[y * (SIZE * 4 + 1) + 1 + x * 4 + k] = Math.round(px[(y * SIZE + x) * 4 + k] * 255)
}
const png = Buffer.concat([
  Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
  chunk('IHDR', header), chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0)),
])
mkdirSync(new URL('../build/', import.meta.url), { recursive: true })
writeFileSync(new URL('../build/icon.png', import.meta.url), png)
console.log('Wrote build/icon.png')
