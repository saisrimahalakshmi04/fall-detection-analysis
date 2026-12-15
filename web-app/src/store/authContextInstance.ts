import { createContext } from 'react'
import type { AuthUser } from '../types'

export interface AuthContextValue {
  user: AuthUser | null
  isAuthenticated: boolean
  sessionExpiredReason: string | null
  setSessionUser: (user: AuthUser | null) => void
  refreshSessionExpiry: () => void
  clearSessionExpiredNotice: () => void
  logout: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
