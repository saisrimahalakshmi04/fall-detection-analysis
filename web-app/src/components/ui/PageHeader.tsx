import type { ReactNode } from 'react'
import { cn } from '../../utils'

export interface PageHeaderProps {
  eyebrow?: string
  eyebrowTone?: 'teal' | 'danger' | 'blue'
  title: string
  description?: ReactNode
  badges?: ReactNode
  leading?: ReactNode
  actions?: ReactNode
  className?: string
}

const EYEBROW_COLORS = {
  teal: 'text-[#0F766E]',
  danger: 'text-[#DC2626]',
  blue: 'text-[#2563EB]',
}

export function PageHeader({
  eyebrow,
  eyebrowTone = 'teal',
  title,
  description,
  badges,
  leading,
  actions,
  className,
}: PageHeaderProps) {
  return (
    <div
      className={cn(
        'flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between',
        className,
      )}
    >
      <div className="flex min-w-0 items-start gap-3.5 sm:items-center">
        {leading && <div className="shrink-0">{leading}</div>}
        <div className="min-w-0 flex-1">
          {badges && <div className="mb-1.5 flex flex-wrap items-center gap-2">{badges}</div>}
          {eyebrow && (
            <span
              className={cn(
                'block text-[11px] font-bold tracking-[0.06em] uppercase',
                EYEBROW_COLORS[eyebrowTone],
              )}
            >
              {eyebrow}
            </span>
          )}
          <h1 className="mt-0.5 truncate text-xl font-bold tracking-tight text-[#1E293B] sm:text-2xl">
            {title}
          </h1>
          {description && (
            <div className="mt-1 text-sm leading-relaxed text-[#64748B]">{description}</div>
          )}
        </div>
      </div>

      {actions && (
        <div className="sf-no-print flex shrink-0 flex-wrap items-center gap-2.5">{actions}</div>
      )}
    </div>
  )
}

