import { AlertCircle, AlertTriangle, CheckCircle2, Info, X } from 'lucide-react'
import { useToast } from '../../hooks'
import type { ToastVariant } from '../../types'
import { cn } from '../../utils'

const TOAST_STYLES: Record<ToastVariant, { container: string; iconColor: string; Icon: typeof Info }> = {
  success: {
    container: 'border-[#BBF7D0] border-l-4 border-l-[#15803D] bg-white text-[#1E293B]',
    iconColor: 'text-[#15803D]',
    Icon: CheckCircle2,
  },
  error: {
    container: 'border-[#FECACA] border-l-4 border-l-[#DC2626] bg-white text-[#1E293B]',
    iconColor: 'text-[#DC2626]',
    Icon: AlertCircle,
  },
  warning: {
    container: 'border-[#FDE68A] border-l-4 border-l-[#D97706] bg-white text-[#1E293B]',
    iconColor: 'text-[#B45309]',
    Icon: AlertTriangle,
  },
  info: {
    container: 'border-[#D6E4F0] border-l-4 border-l-[#2563EB] bg-white text-[#1E293B]',
    iconColor: 'text-[#2563EB]',
    Icon: Info,
  },
}

export function ToastViewport() {
  const { toasts, dismissToast } = useToast()

  if (toasts.length === 0) return null

  return (
    <div
      aria-live="polite"
      className="pointer-events-none fixed right-4 bottom-20 z-[60] flex w-full max-w-sm flex-col gap-2.5 sm:bottom-5"
    >
      {toasts.map((toast) => {
        const style = TOAST_STYLES[toast.variant]
        const Icon = style.Icon
        return (
          <div
            key={toast.id}
            role="status"
            className={cn(
              'animate-sf-toast-in pointer-events-auto flex items-start gap-3 rounded-2xl border p-4 shadow-(--shadow-sf-elevated)',
              style.container,
            )}
          >
            <Icon className={cn('mt-0.5 h-5 w-5 shrink-0', style.iconColor)} />
            <div className="min-w-0 flex-1">
              <div className="text-sm font-semibold text-[#1E293B]">{toast.title}</div>
              {toast.description && (
                <div className="mt-0.5 text-xs leading-relaxed text-[#64748B]">
                  {toast.description}
                </div>
              )}
            </div>
            <button
              type="button"
              onClick={() => dismissToast(toast.id)}
              className="cursor-pointer rounded-md p-1 text-[#94A3B8] transition-colors hover:bg-[#F8FBFF] hover:text-[#1E293B]"
              aria-label="Dismiss notification"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        )
      })}
    </div>
  )
}

