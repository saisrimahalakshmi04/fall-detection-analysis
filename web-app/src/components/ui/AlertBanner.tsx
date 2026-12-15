import { AlertCircle, CheckCircle2, Info, ShieldAlert, X } from 'lucide-react'
import type { ReactNode } from 'react'
import { cn } from '../../utils'

export type AlertBannerVariant = 'error' | 'warning' | 'success' | 'info'

export interface AlertBannerProps {
  variant?: AlertBannerVariant
  title?: string
  message: ReactNode
  onDismiss?: () => void
  className?: string
}

const VARIANT_STYLES: Record<
  AlertBannerVariant,
  { container: string; iconColor: string; titleColor: string }
> = {
  error: {
    container: 'border-[#FECACA] bg-[#FEF2F2] text-[#991B1B]',
    iconColor: 'text-[#DC2626]',
    titleColor: 'text-[#7F1D1D]',
  },
  warning: {
    container: 'border-[#FDE68A] bg-[#FFFBEB] text-[#92400E]',
    iconColor: 'text-[#D97706]',
    titleColor: 'text-[#78350F]',
  },
  success: {
    container: 'border-[#BBF7D0] bg-[#F0FDF4] text-[#166534]',
    iconColor: 'text-[#16A34A]',
    titleColor: 'text-[#14532D]',
  },
  info: {
    container: 'border-[#BFDBFE] bg-[#EFF6FF] text-[#1E40AF]',
    iconColor: 'text-[#2563EB]',
    titleColor: 'text-[#1E3A8A]',
  },
}

const VARIANT_ICON = {
  error: ShieldAlert,
  warning: AlertCircle,
  success: CheckCircle2,
  info: Info,
}

export function AlertBanner({
  variant = 'info',
  title,
  message,
  onDismiss,
  className,
}: AlertBannerProps) {
  const styles = VARIANT_STYLES[variant]
  const Icon = VARIANT_ICON[variant]

  return (
    <div
      role={variant === 'error' ? 'alert' : 'status'}
      className={cn(
        'flex items-start gap-2.5 rounded-xl border px-3.5 py-3 text-xs leading-relaxed',
        styles.container,
        className,
      )}
    >
      <Icon className={cn('mt-0.5 h-4 w-4 shrink-0', styles.iconColor)} aria-hidden="true" />
      <div className="min-w-0 flex-1">
        {title && <div className={cn('font-semibold', styles.titleColor)}>{title}</div>}
        <div>{message}</div>
      </div>
      {onDismiss && (
        <button
          type="button"
          onClick={onDismiss}
          className="cursor-pointer rounded-md p-0.5 opacity-70 transition-opacity hover:opacity-100"
          aria-label="Dismiss notification"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      )}
    </div>
  )
}

