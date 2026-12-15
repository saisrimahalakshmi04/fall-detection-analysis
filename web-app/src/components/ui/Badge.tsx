import type { ReactNode } from 'react'
import { cn } from '../../utils'

export type BadgeVariant = 'safe' | 'warning' | 'emergency' | 'info' | 'teal' | 'neutral'

export interface BadgeProps {
  variant?: BadgeVariant
  dot?: boolean
  pulse?: boolean
  className?: string
  children: ReactNode
}

const VARIANT_CLASSES: Record<BadgeVariant, string> = {
  safe: 'bg-[#DCFCE7] text-[#15803D] ring-1 ring-[#BBF7D0]',
  warning: 'bg-[#FEF3C7] text-[#B45309] ring-1 ring-[#FDE68A]',
  emergency: 'bg-[#FEE2E2] text-[#DC2626] ring-1 ring-[#FECACA]',
  info: 'bg-[#EBF3FE] text-[#2563EB] ring-1 ring-[#D6E4F0]',
  teal: 'bg-[#CCFBF1] text-[#0F766E] ring-1 ring-[#99F6E4]',
  neutral: 'bg-slate-100 text-[#475569] ring-1 ring-slate-200',
}

const DOT_CLASSES: Record<BadgeVariant, string> = {
  safe: 'bg-[#15803D]',
  warning: 'bg-[#B45309]',
  emergency: 'bg-[#DC2626]',
  info: 'bg-[#2563EB]',
  teal: 'bg-[#0D9488]',
  neutral: 'bg-[#64748B]',
}

export function Badge({
  variant = 'neutral',
  dot = false,
  pulse = false,
  className,
  children,
}: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap',
        VARIANT_CLASSES[variant],
        className,
      )}
    >
      {dot && (
        <span className="relative flex h-2 w-2">
          {pulse && (
            <span
              className={cn(
                'absolute inline-flex h-full w-full animate-ping rounded-full opacity-75',
                DOT_CLASSES[variant],
              )}
            />
          )}
          <span className={cn('relative inline-flex h-2 w-2 rounded-full', DOT_CLASSES[variant])} />
        </span>
      )}
      {children}
    </span>
  )
}

