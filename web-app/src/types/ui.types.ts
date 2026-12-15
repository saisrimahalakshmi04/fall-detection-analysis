export type ToastVariant = 'success' | 'error' | 'warning' | 'info'

export interface ToastItem {
  id: string
  title: string
  description?: string
  variant: ToastVariant
  durationMs?: number
}

export interface CreateToastOptions {
  title: string
  description?: string
  variant?: ToastVariant
  durationMs?: number
}

