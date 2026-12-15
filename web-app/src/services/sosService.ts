import type {
  BaseApiResponse,
  ContactsFetchResponse,
  EmergencyContactDto,
  SendSosResponse,
  SosHistoryRecordDto,
  SosHistoryResponse,
} from '../types/backend.types'
import { apiClient, assertApiSuccess } from './apiClient'

export const sosService = {
  async listContacts(email: string): Promise<EmergencyContactDto[]> {
    const { data } = await apiClient.get<ContactsFetchResponse>('/sos/contacts_fetch.php', {
      params: { email: email.trim() },
    })
    assertApiSuccess(data, 'Failed to fetch emergency contacts.')
    return data.contacts ?? []
  },

  async addContact(payload: {
    email: string
    contact_name: string
    country_code?: string
    phone_number: string
    relationship?: string
    is_primary?: boolean
  }): Promise<BaseApiResponse & { id?: string }> {
    const { data } = await apiClient.post<BaseApiResponse & { id?: string }>(
      '/sos/contacts_add.php',
      {
        email: payload.email.trim(),
        contact_name: payload.contact_name.trim(),
        country_code: payload.country_code?.trim() || '+91',
        phone_number: payload.phone_number.trim(),
        relationship: payload.relationship?.trim() || 'Family',
        is_primary: payload.is_primary ? 1 : 0,
      },
    )
    return assertApiSuccess(data, 'Failed to add emergency contact.')
  },

  async updateContact(payload: {
    id: number | string
    email: string
    contact_name: string
    country_code?: string
    phone_number: string
    relationship?: string
    is_primary?: boolean
  }): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/sos/contacts_update.php', {
      id: Number(payload.id),
      email: payload.email.trim(),
      contact_name: payload.contact_name.trim(),
      country_code: payload.country_code?.trim() || '+91',
      phone_number: payload.phone_number.trim(),
      relationship: payload.relationship?.trim() || 'Family',
      is_primary: payload.is_primary ? 1 : 0,
    })
    return assertApiSuccess(data, 'Failed to update emergency contact.')
  },

  async deleteContact(id: number | string, email: string): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/sos/contacts_delete.php', {
      id: Number(id),
      email: email.trim(),
    })
    return assertApiSuccess(data, 'Failed to delete emergency contact.')
  },

  async sendSosAlert(payload: {
    email: string
    user_name?: string
    message?: string
    latitude?: number | null
    longitude?: number | null
    location_text?: string
  }): Promise<SendSosResponse> {
    // send_sos.php returns delivery_status ('NO_CONTACTS' | 'NOT_CONFIGURED' | etc.) with HTTP 200
    const { data } = await apiClient.post<SendSosResponse>('/sos/send_sos.php', {
      ...payload,
      email: payload.email.trim(),
    })
    return data
  },

  async listSosHistory(email: string): Promise<SosHistoryRecordDto[]> {
    const { data } = await apiClient.get<SosHistoryResponse>('/sos/sos_history.php', {
      params: { email: email.trim() },
    })
    assertApiSuccess(data, 'Failed to fetch SOS alert history.')
    return data.sos_history ?? []
  },
}

