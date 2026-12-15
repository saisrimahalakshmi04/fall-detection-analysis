import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import type { BaseApiResponse } from '../types/backend.types'
import { ENV } from '../utils/env'

export class ApiError extends Error {
  readonly status: number
  readonly code?: string
  readonly isNetworkError: boolean
  readonly isSessionExpired: boolean
  readonly isServiceUnavailable: boolean
  readonly data?: unknown

  constructor(options: {
    message: string
    status?: number
    code?: string
    isNetworkError?: boolean
    isSessionExpired?: boolean
    isServiceUnavailable?: boolean
    data?: unknown
  }) {
    super(options.message)
    this.name = 'ApiError'
    this.status = options.status ?? 0
    this.code = options.code
    this.isNetworkError = Boolean(options.isNetworkError)
    this.isSessionExpired = Boolean(options.isSessionExpired)
    this.isServiceUnavailable = Boolean(options.isServiceUnavailable)
    this.data = options.data
  }
}

type SessionExpiredListener = (reason: string) => void

let sessionExpiredListener: SessionExpiredListener | null = null
let activeSessionEmailGetter: (() => string | null) | null = null

export function registerSessionHandlers(handlers: {
  onSessionExpired: SessionExpiredListener
  getSessionEmail: () => string | null
}): () => void {
  sessionExpiredListener = handlers.onSessionExpired
  activeSessionEmailGetter = handlers.getSessionEmail

  return () => {
    if (sessionExpiredListener === handlers.onSessionExpired) {
      sessionExpiredListener = null
    }
    if (activeSessionEmailGetter === handlers.getSessionEmail) {
      activeSessionEmailGetter = null
    }
  }
}

export function triggerSessionExpired(reason = 'Your session has expired. Please sign in again.') {
  sessionExpiredListener?.(reason)
}

export function getActiveSessionEmailOrThrow(): string {
  const email = activeSessionEmailGetter?.()?.trim() ?? ''
  if (!email) {
    triggerSessionExpired('Session missing or expired. Please sign in again.')
    throw new ApiError({
      message: 'Session missing or expired. Please sign in again.',
      status: 401,
      isSessionExpired: true,
    })
  }
  return email
}

export const apiClient = axios.create({
  baseURL: ENV.API_BASE_URL,
  timeout: 12000,
  headers: {
    'Content-Type': 'application/json',
    'ngrok-skip-browser-warning': 'true',
  },
})

apiClient.interceptors.request.use((config) => {
  if (config.data instanceof FormData && config.headers) {
    // Let the browser set multipart/form-data with the exact boundary for upload_evidence.php
    delete config.headers['Content-Type']
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<{ message?: string; error?: string }>) => {
    if (!error.response) {
      const isTimeout = error.code === 'ECONNABORTED'
      return Promise.reject(
        new ApiError({
          message: isTimeout
            ? 'Server request timed out. Please verify the PHP backend is running.'
            : 'Unable to reach the Safe Fall backend server. Check XAMPP/Apache connectivity.',
          code: error.code,
          isNetworkError: true,
        }),
      )
    }

    const status = error.response.status
    const payload = error.response.data
    const serverMessage =
      (payload && typeof payload === 'object' && (payload.message || payload.error)) ||
      error.message ||
      `Request failed with status ${status}`

    const isSessionExpired = status === 401 || status === 403
    if (isSessionExpired) {
      triggerSessionExpired(serverMessage)
    }

    return Promise.reject(
      new ApiError({
        message: serverMessage,
        status,
        code: error.code,
        isSessionExpired,
        isServiceUnavailable: status === 503,
        data: payload,
      }),
    )
  },
)

/**
 * Normalizes Axios errors or HTTP 200 `{ success: false }` backend responses into ApiError.
 */
export function assertApiSuccess<T extends BaseApiResponse>(payload: T, fallbackMessage?: string): T {
  if (!payload.success) {
    throw new ApiError({
      message: payload.message || fallbackMessage || 'Backend request failed.',
      status: 200,
      data: payload,
    })
  }
  return payload
}

export async function postWithFormUpload<T>(
  url: string,
  formData: FormData,
  config?: AxiosRequestConfig,
): Promise<T> {
  const response = await apiClient.post<T>(url, formData, {
    timeout: 35000,
    ...config,
  })
  return response.data
}

export function buildBackendAssetUrl(relativePath: string): string {
  if (!relativePath) return ''
  if (/^https?:\/\//i.test(relativePath)) return relativePath
  const cleanBase = ENV.API_BASE_URL.replace(/\/+$/, '')
  const cleanPath = relativePath.startsWith('/') ? relativePath : `/${relativePath}`
  return `${cleanBase}${cleanPath}`
}
