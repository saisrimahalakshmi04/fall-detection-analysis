import { ChevronLeft, ChevronRight, LogOut, X } from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { Avatar, Badge, BrandLogo } from '../components'
import { useAuth } from '../hooks'
import {
  APP_NAV_ITEMS,
  NAV_SECTION_LABELS,
  type NavSectionKey,
} from '../routes/navigationConfig'
import type { UserRole } from '../types'
import { cn, formatRoleLabel } from '../utils'

export interface SidebarProps {
  collapsed: boolean
  onToggleCollapse: () => void
  mobileOpen: boolean
  onCloseMobile: () => void
  activeRole: UserRole
  onSwitchPreviewRole: (role: UserRole) => void
  onRequestLogout: () => void
}

const SECTION_ORDER: NavSectionKey[] = ['overview', 'monitoring', 'care', 'account']

export function Sidebar({
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
  activeRole,
  onSwitchPreviewRole,
  onRequestLogout,
}: SidebarProps) {
  const { user, isAuthenticated } = useAuth()
  const displayName = user?.fullname || (activeRole === 'CAREGIVER' ? 'Sarah Caregiver' : 'Patient Preview')
  const displayEmail = user?.email || 'Not signed in yet'

  const visibleItems = APP_NAV_ITEMS.filter((item) => item.roles.includes(activeRole))

  const sidebarContent = (isMobileDrawer: boolean) => {
    const isCompact = collapsed && !isMobileDrawer

    return (
      <div className="flex h-full flex-col bg-white">
        {/* Brand Header */}
        <div
          className={cn(
            'flex h-16 shrink-0 items-center border-b border-[#E2ECF6] px-4',
            isCompact ? 'justify-center' : 'justify-between',
          )}
        >
          <BrandLogo showSubtitle={!isCompact} compact={isCompact} />
          {isMobileDrawer ? (
            <button
              type="button"
              onClick={onCloseMobile}
              className="cursor-pointer rounded-lg p-1.5 text-[#64748B] hover:bg-[#F8FBFF] hover:text-[#1E293B]"
              aria-label="Close navigation menu"
            >
              <X className="h-5 w-5" />
            </button>
          ) : (
            <button
              type="button"
              onClick={onToggleCollapse}
              className={cn(
                'hidden cursor-pointer rounded-lg p-1.5 text-[#64748B] transition-colors hover:bg-[#F8FBFF] hover:text-[#1E293B] lg:inline-flex',
                isCompact && 'absolute -right-3 top-5 border border-[#E2ECF6] bg-white shadow-xs',
              )}
              aria-label={isCompact ? 'Expand sidebar' : 'Collapse sidebar'}
            >
              {isCompact ? (
                <ChevronRight className="h-3.5 w-3.5" />
              ) : (
                <ChevronLeft className="h-4 w-4" />
              )}
            </button>
          )}
        </div>

        {/* Role Badge / Preview Mode */}
        {!isCompact && (
          <div className="border-b border-[#E2ECF6] bg-[#F8FBFF] px-3 py-2.5">
            <div className="flex items-center justify-between px-1">
              <span className="text-[10px] font-bold tracking-[0.06em] text-[#64748B] uppercase">
                {isAuthenticated ? 'Account Role' : 'Active Role View'}
              </span>
              <Badge variant={activeRole === 'CAREGIVER' ? 'teal' : 'info'}>
                {formatRoleLabel(activeRole)}
              </Badge>
            </div>
            {!isAuthenticated && (
              <div className="mt-1.5 grid grid-cols-2 gap-1 rounded-lg border border-[#E2ECF6] bg-white p-0.5">
                {(['PATIENT', 'CAREGIVER'] as const).map((role) => (
                  <button
                    key={role}
                    type="button"
                    onClick={() => onSwitchPreviewRole(role)}
                    className={cn(
                      'cursor-pointer rounded-md py-1 text-[11px] font-semibold transition-colors',
                      activeRole === role
                        ? 'bg-[#2563EB] text-white'
                        : 'text-[#64748B] hover:text-[#1E293B]',
                    )}
                  >
                    {formatRoleLabel(role)}
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {/* Navigation Sections */}
        <nav className="flex-1 space-y-5 overflow-y-auto px-3 py-4" aria-label="Primary navigation">
          {SECTION_ORDER.map((sectionKey) => {
            const items = visibleItems.filter((item) => item.section === sectionKey)
            if (items.length === 0) return null

            return (
              <div key={sectionKey}>
                {!isCompact && (
                  <div className="mb-1.5 px-2.5 text-[10px] font-bold tracking-[0.08em] text-[#94A3B8] uppercase">
                    {NAV_SECTION_LABELS[sectionKey]}
                  </div>
                )}
                <ul className="space-y-0.5">
                  {items.map((item) => {
                    const Icon = item.icon
                    return (
                      <li key={item.path}>
                        <NavLink
                          to={item.path}
                          onClick={isMobileDrawer ? onCloseMobile : undefined}
                          title={isCompact ? item.label : undefined}
                          className={({ isActive }) =>
                            cn(
                              'group flex items-center gap-3 rounded-xl px-2.5 py-2 text-[13px] font-semibold transition-all duration-150',
                              isCompact && 'justify-center px-2',
                              isActive
                                ? 'bg-[#EBF3FE] text-[#2563EB] ring-1 ring-[#D6E4F0]'
                                : 'text-[#475569] hover:bg-[#F8FBFF] hover:text-[#1E293B]',
                            )
                          }
                        >
                          {({ isActive }) => (
                            <>
                              <Icon
                                className={cn(
                                  'h-[18px] w-[18px] shrink-0 transition-colors',
                                  isActive
                                    ? 'text-[#2563EB]'
                                    : 'text-[#64748B] group-hover:text-[#1E293B]',
                                )}
                              />
                              {!isCompact && (
                                <span className="min-w-0 flex-1 truncate">{item.label}</span>
                              )}
                              {!isCompact && item.badge && (
                                <span
                                  className={cn(
                                    'rounded-full px-1.5 py-0.5 text-[10px] font-bold',
                                    item.badge === 'Live'
                                      ? 'bg-[#DCFCE7] text-[#15803D]'
                                      : 'bg-[#EBF3FE] text-[#2563EB]',
                                  )}
                                >
                                  {item.badge}
                                </span>
                              )}
                            </>
                          )}
                        </NavLink>
                      </li>
                    )
                  })}
                </ul>
              </div>
            )
          })}
        </nav>

        {/* Bottom Account Strip */}
        <div className="shrink-0 border-t border-[#E2ECF6] bg-[#F8FBFF] p-3">
          <div
            className={cn(
              'flex items-center gap-2.5',
              isCompact ? 'justify-center' : 'justify-between',
            )}
          >
            <div className="flex min-w-0 items-center gap-2.5">
              <Avatar name={displayName} size="sm" />
              {!isCompact && (
                <div className="min-w-0">
                  <div className="truncate text-xs font-bold text-[#1E293B]">{displayName}</div>
                  <div className="truncate text-[11px] text-[#64748B]">{displayEmail}</div>
                </div>
              )}
            </div>
            {!isCompact && isAuthenticated && (
              <button
                type="button"
                onClick={onRequestLogout}
                className="cursor-pointer rounded-lg p-1.5 text-[#64748B] transition-colors hover:bg-white hover:text-[#DC2626]"
                title="Sign out"
                aria-label="Sign out"
              >
                <LogOut className="h-4 w-4" />
              </button>
            )}
          </div>
        </div>
      </div>
    )
  }

  return (
    <>
      {/* Desktop Persistent Sidebar */}
      <aside
        className={cn(
          'sf-no-print relative hidden shrink-0 border-r border-[#E2ECF6] bg-white transition-[width] duration-200 lg:block',
          collapsed ? 'w-[76px]' : 'w-64',
        )}
      >
        <div className="sticky top-0 h-screen">{sidebarContent(false)}</div>
      </aside>

      {/* Tablet / Mobile Slide-over Drawer */}
      {mobileOpen && (
        <div
          className="sf-no-print animate-sf-fade-in fixed inset-0 z-50 flex bg-[#0F2548]/40 backdrop-blur-[1px] lg:hidden"
          onClick={(e) => {
            if (e.target === e.currentTarget) onCloseMobile()
          }}
        >
          <aside className="animate-sf-drawer-in h-full w-72 max-w-[85vw] border-r border-[#E2ECF6] bg-white shadow-xl">
            {sidebarContent(true)}
          </aside>
        </div>
      )}
    </>
  )
}

