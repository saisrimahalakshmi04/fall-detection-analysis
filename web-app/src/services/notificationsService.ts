import type {
  BaseApiResponse,
  NotificationDto,
  NotificationsListResponse,
} from '../types/backend.types'
import { apiClient, assertApiSuccess } from './apiClient'

export const notificationsService = {
  async listNotifications(email: string): Promise<NotificationDto[]> {
    const { data } = await apiClient.get<NotificationsListResponse>(
      '/notifications/notifications_list.php',
      {
        params: { email: email.trim() },
      },
    )
    assertApiSuccess(data, 'Failed to load notifications.')
    return data.notifications ?? []
  },

  async markAsRead(id: number | string, email: string): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>(
      '/notifications/notifications_action.php',
      {
        action: 'mark_read',
        id: Number(id),
        email: email.trim(),
      },
    )
    return assertApiSuccess(data, 'Failed to mark notification as read.')
  },

  async markAllAsRead(email: string): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>(
      '/notifications/notifications_action.php',
      {
        action: 'mark_all_read',
        email: email.trim(),
      },
    )
    return assertApiSuccess(data, 'Failed to mark notifications as read.')
  },

  async addNotification(payload: {
    email: string
    title: string
    description?: string
    time_text?: string
    tag_text?: string
    tag_type?: 'EMERGENCY' | 'DELIVERED' | 'NEW_REPORT' | 'SAFE'
  }): Promise<BaseApiResponse & { id?: string }> {
    const { data } = await apiClient.post<BaseApiResponse & { id?: string }>(
      '/notifications/notifications_action.php',
      {
        ...payload,
        action: 'add',
        email: payload.email.trim(),
      },
    )
    return assertApiSuccess(data, 'Failed to create notification.')
  },

  async deleteNotification(id: number | string, email: string): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>(
      '/notifications/notifications_action.php',
      {
        action: 'delete',
        id: Number(id),
        email: email.trim(),
      },
    )
    return assertApiSuccess(data, 'Failed to delete notification.')
  },
}

