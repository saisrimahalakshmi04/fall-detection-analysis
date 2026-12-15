import { SafeFallLogo } from './ui/SafeFallLogo'

export function BrandLogo({
  showSubtitle = false,
  compact = false,
}: {
  showSubtitle?: boolean
  compact?: boolean
}) {
  return (
    <div className="inline-flex items-center gap-3">
      <SafeFallLogo size={compact ? 'xs' : 'sm'} />
      <div className="min-w-0">
        <div className="text-sm font-bold tracking-tight text-[#1E293B]">Safe Fall</div>
        {showSubtitle && (
          <div className="truncate text-[11px] font-semibold text-[#0F766E]">
            Fall Detection &amp; Care
          </div>
        )}
      </div>
    </div>
  )
}
