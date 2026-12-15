import type {
  BaseApiResponse,
  ForgotPasswordPayload,
  LoginPayload,
  LoginResponse,
  RegisterDevicePayload,
  RegisterDeviceResponse,
  SignupPayload,
} from '../types/backend.types'
import { apiClient, assertApiSuccess } from './apiClient'

export const authService = {
  async login(payload: LoginPayload): Promise<LoginResponse> {
    const { data } = await apiClient.post<LoginResponse>('/auth/login.php', {
      email: payload.email.trim(),
      password: payload.password,
    })
    return assertApiSuccess(data, 'Login failed.')
  },

  async signup(payload: SignupPayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/auth/signup.php', {
      fullname: payload.fullname.trim(),
      email: payload.email.trim(),
      phone: payload.phone.trim(),
      password: payload.password,
      role: payload.role ?? 'PATIENT',
    })
    return assertApiSuccess(data, 'Registration failed.')
  },

  async forgotPassword(payload: ForgotPasswordPayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/auth/forgotpassword.php', {
      email: payload.email.trim(),
      password: payload.password,
    })
    return assertApiSuccess(data, 'Failed to reset password.')
  },

  async updateFcmToken(payload: RegisterDevicePayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/auth/update_fcm_token.php', {
      email: payload.email.trim(),
      fcm_token: payload.fcm_token ?? '',
      device_id: payload.device_id ?? '',
      device_name: payload.device_name ?? 'Safe Fall Web Browser',
      device_type: payload.device_type ?? 'Web',
    })
    return assertApiSuccess(data, 'Failed to update token.')
  },

  async registerDevice(payload: RegisterDevicePayload): Promise<RegisterDeviceResponse> {
    const { data } = await apiClient.post<RegisterDeviceResponse>('/device/register_token.php', {
      email: payload.email.trim(),
      device_id: payload.device_id ?? '',
      device_name: payload.device_name ?? 'Safe Fall Web Browser',
      device_type: payload.device_type ?? 'Web',
      fcm_token: payload.fcm_token ?? '',
    })
    return assertApiSuccess(data, 'Device registration failed.')
  },
}

