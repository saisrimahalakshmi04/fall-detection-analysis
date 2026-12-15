import { Bell, LogOut, Menu, ShieldAlert } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { Avatar, Badge, Button } from '../components'
import { useAuth } from '../hooks'
import { getRouteTitle } from '../routes/navigationConfig'
import type { UserRole } from '../types'
import { formatRoleLabel } from '../utils'

export interface TopNavbarProps {
  onOpenMobileMenu: () => void
  activeRole: UserRole
  unreadNotifications?: number
  monitoringActive?: boolean | null
  onRequestLogout: () => void
}

export function TopNavbar({
  onOpenMobileMenu,
  activeRole,
  unreadNotifications = 0,
  monitoringActive = null,
  onRequestLogout,
}: TopNavbarProps) {
  const { pathname } = useLocation()
  const { user, isAuthenticated } = useAuth()
  const { title, eyebrow } = getRouteTitle(pathname)
  const displayName = user?.fullname || (activeRole === 'CAREGIVER' ? 'Caregiver View' : 'Patient View')

  return (
    <header className="sf-no-print sticky top-0 z-30 border-b border-[#E2ECF6] bg-white/95 backdrop-blur-sm">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <div className="flex min-w-0 items-center gap-3">
          <button
            type="button"
            onClick={onOpenMobileMenu}
            className="inline-flex h-9 w-9 shrink-0 cursor-pointer items-center justify-center rounded-xl border border-[#E2ECF6] bg-white text-[#1E293B] transition-colors hover:bg-[#F8FBFF] lg:hidden"
            aria-label="Open navigation menu"
          >
            <Menu className="h-5 w-5" />
          </button>

          <div className="min-w-0">
            <div className="truncate text-[10px] font-bold tracking-[0.07em] text-[#0F766E] uppercase">
              {eyebrow}
            </div>
            <h2 className="truncate text-base font-bold text-[#1E293B] sm:text-lg">{title}</h2>
          </div>
        </div>

        <div className="flex shrink-0 items-center gap-2 sm:gap-3">
          {monitoringActive !== null && (
            <div className="hidden md:block">
              <Badge variant={monitoringActive ? 'safe' : 'warning'} dot={monitoringActive}>
                {monitoringActive ? 'Monitoring Active' : 'Monitoring Paused'}
              </Badge>
            </div>
          )}

          <Link to="/emergency-alert" className="hidden sm:inline-flex">
            <Button variant="danger" size="sm" leftIcon={<ShieldAlert className="h-3.5 w-3.5" />}>
              SOS Alert
            </Button>
          </Link>

          <Link
            to="/notifications"
            className="relative inline-flex h-9 w-9 items-center justify-center rounded-xl border border-[#E2ECF6] bg-white text-[#475569] transition-colors hover:bg-[#F8FBFF] hover:text-[#2563EB]"
            aria-label="Notifications"
          >
            <Bell className="h-4 w-4" />
            {unreadNotifications > 0 && (
              <span className="absolute -top-1 -right-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-[#DC2626] px-1 text-[10px] font-bold text-white tabular-nums">
                {unreadNotifications > 9 ? '9+' : unreadNotifications}
              </span>
            )}
          </Link>

          <Link
            to="/profile"
            className="flex items-center gap-2 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] py-1 pr-2.5 pl-1 transition-colors hover:border-[#CBD5E1] hover:bg-white"
          >
            <Avatar name={displayName} size="sm" />
            <div className="hidden text-left md:block">
              <div className="max-w-[120px] truncate text-xs font-semibold text-[#1E293B]">
                {displayName}
              </div>
              <div className="text-[10px] font-medium text-[#64748B]">
                {formatRoleLabel(activeRole)}
              </div>
            </div>
          </Link>

          {isAuthenticated && (
            <button
              type="button"
              onClick={onRequestLogout}
              className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-xl border border-[#E2ECF6] bg-white text-[#64748B] transition-colors hover:border-[#FECACA] hover:bg-[#FEF2F2] hover:text-[#DC2626]"
              title="Sign out"
              aria-label="Sign out"
            >
              <LogOut className="h-4 w-4" />
            </button>
          )}
        </div>
      </div>
    </header>
  )
}
