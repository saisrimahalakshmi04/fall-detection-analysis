import type {
  FallActionAddPayload,
  FallActionResponse,
  FallHistoryResponse,
  FallRecordDto,
  UploadEvidenceResponse,
} from '../types/backend.types'
import { resolveBackendMediaUrl } from '../utils/mediaUrl'
import { apiClient, assertApiSuccess, postWithFormUpload } from './apiClient'

export interface NormalizedFallRecord extends FallRecordDto {
  resolvedPhotoUrl: string | null
  resolvedVideoUrl: string | null
}

function normalizeFallRecord(dto: FallRecordDto): NormalizedFallRecord {
  return {
    ...dto,
    resolvedPhotoUrl: resolveBackendMediaUrl(dto.photo_url),
    resolvedVideoUrl: resolveBackendMediaUrl(dto.video_url),
  }
}

export const fallService = {
  async listHistory(email: string): Promise<NormalizedFallRecord[]> {
    const { data } = await apiClient.get<FallHistoryResponse>('/fall/fall_history.php', {
      params: { email: email.trim() },
      headers: { 'Cache-Control': 'no-cache' },
    })
    assertApiSuccess(data, 'Failed to load fall history.')
    return (data.records ?? []).map(normalizeFallRecord)
  },

  async addIncident(payload: Omit<FallActionAddPayload, 'action'>): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      ...payload,
      action: 'add',
      email: payload.email.trim(),
    })
    return assertApiSuccess(data, 'Failed to record fall incident.')
  },

  async updateByIncidentId(payload: {
    email: string
    incident_id: string
    status?: string
    details?: string
    photo_url?: string
    video_url?: string
    recording_start_time?: string
    recording_end_time?: string
    recording_status?: string
    notification_status?: string
    gps_location?: string
  }): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      ...payload,
      action: 'update_by_incident',
      email: payload.email.trim(),
    })
    return assertApiSuccess(data, 'Failed to update incident.')
  },

  async editEvent(payload: {
    email: string
    id: number | string
    status: string
    details: string
    location: string
  }): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      action: 'edit',
      email: payload.email.trim(),
      id: Number(payload.id),
      status: payload.status,
      details: payload.details,
      location: payload.location,
    })
    return assertApiSuccess(data, 'Failed to edit incident.')
  },

  async acknowledgeEvent(payload: {
    email: string
    id?: number | string
    incident_id?: string
    acknowledged_by?: string
  }): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      action: 'acknowledge',
      email: payload.email.trim(),
      id: payload.id ? Number(payload.id) : 0,
      incident_id: payload.incident_id ?? '',
      acknowledged_by: payload.acknowledged_by ?? 'Caregiver',
    })
    return assertApiSuccess(data, 'Failed to acknowledge incident.')
  },

  async resolveEvent(payload: {
    email: string
    id?: number | string
    incident_id?: string
    resolved_by?: string
    resolution_notes?: string
  }): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      action: 'resolve',
      email: payload.email.trim(),
      id: payload.id ? Number(payload.id) : 0,
      incident_id: payload.incident_id ?? '',
      resolved_by: payload.resolved_by ?? 'Caregiver',
      resolution_notes: payload.resolution_notes ?? 'Incident confirmed resolved.',
    })
    return assertApiSuccess(data, 'Failed to resolve incident.')
  },

  async dismissEvent(payload: {
    email: string
    id?: number | string
    incident_id?: string
    resolution_notes?: string
  }): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      action: 'dismiss',
      email: payload.email.trim(),
      id: payload.id ? Number(payload.id) : 0,
      incident_id: payload.incident_id ?? '',
      resolution_notes: payload.resolution_notes ?? 'Dismissed by user/caregiver',
    })
    return assertApiSuccess(data, 'Failed to dismiss incident.')
  },

  async deleteEvent(payload: {
    email: string
    id?: number | string
    incident_id?: string
  }): Promise<FallActionResponse> {
    const { data } = await apiClient.post<FallActionResponse>('/fall/fall_action.php', {
      action: 'delete',
      email: payload.email.trim(),
      id: payload.id ? Number(payload.id) : 0,
      incident_id: payload.incident_id ?? '',
    })
    return assertApiSuccess(data, 'Failed to delete incident.')
  },

  async uploadEvidence(payload: {
    email: string
    incidentId: string
    mediaType: 'photo' | 'video'
    file: File | Blob
    fileName?: string
    onUploadProgress?: (percent: number) => void
  }): Promise<UploadEvidenceResponse & { resolvedUrl: string | null }> {
    const formData = new FormData()
    formData.append('email', payload.email.trim())
    formData.append('incident_id', payload.incidentId.trim())
    formData.append('media_type', payload.mediaType)
    if (payload.fileName) {
      formData.append('file', payload.file, payload.fileName)
    } else {
      formData.append('file', payload.file)
    }

    const res = await postWithFormUpload<UploadEvidenceResponse>(
      '/fall/upload_evidence.php',
      formData,
      {
        onUploadProgress: (progressEvent) => {
          if (payload.onUploadProgress && progressEvent.total) {
            const pct = Math.round((progressEvent.loaded * 100) / progressEvent.total)
            payload.onUploadProgress(pct)
          }
        },
      },
    )

    const verified = assertApiSuccess(res, 'Failed to upload incident evidence.')
    return {
      ...verified,
      resolvedUrl: resolveBackendMediaUrl(verified.relative_url),
    }
  },
}

