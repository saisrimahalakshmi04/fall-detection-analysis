export function getInitials(name: string, fallback = 'SF'): string {
  const parts = name
    .trim()
    .split(/\s+/)
    .filter(Boolean)
  if (parts.length === 0) return fallback
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase()
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase()
}

export function isAndroidLocalUri(uri?: string | null): boolean {
  if (!uri) return false
  return uri.startsWith('file://') || uri.startsWith('content://')
}

export function formatRoleLabel(role: 'PATIENT' | 'CAREGIVER'): string {
  return role === 'CAREGIVER' ? 'Caregiver' : 'Patient'
}

