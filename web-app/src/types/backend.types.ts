import type { UserRole } from './api.types'

export interface BaseApiResponse {
  success: boolean
  message: string
}

export interface LoginPayload {
  email: string
  password: string
}

export interface LoginResponse extends BaseApiResponse {
  user?: {
    id: string
    fullname: string
    email: string
    role: UserRole
  }
}

export interface SignupPayload {
  fullname: string
  email: string
  phone: string
  password: string
  role?: UserRole
}

export interface ForgotPasswordPayload {
  email: string
  password: string
}

export interface RegisterDevicePayload {
  email: string
  device_id?: string
  device_name?: string
  device_type?: string
  fcm_token?: string
}

export interface RegisterDeviceResponse extends BaseApiResponse {
  device_id: string
  fcm_token: string
}

export interface UserProfileDto {
  id?: string
  fullname: string
  email: string
  phone: string
  dob: string
  gender: string
  home_address: string
  profile_photo: string
}

export interface ProfileFetchResponse extends BaseApiResponse {
  profile: UserProfileDto | null
}

export interface ProfileEditPayload {
  email: string
  fullname?: string
  phone?: string
  dob?: string
  gender?: string
  home_address?: string
  profile_photo?: string
}

export interface ProfileAddMetricsPayload {
  email: string
  age: number
  gender: string
  height: number
  weight: number
}

export interface DashboardVitalsDto {
  id?: string
  safety_status: string
  safety_headline: string
  safety_subtext: string
  monitoring_active: number
  connected_device: string
  heart_rate: string
  heart_rate_status: string
  heart_rate_time: string
  blood_oxygen: string
  blood_oxygen_status: string
  updated_at?: string
}

export interface DashboardFetchResponse extends BaseApiResponse {
  vitals: DashboardVitalsDto | null
}

export interface DashboardUpdatePayload {
  email: string
  safety_status?: string
  safety_headline?: string
  safety_subtext?: string
  monitoring_active?: 0 | 1
  connected_device?: string
  heart_rate?: string
  heart_rate_status?: string
  heart_rate_time?: string
  blood_oxygen?: string
  blood_oxygen_status?: string
}

export type CctvConnectionStatus = 'CONNECTED' | 'DISCONNECTED' | 'ERROR' | 'CONNECTING'

export interface CctvCameraDto {
  id: string
  camera_name: string
  room_name: string
  description: string
  stream_type: string
  hls_stream_url: string
  live_stream_url: string
  connection_status: CctvConnectionStatus | string
  last_error: string
  fps: number
  resolution: string
  ip_address: string
  port: number
  username: string
  password: string
  rtsp_url: string
  rtsp_url_masked: string
  direct_rtsp_url: string
  stream1_url: string
  stream2_url: string
  is_active: boolean
  last_heartbeat: string | null
  created_at: string
}

export interface CamerasListResponse extends BaseApiResponse {
  cameras: CctvCameraDto[]
}

export interface AddCameraPayload {
  email: string
  camera_name: string
  room_name?: string
  description?: string
  ip_address?: string
  port?: number
  username?: string
  password?: string
  stream_path?: string
  stream_type?: string
  rtsp_url?: string
}

export interface AddCameraResponse extends BaseApiResponse {
  camera_id?: string
  camera_name?: string
  room_name?: string
  description?: string
  connection_status?: string
}

export interface UpdateCameraPayload {
  id: number
  email: string
  camera_name: string
  room_name?: string
  description?: string
  rtsp_url?: string
  stream_path?: string
  stream_type?: string
  ip_address?: string
  port?: number
  username?: string
  password?: string
  is_active?: 0 | 1
  hls_stream_url?: string
}

export interface TestCameraPayload {
  email: string
  camera_id?: number
  ip_address?: string
  port?: number
  username?: string
  password?: string
  stream_path?: string
  rtsp_url?: string
}

export interface TestCameraResponse extends BaseApiResponse {
  camera_id?: number
  connection_status: CctvConnectionStatus | string
  frames_received?: boolean
  server_reachable?: boolean
  is_private_subnet?: boolean
  direct_phone_rtsp_url?: string
  stream1_url?: string
  stream2_url?: string
  stream_used?: string
  fps?: number
  resolution?: string
  error_detail?: string
  hint?: string
}

export interface CctvCameraTelemetry {
  camera_name: string
  room_name: string
  fps: number
  resolution: string
  is_running: boolean
  actions?: {
    posture: string
    hand_gesture: string
    fall_state: string
  }
}

export interface CctvServiceStatusResponse extends BaseApiResponse {
  service_online: boolean
  status: 'ONLINE' | 'OFFLINE' | string
  error?: string
  details?: {
    service?: string
    status?: string
    stream_host?: string
    stream_port?: number
    local_ip?: string
    active_cameras?: string[]
    cameras?: Record<string, CctvCameraTelemetry>
  }
}

export interface UpdateCameraStatusPayload {
  camera_id: number
  email?: string
  connection_status: CctvConnectionStatus
  last_error?: string
  hls_stream_url?: string
  fps?: number
  resolution?: string
}

export interface FallRecordDto {
  id: string
  incident_id: string
  user_email: string
  person_name: string
  event_time: string
  location: string
  status: string
  details: string
  photo_url: string
  video_url: string
  recording_start_time: string
  recording_end_time: string
  recording_status: string
  detection_result: string
  notification_status: string
  gps_location: string
  is_red_dot: boolean
  source_type: string
  camera_id: number | null
  acknowledged_by: string | null
  acknowledged_at: string | null
  resolved_by: string | null
  resolved_at: string | null
  resolution_notes: string | null
  created_at: string
}

export interface FallHistoryResponse extends BaseApiResponse {
  records: FallRecordDto[]
}

export interface FallActionAddPayload {
  email: string
  action: 'add'
  incident_id?: string
  person_name?: string
  event_time?: string
  location?: string
  status?: string
  details?: string
  photo_url?: string
  video_url?: string
  recording_start_time?: string
  recording_end_time?: string
  recording_status?: string
  detection_result?: string
  notification_status?: string
  gps_location?: string
  is_red_dot?: 0 | 1
  source_type?: string
  camera_id?: number
}

export interface FallActionResponse extends BaseApiResponse {
  id?: string
  incident_id?: string
  is_duplicate_prevented?: boolean
  affected_rows?: number
}

export interface UploadEvidenceResponse extends BaseApiResponse {
  relative_url: string
  filename: string
  media_type: 'photo' | 'video' | string
  size: number
}

export type MedicationFrequency = 'DAILY' | 'WEEKLY' | 'SELECTED_DAYS'
export type DoseStatus = 'PENDING' | 'TAKEN' | 'SKIPPED' | 'MISSED'

export interface MedicationDto {
  id: string
  name: string
  dosage: string
  tablet_count: string
  scheduled_time: string
  time: string
  start_date: string
  end_date: string
  frequency: MedicationFrequency | string
  selected_days: string
  instructions: string
  notes: string
  reminder_enabled: boolean
  is_active: boolean
  is_taken: boolean
}

export interface MedicationDoseLogDto {
  id: string | number
  medication_id: string | number
  medication_name_snapshot: string
  dosage_snapshot: string
  tablet_count_snapshot: string
  instructions_snapshot: string
  scheduled_time_snapshot: string
  dose_date: string
  status: DoseStatus | string
  actual_taken_time: string | null
}

export interface MedicationListResponse extends BaseApiResponse {
  medications: MedicationDto[]
  dose_logs: MedicationDoseLogDto[]
  reminder_prefs: {
    reminders_enabled: boolean
  }
}

export interface MedicationHistoryResponse {
  success: boolean
  message?: string
  history: MedicationDoseLogDto[]
}

export interface NotificationDto {
  id: string
  title: string
  description: string
  time_text: string
  tag_text: string
  tag_type: 'EMERGENCY' | 'DELIVERED' | 'NEW_REPORT' | 'SAFE' | string
  is_read: boolean
  created_at?: string
}

export interface NotificationsListResponse extends BaseApiResponse {
  notifications: NotificationDto[]
}

export interface EmergencyContactDto {
  id: string
  contact_name: string
  country_code: string
  phone_number: string
  full_phone: string
  relationship: string
  is_primary: boolean
  created_at?: string
  updated_at?: string
}

export interface ContactsFetchResponse extends BaseApiResponse {
  contacts: EmergencyContactDto[]
}

export interface ContactDeliveryDto {
  contact_id: string
  contact_name: string
  contact_phone: string
  channel: string
  status: string
  provider_response: string
}

export interface SendSosResponse extends BaseApiResponse {
  delivery_status: string
  delivered_count?: number
  total_contacts?: number
  sos_alert_id?: string
  cooldown_remaining?: number
  timestamp?: string
  location_text?: string
  deliveries?: ContactDeliveryDto[]
}

export interface SosHistoryRecordDto {
  id: string
  user_name: string
  message: string
  location_text: string
  total_contacts: number
  delivered_count: number
  failed_count: number
  delivery_status: string
  provider_summary: string
  created_at: string
}

export interface SosHistoryResponse extends BaseApiResponse {
  sos_history: SosHistoryRecordDto[]
}

