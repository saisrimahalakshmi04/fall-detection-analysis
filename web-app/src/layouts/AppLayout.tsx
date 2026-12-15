import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { ConfirmDialog } from '../components'
import { useAuth, useToast } from '../hooks'
import {
  fetchDashboardOutcome,
  getCachedDashboardOutcome,
  subscribeDashboardUpdates,
} from '../hooks/useDashboardData'
import type { UserRole } from '../types'
import { MobileBottomNav } from './MobileBottomNav'
import { Sidebar } from './Sidebar'
import { TopNavbar } from './TopNavbar'

export function AppLayout({ children }: { children: ReactNode }) {
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const { user, logout } = useAuth()
  const { showToast } = useToast()

  const [sidebarCollapsed, setSidebarCollapsed] = useState(false)
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const [showLogoutConfirm, setShowLogoutConfirm] = useState(false)
  const [roleOverride, setRoleOverride] = useState<UserRole | null>(null)
  const [unreadNotifications, setUnreadNotifications] = useState(() => {
    if (!user?.email) return 0
    const cached = getCachedDashboardOutcome(user.email)
    return cached ? cached.dataset.notifications.filter((n) => !n.is_read).length : 0
  })
  const [monitoringActive, setMonitoringActive] = useState<boolean | null>(() => {
    if (!user?.email) return null
    const cached = getCachedDashboardOutcome(user.email)
    return cached?.dataset.vitals ? (cached.dataset.vitals.monitoring_active ?? 1) === 1 : null
  })
  const activeRole: UserRole = user?.role ?? roleOverride ?? 'PATIENT'

  useEffect(() => {
    if (!mobileMenuOpen) return
    const handleEsc = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setMobileMenuOpen(false)
    }
    document.addEventListener('keydown', handleEsc)
    return () => document.removeEventListener('keydown', handleEsc)
  }, [mobileMenuOpen])

  useEffect(() => {
    const email = user?.email?.trim()
    if (!email) return
    const emailKey = email.toLowerCase()
    let cancelled = false

    const applyOutcome = (outcome: NonNullable<ReturnType<typeof getCachedDashboardOutcome>>) => {
      if (cancelled) return
      setUnreadNotifications(outcome.dataset.notifications.filter((n) => !n.is_read).length)
      if (outcome.dataset.vitals) {
        setMonitoringActive((outcome.dataset.vitals.monitoring_active ?? 1) === 1)
      }
    }

    const unsubscribe = subscribeDashboardUpdates((updatedKey, outcome) => {
      if (updatedKey === emailKey) {
        applyOutcome(outcome)
      }
    })

    // Reuses shared in-flight request or TTL cache so AppLayout + Dashboard never duplicate API calls
    const timer = window.setTimeout(() => {
      void fetchDashboardOutcome(email).then((outcome) => {
        applyOutcome(outcome)
      })
    }, 40)

    const interval = window.setInterval(() => {
      void fetchDashboardOutcome(email, { force: true }).then((outcome) => {
        applyOutcome(outcome)
      })
    }, 45_000)

    return () => {
      cancelled = true
      unsubscribe()
      window.clearTimeout(timer)
      window.clearInterval(interval)
    }
  }, [user?.email])

  const handleConfirmLogout = () => {
    setShowLogoutConfirm(false)
    setMobileMenuOpen(false)
    logout()
    showToast({
      variant: 'info',
      title: 'Signed out',
      description: 'Your Safe Fall session has been closed.',
    })
    navigate('/login', { replace: true })
  }

  return (
    <div className="flex min-h-screen bg-[#F3F8FD] text-[#1E293B]">
      <Sidebar
        collapsed={sidebarCollapsed}
        onToggleCollapse={() => setSidebarCollapsed((prev) => !prev)}
        mobileOpen={mobileMenuOpen}
        onCloseMobile={() => setMobileMenuOpen(false)}
        activeRole={activeRole}
        onSwitchPreviewRole={setRoleOverride}
        onRequestLogout={() => {
          setMobileMenuOpen(false)
          setShowLogoutConfirm(true)
        }}
      />

      <div className="flex min-w-0 flex-1 flex-col">
        <TopNavbar
          onOpenMobileMenu={() => setMobileMenuOpen(true)}
          activeRole={activeRole}
          unreadNotifications={unreadNotifications}
          monitoringActive={monitoringActive}
          onRequestLogout={() => setShowLogoutConfirm(true)}
        />

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 pb-24 sm:px-6 md:pb-10 lg:px-8 print:px-0 print:py-2 print:pb-2">
          <div key={pathname} className="animate-sf-page">
            {children}
          </div>
        </main>
      </div>

      <MobileBottomNav />

      <ConfirmDialog
        open={showLogoutConfirm}
        onClose={() => setShowLogoutConfirm(false)}
        onConfirm={handleConfirmLogout}
        title="Sign out of Safe Fall?"
        description="Your monitoring settings and care history stay saved in MySQL. Sign back in anytime to continue."
        confirmLabel="Sign Out"
        variant="danger"
      />
    </div>
  )
}
