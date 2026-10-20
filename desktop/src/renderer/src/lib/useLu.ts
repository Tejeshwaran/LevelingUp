// Loads data from the app and loads it again when something changes (a click here, a sync, or coming back to the window).
import { useCallback, useEffect, useRef, useState } from 'react'

export function useLu<T>(load: () => Promise<T>, deps: unknown[] = []): { data: T | undefined; reload: () => void } {
  const [data, setData] = useState<T>()
  const loadRef = useRef(load)
  loadRef.current = load
  const seq = useRef(0)

  const reload = useCallback(() => {
    const n = ++seq.current
    void loadRef.current().then((d) => {
      if (n === seq.current) setData(d) // ignore answers that arrive after a newer request
    })
  }, [])

  useEffect(() => {
    reload()
    const off = window.lu.onChanged(reload)
    window.addEventListener('focus', reload)
    return () => {
      off()
      window.removeEventListener('focus', reload)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)

  return { data, reload }
}

/** Calls fn when the key is pressed (ignored while typing in a text field). */
export function useKeys(map: Record<string, () => void>, deps: unknown[]) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const el = e.target as HTMLElement
      if (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || e.ctrlKey || e.altKey || e.metaKey) return
      const fn = map[e.key]
      if (fn) {
        e.preventDefault()
        fn()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)
}
