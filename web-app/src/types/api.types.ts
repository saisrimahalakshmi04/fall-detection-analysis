export type UserRole = 'PATIENT' | 'CAREGIVER'

export interface AuthUser {
  id: string
  fullname: string
  email: string
  role: UserRole
}

export interface ApiResponse<T = Record<string, unknown>> {
  success: boolean
  message: string
  data?: T
}

