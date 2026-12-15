import type {
  BaseApiResponse,
  DashboardFetchResponse,
  DashboardUpdatePayload,
  DashboardVitalsDto,
} from '../types/backend.types'
import { apiClient, assertApiSuccess } from './apiClient'

export const dashboardService = {
  async fetchVitals(email: string): Promise<DashboardVitalsDto | null> {
    const { data } = await apiClient.get<DashboardFetchResponse>('/dashboard/dashboard_fetch.php', {
      params: { email: email.trim() },
    })
    assertApiSuccess(data, 'Failed to fetch dashboard vitals.')
    return data.vitals
  },

  async updateVitals(payload: DashboardUpdatePayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/dashboard/dashboard_update.php', {
      ...payload,
      email: payload.email.trim(),
    })
    return assertApiSuccess(data, 'Failed to update dashboard vitals.')
  },
}

