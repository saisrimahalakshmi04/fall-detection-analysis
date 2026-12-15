import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import type { CreateToastOptions, ToastItem } from '../types/ui.types'
import { ToastContext } from './toastContextInstance'
import type { ToastContextValue } from './toastContextInstance'

const DEFAULT_DURATION_MS = 4500

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([])
  const timersRef = useRef<Map<string, number>>(new Map())

  const dismissToast = useCallback((id: string) => {
    const timerId = timersRef.current.get(id)
    if (timerId !== undefined) {
      window.clearTimeout(timerId)
      timersRef.current.delete(id)
    }
    setToasts((prev) => prev.filter((item) => item.id !== id))
  }, [])

  const showToast = useCallback(
    (options: CreateToastOptions): string => {
      const id = `toast_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`
      const durationMs = options.durationMs ?? DEFAULT_DURATION_MS
      const toast: ToastItem = {
        id,
        title: options.title,
        description: options.description,
        variant: options.variant ?? 'info',
        durationMs,
      }

      setToasts((prev) => [toast, ...prev].slice(0, 5))

      if (durationMs > 0) {
        const timerId = window.setTimeout(() => {
          dismissToast(id)
        }, durationMs)
        timersRef.current.set(id, timerId)
      }

      return id
    },
    [dismissToast],
  )

  const clearToasts = useCallback(() => {
    timersRef.current.forEach((timerId) => window.clearTimeout(timerId))
    timersRef.current.clear()
    setToasts([])
  }, [])

  useEffect(() => {
    const map = timersRef.current
    return () => {
      map.forEach((timerId) => window.clearTimeout(timerId))
      map.clear()
    }
  }, [])

  const value = useMemo<ToastContextValue>(
    () => ({
      toasts,
      showToast,
      dismissToast,
      clearToasts,
    }),
    [toasts, showToast, dismissToast, clearToasts],
  )

  return <ToastContext.Provider value={value}>{children}</ToastContext.Provider>
}

