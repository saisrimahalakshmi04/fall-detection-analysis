import { ENV } from './env'
import { isAndroidLocalUri } from './formatters'

function getCleanApiBase(): string {
  return ENV.API_BASE_URL.replace(/\/+$/, '')
}

/**
 * Resolves photo/video evidence URLs returned by the PHP backend or legacy database rows.
 * - Ignores Android local file:// or content:// URIs so browsers never fail on local device paths.
 * - Rewrites /fall_backend/... paths (whether localhost, 127.0.0.1, or ngrok) through ENV.API_BASE_URL
 *   so requests stay same-origin via Vite dev proxy and work reliably across environments.
 */
export function resolveBackendMediaUrl(rawUrl?: string | null): string | null {
  const trimmed = rawUrl?.trim() ?? ''
  if (!trimmed || isAndroidLocalUri(trimmed)) {
    return null
  }

  if (trimmed.startsWith('data:') || trimmed.startsWith('blob:')) {
    return trimmed
  }

  const base = getCleanApiBase()

  if (trimmed.startsWith('/')) {
    return `${base}${trimmed}`
  }

  const fallBackendMatch = trimmed.match(/\/fall_backend(\/.*)$/i)
  if (fallBackendMatch?.[1]) {
    return `${base}${fallBackendMatch[1]}`
  }

  if (/^https?:\/\//i.test(trimmed)) {
    return trimmed
  }

  return `${base}/${trimmed}`
}

export function resolveCctvMjpegUrl(cameraId: string | number): string {
  return `${getCleanApiBase()}/cctv/stream.php?cam=${encodeURIComponent(String(cameraId))}&type=mjpeg`
}

export function resolveCctvSnapshotUrl(cameraId: string | number, cacheBust?: number): string {
  const base = `${getCleanApiBase()}/cctv/stream.php?cam=${encodeURIComponent(String(cameraId))}&type=snapshot`
  return cacheBust ? `${base}&t=${cacheBust}` : base
}

export function resolveCctvHlsUrl(cameraId: string | number, file = 'index.m3u8'): string {
  return `${getCleanApiBase()}/cctv/stream.php?cam=${encodeURIComponent(String(cameraId))}&file=${encodeURIComponent(file)}`
}

