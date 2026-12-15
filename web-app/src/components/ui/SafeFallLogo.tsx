import { cn } from '../../utils'

export type LogoSize = 'xs' | 'sm' | 'md' | 'lg' | 'xl'

const SIZE_CLASSES: Record<LogoSize, string> = {
  xs: 'h-8 w-8 rounded-lg p-0.5',
  sm: 'h-10 w-10 rounded-xl p-1',
  md: 'h-12 w-12 rounded-2xl p-1',
  lg: 'h-20 w-20 rounded-2xl p-1.5',
  xl: 'h-28 w-28 rounded-3xl p-1.5',
}

export interface SafeFallLogoProps {
  size?: LogoSize
  className?: string
  elevated?: boolean
}

export function SafeFallLogo({ size = 'sm', className, elevated = true }: SafeFallLogoProps) {
  return (
    <div
      className={cn(
        'inline-flex shrink-0 items-center justify-center overflow-hidden border border-[#E2ECF6] bg-white',
        SIZE_CLASSES[size],
        elevated && 'shadow-sm',
        className,
      )}
    >
      <img
        src="/safe-fall-logo.jpg"
        alt="Safe Fall Logo"
        className="h-full w-full rounded-[inherit] object-contain"
        loading="eager"
        decoding="async"
      />
    </div>
  )
}

