import { ApiError } from '../services/apiClient'
import type { UserRole } from '../types'

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const WEB_DEVICE_ID_KEY = 'safe_fall_web_device_id'

export function validateEmail(email: string): string | null {
  const trimmed = email.trim()
  if (!trimmed) return 'Email address is required.'
  if (!EMAIL_PATTERN.test(trimmed)) return 'Please enter a valid email address.'
  return null
}

export function validatePassword(password: string, minLength = 6): string | null {
  if (!password) return 'Password is required.'
  if (password.length < minLength) {
    return `Password must be at least ${minLength} characters long.`
  }
  return null
}

export function validateFullName(fullname: string): string | null {
  const trimmed = fullname.trim()
  if (!trimmed) return 'Full name is required.'
  if (trimmed.length < 2) return 'Please enter your full name.'
  return null
}

export function validatePhone(phone: string): string | null {
  const digits = phone.replace(/\D/g, '')
  if (!phone.trim()) return 'Phone number is required.'
  if (digits.length < 7) return 'Please enter a valid phone number.'
  return null
}

export interface PasswordStrength {
  score: number
  label: string
  textColor: string
  barColor: string
  widthClass: string
}

export function getPasswordStrength(password: string): PasswordStrength {
  if (!password) {
    return {
      score: 0,
      label: 'Enter a password',
      textColor: 'text-[#64748B]',
      barColor: 'bg-[#CBD5E1]',
      widthClass: 'w-0',
    }
  }

  let score = 0
  if (password.length >= 6) score += 1
  if (password.length >= 10) score += 1
  if (/[A-Z]/.test(password) && /[a-z]/.test(password)) score += 1
  if (/\d/.test(password) && /[^A-Za-z0-9]/.test(password)) score += 1

  if (score <= 1) {
    return {
      score: 1,
      label: 'Weak — add uppercase letters or numbers',
      textColor: 'text-[#DC2626]',
      barColor: 'bg-[#DC2626]',
      widthClass: 'w-1/4',
    }
  }
  if (score === 2) {
    return {
      score: 2,
      label: 'Fair — add numbers or symbols for extra safety',
      textColor: 'text-[#D97706]',
      barColor: 'bg-[#D97706]',
      widthClass: 'w-2/4',
    }
  }
  if (score === 3) {
    return {
      score: 3,
      label: 'Good password strength',
      textColor: 'text-[#2563EB]',
      barColor: 'bg-[#2563EB]',
      widthClass: 'w-3/4',
    }
  }
  return {
    score: 4,
    label: 'Strong password',
    textColor: 'text-[#15803D]',
    barColor: 'bg-[#16A34A]',
    widthClass: 'w-full',
  }
}

export function getApiErrorMessage(err: unknown, fallback = 'Something went wrong.'): string {
  if (err instanceof ApiError) {
    return err.message || fallback
  }
  if (err instanceof Error && err.message) {
    return err.message
  }
  return fallback
}

export function getRoleHomeRoute(role?: UserRole | null): string {
  return role === 'CAREGIVER' ? '/caregiver' : '/dashboard'
}

export function getWebDeviceId(): string {
  try {
    const existing = window.localStorage.getItem(WEB_DEVICE_ID_KEY)
    if (existing) return existing
    const generated =
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? `web-${crypto.randomUUID()}`
        : `web-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
    window.localStorage.setItem(WEB_DEVICE_ID_KEY, generated)
    return generated
  } catch {
    return `web-${Date.now()}`
  }
}

