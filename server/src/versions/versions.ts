// App versions ("x.y.z"): compare them, and decide if an update is offered or required.
// The phone and the PC use the same rules; shared/test-vectors/versions.json keeps them equal.

const parts = (v: string) => v.split('.').map((p) => Number.parseInt(p, 10) || 0)

/** -1 when a is older, 0 when equal, 1 when a is newer. A missing part counts as 0 ("1.2" = "1.2.0"). */
export function compareVersions(a: string, b: string): number {
  const x = parts(a)
  const y = parts(b)
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] ?? 0) - (y[i] ?? 0)
    if (d !== 0) return d > 0 ? 1 : -1
  }
  return 0
}

/** Offered when the server has a newer version. Required when this app is older than min_version. */
export function updateState(current: string, latest: string, min: string) {
  return { available: compareVersions(latest, current) > 0, required: compareVersions(current, min) < 0 }
}

export const VERSION_PATTERN = /^\d+\.\d+\.\d+$/
