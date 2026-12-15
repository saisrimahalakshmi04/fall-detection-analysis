import { cn } from '../../utils'

export interface TabOption<T extends string = string> {
  value: T
  label: string
  count?: number
}

export interface TabsProps<T extends string = string> {
  options: TabOption<T>[]
  value: T
  onChange: (value: T) => void
  className?: string
}

export function Tabs<T extends string = string>({
  options,
  value,
  onChange,
  className,
}: TabsProps<T>) {
  return (
    <div
      role="tablist"
      className={cn(
        'inline-flex flex-wrap items-center gap-1 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-1',
        className,
      )}
    >
      {options.map((opt) => {
        const active = opt.value === value
        return (
          <button
            key={opt.value}
            type="button"
            role="tab"
            aria-selected={active}
            onClick={() => onChange(opt.value)}
            className={cn(
              'inline-flex cursor-pointer items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition-all duration-150',
              active
                ? 'bg-white text-[#2563EB] shadow-xs ring-1 ring-[#E2ECF6]'
                : 'text-[#64748B] hover:text-[#1E293B]',
            )}
          >
            <span>{opt.label}</span>
            {opt.count !== undefined && (
              <span
                className={cn(
                  'rounded-full px-1.5 py-0.2 text-[10px] font-bold',
                  active ? 'bg-[#EBF3FE] text-[#2563EB]' : 'bg-slate-200/70 text-[#64748B]',
                )}
              >
                {opt.count}
              </span>
            )}
          </button>
        )
      })}
    </div>
  )
}

