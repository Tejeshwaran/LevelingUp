// A tiny PNG maker for the tray icon: a circle with the number of tasks left (or a tick). No image library needed.
import { deflateSync } from 'node:zlib'

const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1
  return c >>> 0
})

function crc32(buf: Buffer): number {
  let c = 0xffffffff
  for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8)
  return (c ^ 0xffffffff) >>> 0
}

function chunk(type: string, data: Buffer): Buffer {
  const len = Buffer.alloc(4)
  len.writeUInt32BE(data.length)
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data])
  const crc = Buffer.alloc(4)
  crc.writeUInt32BE(crc32(body))
  return Buffer.concat([len, body, crc])
}

/** RGBA pixels (size × size × 4) → PNG file bytes. */
export function encodePng(size: number, rgba: Uint8Array): Buffer {
  const header = Buffer.alloc(13)
  header.writeUInt32BE(size, 0)
  header.writeUInt32BE(size, 4)
  header[8] = 8 // bits per channel
  header[9] = 6 // RGBA
  const raw = Buffer.alloc(size * (size * 4 + 1))
  for (let y = 0; y < size; y++) {
    raw[y * (size * 4 + 1)] = 0 // no filter
    Buffer.from(rgba.buffer, rgba.byteOffset + y * size * 4, size * 4).copy(raw, y * (size * 4 + 1) + 1)
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ])
}

// 3 × 5 pixel digits, one string per row.
const DIGITS: Record<string, string[]> = {
  '0': ['111', '101', '101', '101', '111'],
  '1': ['010', '110', '010', '010', '111'],
  '2': ['111', '001', '111', '100', '111'],
  '3': ['111', '001', '011', '001', '111'],
  '4': ['101', '101', '111', '001', '001'],
  '5': ['111', '100', '111', '001', '111'],
  '6': ['111', '100', '111', '101', '111'],
  '7': ['111', '001', '010', '010', '010'],
  '8': ['111', '101', '111', '101', '111'],
  '9': ['111', '101', '111', '001', '111'],
}

type Rgb = [number, number, number]

/** A filled circle (smooth edge) with a digit or a tick in the middle. */
export function badge(size: number, fill: Rgb, ink: Rgb, mark: string | 'tick'): Buffer {
  const px = new Uint8Array(size * size * 4)
  const r = size / 2
  const set = (x: number, y: number, c: Rgb, a: number) => {
    if (x < 0 || y < 0 || x >= size || y >= size) return
    const i = (y * size + x) * 4
    px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = Math.round(a * 255)
  }
  // Circle: 4 × 4 samples per pixel for a smooth edge.
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      let hit = 0
      for (let sy = 0; sy < 4; sy++) for (let sx = 0; sx < 4; sx++) {
        const dx = x + (sx + 0.5) / 4 - r
        const dy = y + (sy + 0.5) / 4 - r
        if (dx * dx + dy * dy <= r * r) hit++
      }
      if (hit) set(x, y, fill, hit / 16)
    }
  }
  if (mark === 'tick') {
    // Two thick strokes: down-right, then up-right.
    const s = size / 16
    const pts: [number, number][] = []
    for (let t = 0; t <= 1; t += 0.02) pts.push([4 * s + t * 3 * s, 8 * s + t * 3 * s])
    for (let t = 0; t <= 1; t += 0.02) pts.push([7 * s + t * 5 * s, 11 * s - t * 6 * s])
    const w = Math.max(1, s * 1.1)
    for (const [cx, cy] of pts) {
      for (let y = Math.floor(cy - w); y <= cy + w; y++) for (let x = Math.floor(cx - w); x <= cx + w; x++) {
        if ((x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= w * w) set(x, y, ink, 1)
      }
    }
  } else {
    const rows = DIGITS[mark] ?? DIGITS['0']
    const scale = Math.floor(size / 8)
    const ox = Math.round((size - 3 * scale) / 2)
    const oy = Math.round((size - 5 * scale) / 2)
    rows.forEach((row, ry) => [...row].forEach((bit, rx) => {
      if (bit !== '1') return
      for (let y = 0; y < scale; y++) for (let x = 0; x < scale; x++) set(ox + rx * scale + x, oy + ry * scale + y, ink, 1)
    }))
  }
  return encodePng(size, px)
}
