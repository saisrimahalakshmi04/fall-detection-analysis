import { createContext } from 'react'
import type { CreateToastOptions, ToastItem } from '../types/ui.types'

export interface ToastContextValue {
  toasts: ToastItem[]
  showToast: (options: CreateToastOptions) => string
  dismissToast: (id: string) => void
  clearToasts: () => void
}

export const ToastContext = createContext<ToastContextValue | null>(null)

