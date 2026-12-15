import { useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { clearDashboardCache } from '../hooks/useDashboardData'
import { registerSessionHandlers } from '../services'
import type { AuthUser } from '../types'
import { AuthContext, type AuthContextValue } from './authContextInstance'
import { ToastContext } from './toastContextInstance'

const STORAGE_KEY = 'safe_fall_session_v1'
const SESSION_TTL_MS = 24 * 60 * 60 * 1000

interface StoredSession {
  user: AuthUser
  expiresAtMs: number
}

function readStoredSession(): { user: AuthUser | null; expired: boolean } {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return { user: null, expired: false }
    const parsed = JSON.parse(raw) as StoredSession
    if (!parsed?.user?.email) {
      localStorage.removeItem(STORAGE_KEY)
      return { user: null, expired: false }
    }
    if (typeof parsed.expiresAtMs === 'number' && Date.now() > parsed.expiresAtMs) {
      localStorage.removeItem(STORAGE_KEY)
      return { user: null, expired: true }
    }
    return { user: parsed.user, expired: false }
  } catch {
    return { user: null, expired: false }
  }
}

function persistSession(user: AuthUser | null) {
  try {
    if (user) {
      const payload: StoredSession = {
        user,
        expiresAtMs: Date.now() + SESSION_TTL_MS,
      }
      localStorage.setItem(STORAGE_KEY, JSON.stringify(payload))
    } else {
      localStorage.removeItem(STORAGE_KEY)
    }
  } catch {
    // Ignore storage quota errors
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const toastCtx = useContext(ToastContext)
  const showToastRef = useRef(toastCtx?.showToast)
  useEffect(() => {
    showToastRef.current = toastCtx?.showToast
  }, [toastCtx])

  const [initial] = useState(() => readStoredSession())
  const [user, setUser] = useState<AuthUser | null>(initial.user)
  const [sessionExpiredReason, setSessionExpiredReason] = useState<string | null>(
    initial.expired ? 'Your session expired. Please sign in again.' : null,
  )

  const setSessionUser = useCallback((nextUser: AuthUser | null) => {
    setUser(nextUser)
    if (nextUser) {
      setSessionExpiredReason(null)
    } else {
      clearDashboardCache()
    }
    persistSession(nextUser)
  }, [])

  const refreshSessionExpiry = useCallback(() => {
    if (user) {
      persistSession(user)
    }
  }, [user])

  const clearSessionExpiredNotice = useCallback(() => {
    setSessionExpiredReason(null)
  }, [])

  const logout = useCallback(() => {
    setUser(null)
    setSessionExpiredReason(null)
    clearDashboardCache()
    persistSession(null)
  }, [])

  useEffect(() => {
    return registerSessionHandlers({
      getSessionEmail: () => user?.email ?? null,
      onSessionExpired: (reason) => {
        setUser(null)
        clearDashboardCache()
        persistSession(null)
        setSessionExpiredReason(reason)
        showToastRef.current?.({
          title: 'Session Expired',
          description: reason,
          variant: 'warning',
        })
      },
    })
  }, [user])

  useEffect(() => {
    if (!user) return
    const timer = window.setInterval(() => {
      const check = readStoredSession()
      if (check.expired) {
        setUser(null)
        clearDashboardCache()
        setSessionExpiredReason('Your session expired due to inactivity. Please sign in again.')
        showToastRef.current?.({
          title: 'Session Expired',
          description: 'Please sign in again to continue.',
          variant: 'warning',
        })
      }
    }, 60_000)

    return () => window.clearInterval(timer)
  }, [user])

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: Boolean(user?.email),
      sessionExpiredReason,
      setSessionUser,
      refreshSessionExpiry,
      clearSessionExpiredNotice,
      logout,
    }),
    [
      user,
      sessionExpiredReason,
      setSessionUser,
      refreshSessionExpiry,
      clearSessionExpiredNotice,
      logout,
    ],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
