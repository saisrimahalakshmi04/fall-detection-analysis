import type {
  AddCameraPayload,
  AddCameraResponse,
  BaseApiResponse,
  CamerasListResponse,
  CctvCameraDto,
  CctvServiceStatusResponse,
  TestCameraPayload,
  TestCameraResponse,
  UpdateCameraPayload,
  UpdateCameraStatusPayload,
} from '../types/backend.types'
import {
  resolveCctvHlsUrl,
  resolveCctvMjpegUrl,
  resolveCctvSnapshotUrl,
} from '../utils/mediaUrl'
import { apiClient, ApiError, assertApiSuccess } from './apiClient'

export interface NormalizedCctvCamera extends CctvCameraDto {
  mjpegStreamUrl: string
  snapshotUrl: string
  hlsProxyUrl: string
}

function normalizeCamera(dto: CctvCameraDto): NormalizedCctvCamera {
  return {
    ...dto,
    mjpegStreamUrl: resolveCctvMjpegUrl(dto.id),
    snapshotUrl: resolveCctvSnapshotUrl(dto.id),
    hlsProxyUrl: resolveCctvHlsUrl(dto.id),
  }
}

export const cctvService = {
  async listCameras(email: string): Promise<NormalizedCctvCamera[]> {
    const { data } = await apiClient.get<CamerasListResponse>('/cctv/cameras_list.php', {
      params: { email: email.trim() },
    })
    assertApiSuccess(data, 'Failed to load CCTV cameras.')
    return (data.cameras ?? []).map(normalizeCamera)
  },

  async addCamera(payload: AddCameraPayload): Promise<AddCameraResponse> {
    const { data } = await apiClient.post<AddCameraResponse>('/cctv/cameras_add.php', {
      ...payload,
      email: payload.email.trim(),
      port: payload.port ?? 554,
      stream_type: payload.stream_type ?? 'RTSP',
    })
    return assertApiSuccess(data, 'Failed to add CCTV camera.')
  },

  async updateCamera(payload: UpdateCameraPayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/cctv/cameras_update.php', {
      ...payload,
      email: payload.email.trim(),
      port: payload.port ?? 554,
    })
    return assertApiSuccess(data, 'Failed to update CCTV camera.')
  },

  async deleteCamera(id: number | string, email: string): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/cctv/cameras_delete.php', {
      id: Number(id),
      email: email.trim(),
    })
    return assertApiSuccess(data, 'Failed to delete CCTV camera.')
  },

  async testConnection(payload: TestCameraPayload): Promise<TestCameraResponse> {
    // test_connection.php intentionally returns HTTP 200 with diagnostic fields even when success=false
    const { data } = await apiClient.post<TestCameraResponse>('/cctv/test_connection.php', {
      ...payload,
      email: payload.email.trim(),
      port: payload.port ?? 554,
    })
    return data
  },

  async checkServiceStatus(): Promise<CctvServiceStatusResponse> {
    try {
      const { data } = await apiClient.get<CctvServiceStatusResponse>('/cctv/service_status.php', {
        timeout: 4500,
      })
      return data
    } catch (err) {
      if (err instanceof ApiError && err.status === 503 && err.data && typeof err.data === 'object') {
        return err.data as CctvServiceStatusResponse
      }
      if (err instanceof ApiError && err.isServiceUnavailable) {
        return {
          success: false,
          message: err.message,
          service_online: false,
          status: 'OFFLINE',
          error: err.message,
        }
      }
      throw err
    }
  },

  async updateCameraStatus(payload: UpdateCameraStatusPayload): Promise<BaseApiResponse> {
    const { data } = await apiClient.post<BaseApiResponse>('/cctv/update_status.php', payload)
    return assertApiSuccess(data, 'Failed to update camera status.')
  },

  resolveMjpegUrl: resolveCctvMjpegUrl,
  resolveSnapshotUrl: resolveCctvSnapshotUrl,
  resolveHlsUrl: resolveCctvHlsUrl,
}

