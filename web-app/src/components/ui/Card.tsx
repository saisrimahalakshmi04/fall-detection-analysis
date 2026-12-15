import type { HTMLAttributes, ReactNode } from 'react'
import { cn } from '../../utils'

export interface CardProps extends HTMLAttributes<HTMLDivElement> {
  interactive?: boolean
  padding?: 'none' | 'sm' | 'md' | 'lg'
}

const PADDING_MAP = {
  none: 'p-0',
  sm: 'p-4',
  md: 'p-5',
  lg: 'p-6',
}

export function Card({
  interactive = false,
  padding = 'md',
  className,
  children,
  ...props
}: CardProps) {
  return (
    <div
      className={cn(
        'rounded-2xl border border-[#E2ECF6] bg-white shadow-(--shadow-sf-card)',
        PADDING_MAP[padding],
        interactive &&
          'cursor-pointer transition-all duration-200 hover:-translate-y-0.5 hover:border-[#BFD3EA] hover:shadow-(--shadow-sf-elevated)',
        className,
      )}
      {...props}
    >
      {children}
    </div>
  )
}

export interface CardHeaderProps {
  eyebrow?: string
  title: string
  subtitle?: string
  action?: ReactNode
  className?: string
}

export function CardHeader({ eyebrow, title, subtitle, action, className }: CardHeaderProps) {
  return (
    <div className={cn('flex items-start justify-between gap-4', className)}>
      <div className="min-w-0">
        {eyebrow && (
          <p className="text-[11px] font-bold tracking-[0.06em] text-[#0F766E] uppercase">
            {eyebrow}
          </p>
        )}
        <h3 className="text-base font-bold text-[#1E293B]">{title}</h3>
        {subtitle && <p className="mt-0.5 text-xs text-[#64748B]">{subtitle}</p>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  )
}

export interface StatCardProps {
  label: string
  value: string
  unit?: string
  helper?: string
  icon?: ReactNode
  badge?: ReactNode
  accent?: 'blue' | 'teal' | 'danger' | 'amber'
  interactive?: boolean
  onClick?: () => void
}

const ACCENT_ICON_BG = {
  blue: 'bg-[#EBF3FE] text-[#2563EB]',
  teal: 'bg-[#CCFBF1] text-[#0F766E]',
  danger: 'bg-[#FEE2E2] text-[#DC2626]',
  amber: 'bg-[#FEF3C7] text-[#B45309]',
}

export function StatCard({
  label,
  value,
  unit,
  helper,
  icon,
  badge,
  accent = 'blue',
  interactive = false,
  onClick,
}: StatCardProps) {
  return (
    <Card interactive={interactive || Boolean(onClick)} onClick={onClick} padding="md">
      <div className="flex items-start justify-between gap-3">
        {icon && (
          <div
            className={cn(
              'flex h-10 w-10 shrink-0 items-center justify-center rounded-xl',
              ACCENT_ICON_BG[accent],
            )}
          >
            {icon}
          </div>
        )}
        {badge}
      </div>
      <div className="mt-4">
        <div className="text-xs font-medium text-[#64748B]">{label}</div>
        <div className="mt-1 flex items-baseline gap-1.5">
          <span className="text-2xl font-bold tracking-tight text-[#1E293B] tabular-nums">{value}</span>
          {unit && <span className="text-xs font-semibold text-[#64748B]">{unit}</span>}
        </div>
        {helper && <div className="mt-1 text-xs text-[#64748B]">{helper}</div>}
      </div>
    </Card>
  )
}

