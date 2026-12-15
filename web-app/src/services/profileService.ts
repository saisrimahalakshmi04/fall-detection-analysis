import type {
  BaseApiResponse,
  ProfileAddMetricsPayload,
  ProfileEditPayload,
  ProfileFetchResponse,
  UserProfileDto,
} from '../types/backend.types'
import { resolveBackendMediaUrl } from '../utils/mediaUrl'
import { apiClient, ApiError, assertApiSuccess } from './apiClient'

export interface NormalizedUserProfile extends UserProfileDto {
  resolvedPhotoUrl: string | null
}

function normalizeProfile(dto: UserProfileDto): NormalizedUserProfile {
  return {
    ...dto,
    resolvedPhotoUrl: resolveBackendMediaUrl(dto.profile_photo),
  }
}

export const profileService = {
  async fetchProfile(email: string): Promise<NormalizedUserProfile | null> {
    try {
      const { data } = await apiClient.post<ProfileFetchResponse>('/profile/profile_fetch.php', {
        email: email.trim(),
      })
      if (!data.success || !data.profile) return null
      return normalizeProfile(data.profile)
    } catch (err) {
      if (err instanceof ApiError && err.status === 404) {
        return null
      }
      throw err
    }
  },

  async editProfile(payload: ProfileEditPayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/profile/profile_edit.php', {
      email: payload.email.trim(),
      fullname: payload.fullname?.trim() ?? '',
      phone: payload.phone?.trim() ?? '',
      dob: payload.dob?.trim() ?? '',
      gender: payload.gender?.trim() ?? '',
      home_address: payload.home_address?.trim() ?? '',
      profile_photo: payload.profile_photo?.trim() ?? '',
    })
    return assertApiSuccess(data, 'Failed to update profile.')
  },

  async addHealthMetrics(payload: ProfileAddMetricsPayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/profile/profile_add.php', {
      email: payload.email.trim(),
      age: payload.age,
      gender: payload.gender,
      height: payload.height,
      weight: payload.weight,
    })
    return assertApiSuccess(data, 'Failed to save health metrics.')
  },
}

