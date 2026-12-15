import type {
  BaseApiResponse,
  DoseStatus,
  MedicationDoseLogDto,
  MedicationFrequency,
  MedicationHistoryResponse,
  MedicationListResponse,
} from '../types/backend.types'
import { apiClient, ApiError, assertApiSuccess } from './apiClient'

export const medicationService = {
  async listMedications(email: string): Promise<MedicationListResponse> {
    const { data } = await apiClient.get<MedicationListResponse>('/medication/medication_list.php', {
      params: { email: email.trim() },
    })
    return assertApiSuccess(data, 'Failed to load medication schedule.')
  },

  async addMedication(payload: {
    email: string
    name: string
    dosage: string
    tablet_count?: string
    scheduled_time: string
    start_date?: string
    end_date?: string
    frequency?: MedicationFrequency
    selected_days?: string
    instructions?: string
    notes?: string
    reminder_enabled?: 0 | 1
  }): Promise<BaseApiResponse & { id?: string }> {
    const { data } = await apiClient.post<BaseApiResponse & { id?: string }>(
      '/medication/medication_save.php',
      {
        ...payload,
        action: 'add',
        email: payload.email.trim(),
      },
    )
    return assertApiSuccess(data, 'Failed to add medication.')
  },

  async editMedication(payload: {
    email: string
    id: number | string
    name: string
    dosage: string
    tablet_count?: string
    scheduled_time: string
    start_date?: string
    end_date?: string
    frequency?: MedicationFrequency
    selected_days?: string
    instructions?: string
    notes?: string
    reminder_enabled?: 0 | 1
  }): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/medication/medication_save.php', {
      ...payload,
      action: 'edit',
      id: Number(payload.id),
      email: payload.email.trim(),
    })
    return assertApiSuccess(data, 'Failed to update medication.')
  },

  async deleteMedication(id: number | string, email: string): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/medication/medication_save.php', {
      action: 'delete',
      id: Number(id),
      email: email.trim(),
    })
    return assertApiSuccess(data, 'Failed to delete medication.')
  },

  async setDoseStatus(payload: {
    email: string
    medication_id: number | string
    dose_date: string
    status: DoseStatus
    actual_taken_time?: string
    medication_name?: string
    dosage?: string
    tablet_count?: string
    instructions?: string
    scheduled_time?: string
  }): Promise<BaseApiResponse & { status?: string; actual_taken_time?: string }> {
    const { data } = await apiClient.post<
      BaseApiResponse & { status?: string; actual_taken_time?: string }
    >('/medication/medication_save.php', {
      action: 'set_dose_status',
      email: payload.email.trim(),
      id: Number(payload.medication_id),
      medication_id: Number(payload.medication_id),
      dose_date: payload.dose_date,
      status: payload.status,
      actual_taken_time: payload.actual_taken_time ?? '',
      medication_name: payload.medication_name ?? '',
      dosage: payload.dosage ?? '',
      tablet_count: payload.tablet_count ?? '1 tablet',
      instructions: payload.instructions ?? '',
      scheduled_time: payload.scheduled_time ?? '',
    })
    return assertApiSuccess(data, 'Failed to log dose status.')
  },

  async setReminderPrefs(email: string, remindersEnabled: boolean): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/medication/medication_save.php', {
      action: 'save_prefs',
      email: email.trim(),
      reminders_enabled: remindersEnabled ? 1 : 0,
    })
    return assertApiSuccess(data, 'Failed to save reminder preferences.')
  },

  async fetchHistory(params: {
    email: string
    start_date?: string
    end_date?: string
    status?: 'ALL' | 'TAKEN' | 'SKIPPED' | 'MISSED'
  }): Promise<MedicationDoseLogDto[]> {
    const { data } = await apiClient.get<MedicationHistoryResponse>(
      '/medication/medication_history.php',
      {
        params: {
          email: params.email.trim(),
          start_date: params.start_date ?? '',
          end_date: params.end_date ?? '',
          status: params.status ?? 'ALL',
        },
      },
    )
    if (!data.success) {
      throw new ApiError({
        message: data.message || 'Failed to load medication history.',
        status: 200,
        data,
      })
    }
    return data.history ?? []
  },
}

