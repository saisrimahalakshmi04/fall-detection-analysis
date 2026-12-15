import { cn, getInitials, isAndroidLocalUri } from '../../utils'

export interface AvatarProps {
  name: string
  src?: string | null
  size?: 'sm' | 'md' | 'lg'
  className?: string
}

const SIZE_CLASSES = {
  sm: 'h-8 w-8 text-xs',
  md: 'h-10 w-10 text-sm',
  lg: 'h-14 w-14 text-base',
}

export function Avatar({ name, src, size = 'md', className }: AvatarProps) {
  const canRenderImage = Boolean(src && !isAndroidLocalUri(src))

  if (canRenderImage && src) {
    return (
      <img
        src={src}
        alt={name}
        loading="lazy"
        decoding="async"
        className={cn(
          'shrink-0 rounded-full border border-[#E2ECF6] object-cover',
          SIZE_CLASSES[size],
          className,
        )}
      />
    )
  }

  return (
    <div
      aria-label={name}
      className={cn(
        'inline-flex shrink-0 items-center justify-center rounded-full border border-[#D6E4F0] bg-[#EBF3FE] font-bold text-[#2563EB]',
        SIZE_CLASSES[size],
        className,
      )}
    >
      {getInitials(name)}
    </div>
  )
}

