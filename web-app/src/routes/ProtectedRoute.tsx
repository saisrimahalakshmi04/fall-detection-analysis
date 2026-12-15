import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../hooks'
import type { UserRole } from '../types'
import { getRoleHomeRoute } from '../utils'

export interface ProtectedRouteProps {
  children: ReactNode
  allowedRoles?: UserRole[]
  enforceAuth?: boolean
}

export function ProtectedRoute({
  children,
  allowedRoles,
  enforceAuth = true,
}: ProtectedRouteProps) {
  const location = useLocation()
  const { isAuthenticated, user } = useAuth()

  if (enforceAuth && !isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }

  if (enforceAuth && allowedRoles && user && !allowedRoles.includes(user.role)) {
    return <Navigate to={getRoleHomeRoute(user.role)} replace />
  }

  return <>{children}</>
}

export function PublicOnlyRoute({ children }: { children: ReactNode }) {
  const { isAuthenticated, user } = useAuth()

  if (isAuthenticated && user) {
    return <Navigate to={getRoleHomeRoute(user.role)} replace />
  }

  return <>{children}</>
}

export function RootRedirect() {
  const { isAuthenticated, user } = useAuth()

  if (isAuthenticated && user) {
    return <Navigate to={getRoleHomeRoute(user.role)} replace />
  }

  return <Navigate to="/splash" replace />
}
