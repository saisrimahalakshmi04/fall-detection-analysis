import { NavLink } from 'react-router-dom'
import { MOBILE_BOTTOM_NAV_ITEMS } from '../routes/navigationConfig'
import { cn } from '../utils'

export function MobileBottomNav() {
  return (
    <nav
      aria-label="Mobile bottom navigation"
      className="sf-no-print fixed right-0 bottom-0 left-0 z-40 border-t border-[#E2ECF6] bg-white/95 px-2 pt-1.5 pb-[max(0.375rem,env(safe-area-inset-bottom))] shadow-[0_-4px_16px_rgba(15,37,72,0.06)] backdrop-blur-sm md:hidden"
    >
      <div className="mx-auto flex max-w-md items-center justify-around">
        {MOBILE_BOTTOM_NAV_ITEMS.map((item) => {
          const Icon = item.icon
          return (
            <NavLink
              key={item.path}
              to={item.path}
              className={({ isActive }) =>
                cn(
                  'flex min-w-[56px] flex-col items-center gap-0.5 rounded-xl px-2.5 py-1 text-[11px] font-semibold transition-colors',
                  isActive ? 'text-[#2563EB]' : 'text-[#64748B] hover:text-[#1E293B]',
                )
              }
            >
              {({ isActive }) => (
                <>
                  <span
                    className={cn(
                      'flex h-7 w-11 items-center justify-center rounded-full transition-all duration-150',
                      isActive ? 'bg-[#EBF3FE] text-[#2563EB]' : 'bg-transparent',
                    )}
                  >
                    <Icon className="h-4 w-4" />
                  </span>
                  <span>{item.label}</span>
                </>
              )}
            </NavLink>
          )
        })}
      </div>
    </nav>
  )
}
