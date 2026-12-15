import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  cctvService,
  dashboardService,
  fallService,
  medicationService,
  notificationsService,
  profileService,
  sosService,
  type NormalizedCctvCamera,
  type NormalizedFallRecord,
  type NormalizedUserProfile,
} from '../services'
import type {
  CctvServiceStatusResponse,
  DashboardUpdatePayload,
  DashboardVitalsDto,
  DoseStatus,
  EmergencyContactDto,
  MedicationDoseLogDto,
  MedicationDto,
  NotificationDto,
  SendSosResponse,
  SosHistoryRecordDto,
} from '../types/backend.types'
import { getApiErrorMessage } from '../utils'
import { useAuth } from './useAuth'
import { useToast } from './useToast'

export interface DashboardDataset {
  profile: NormalizedUserProfile | null
  vitals: DashboardVitalsDto | null
  falls: NormalizedFallRecord[]
  medications: MedicationDto[]
  doseLogs: MedicationDoseLogDto[]
  cameras: NormalizedCctvCamera[]
  cctvServiceStatus: CctvServiceStatusResponse | null
  notifications: NotificationDto[]
  contacts: EmergencyContactDto[]
  sosHistory: SosHistoryRecordDto[]
}

const EMPTY_DATASET: DashboardDataset = {
  profile: null,
  vitals: null,
  falls: [],
  medications: [],
  doseLogs: [],
  cameras: [],
  cctvServiceStatus: null,
  notifications: [],
  contacts: [],
  sosHistory: [],
}

interface DashboardFetchOutcome {
  dataset: DashboardDataset
  failedSources: string[]
  fetchedAtMs: number
}

const CACHE_TTL_MS = 25_000
const dashboardCache = new Map<string, DashboardFetchOutcome>()
const inFlightRequests = new Map<string, Promise<DashboardFetchOutcome>>()
const summaryListeners = new Set<(email: string, outcome: DashboardFetchOutcome) => void>()

export function subscribeDashboardUpdates(
  listener: (email: string, outcome: DashboardFetchOutcome) => void,
): () => void {
  summaryListeners.add(listener)
  return () => {
    summaryListeners.delete(listener)
  }
}

export function getCachedDashboardOutcome(email: string): DashboardFetchOutcome | null {
  const key = email.trim().toLowerCase()
  return dashboardCache.get(key) ?? null
}

export function clearDashboardCache(email?: string): void {
  if (email) {
    const key = email.trim().toLowerCase()
    dashboardCache.delete(key)
    inFlightRequests.delete(key)
  } else {
    dashboardCache.clear()
    inFlightRequests.clear()
  }
}

export async function fetchDashboardOutcome(
  email: string,
  options: { force?: boolean } = {},
): Promise<DashboardFetchOutcome> {
  const key = email.trim().toLowerCase()
  const cached = dashboardCache.get(key)

  if (!options.force && cached && Date.now() - cached.fetchedAtMs < CACHE_TTL_MS) {
    return cached
  }

  const existingFlight = inFlightRequests.get(key)
  if (!options.force && existingFlight) {
    return existingFlight
  }

  const requestPromise = (async (): Promise<DashboardFetchOutcome> => {
    const [
      profileRes,
      vitalsRes,
      fallsRes,
      medsRes,
      camerasRes,
      serviceRes,
      notificationsRes,
      contactsRes,
      sosHistoryRes,
    ] = await Promise.allSettled([
      profileService.fetchProfile(email),
      dashboardService.fetchVitals(email),
      fallService.listHistory(email),
      medicationService.listMedications(email),
      cctvService.listCameras(email),
      cctvService.checkServiceStatus(),
      notificationsService.listNotifications(email),
      sosService.listContacts(email),
      sosService.listSosHistory(email),
    ])

    const errors: string[] = []
    const collect = <T,>(res: PromiseSettledResult<T>, label: string, fallback: T): T => {
      if (res.status === 'fulfilled') return res.value
      errors.push(`${label}: ${getApiErrorMessage(res.reason, 'Unavailable')}`)
      return fallback
    }

    const medsPayload = collect(medsRes, 'Medications', {
      success: false,
      message: '',
      medications: [],
      dose_logs: [],
      reminder_prefs: { reminders_enabled: true },
    })

    const outcome: DashboardFetchOutcome = {
      dataset: {
        profile: collect(profileRes, 'Profile', null),
        vitals: collect(vitalsRes, 'Dashboard Vitals', null),
        falls: collect(fallsRes, 'Fall History', []),
        medications: medsPayload.medications ?? [],
        doseLogs: medsPayload.dose_logs ?? [],
        cameras: collect(camerasRes, 'CCTV Cameras', []),
        cctvServiceStatus: collect(serviceRes, 'AI Monitoring Service', null),
        notifications: collect(notificationsRes, 'Notifications', []),
        contacts: collect(contactsRes, 'Emergency Contacts', []),
        sosHistory: collect(sosHistoryRes, 'SOS History', []),
      },
      failedSources: errors,
      fetchedAtMs: Date.now(),
    }

    dashboardCache.set(key, outcome)
    summaryListeners.forEach((cb) => cb(key, outcome))
    return outcome
  })().finally(() => {
    inFlightRequests.delete(key)
  })

  inFlightRequests.set(key, requestPromise)
  return requestPromise
}

export function getTodayIsoDate(): string {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function isActiveFallIncident(record: NormalizedFallRecord): boolean {
  const status = (record.status || '').trim().toLowerCase()
  return (
    record.is_red_dot ||
    status === 'active' ||
    status === 'detected' ||
    status === 'pending' ||
    status === 'unacknowledged' ||
    status === 'emergency'
  )
}

export function useDashboardData() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const initialCached = email ? getCachedDashboardOutcome(email) : null
  const [dataset, setDataset] = useState<DashboardDataset>(
    () => initialCached?.dataset ?? EMPTY_DATASET,
  )
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email && !initialCached))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [failedSources, setFailedSources] = useState<string[]>(
    () => initialCached?.failedSources ?? [],
  )
  const [lastUpdatedAt, setLastUpdatedAt] = useState<Date | null>(() =>
    initialCached ? new Date(initialCached.fetchedAtMs) : null,
  )
  const [sosCooldownSeconds, setSosCooldownSeconds] = useState(0)
  const mountedRef = useRef(true)

  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
    }
  }, [])

  const loadAll = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) {
        if (mountedRef.current) {
          setDataset(EMPTY_DATASET)
          setIsLoading(false)
        }
        return
      }

      const cached = getCachedDashboardOutcome(email)
      if (mode === 'initial' && !cached) {
        setIsLoading(true)
      } else if (mode === 'refresh') {
        setIsRefreshing(true)
      }

      const outcome = await fetchDashboardOutcome(email, { force: mode === 'refresh' })
      if (!mountedRef.current) return

      setDataset(outcome.dataset)
      setFailedSources(outcome.failedSources)
      setLastUpdatedAt(new Date(outcome.fetchedAtMs))
      setIsLoading(false)
      setIsRefreshing(false)
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadAll('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadAll])

  useEffect(() => {
    if (sosCooldownSeconds <= 0) return
    const timer = window.setInterval(() => {
      setSosCooldownSeconds((prev) => Math.max(0, prev - 1))
    }, 1000)
    return () => window.clearInterval(timer)
  }, [sosCooldownSeconds])

  const updateVitals = useCallback(
    async (partial: Omit<DashboardUpdatePayload, 'email'>) => {
      if (!email) return
      const current = dataset.vitals
      const payload: DashboardUpdatePayload = {
        email,
        safety_status: partial.safety_status ?? current?.safety_status ?? 'Safe',
        safety_headline:
          partial.safety_headline ?? current?.safety_headline ?? 'All is well at home.',
        safety_subtext:
          partial.safety_subtext ??
          current?.safety_subtext ??
          'Monitoring is active. Your care circle is connected and ready.',
        monitoring_active: partial.monitoring_active ?? (current?.monitoring_active ? 1 : 0),
        connected_device:
          partial.connected_device ?? current?.connected_device ?? 'Smart Watch Series 9',
        heart_rate: partial.heart_rate ?? current?.heart_rate ?? '72',
        heart_rate_status:
          partial.heart_rate_status ?? current?.heart_rate_status ?? 'Within your usual range',
        heart_rate_time: partial.heart_rate_time ?? current?.heart_rate_time ?? 'Just now',
        blood_oxygen: partial.blood_oxygen ?? current?.blood_oxygen ?? '98',
        blood_oxygen_status:
          partial.blood_oxygen_status ?? current?.blood_oxygen_status ?? 'Updated just now',
      }

      await dashboardService.updateVitals(payload)
      await loadAll('refresh')
      showToast({
        variant: 'success',
        title: 'Status synced',
        description: 'Dashboard readings updated in MySQL.',
      })
    },
    [email, dataset.vitals, loadAll, showToast],
  )

  const logMedicationDose = useCallback(
    async (medication: MedicationDto, nextStatus: DoseStatus) => {
      if (!email) return
      const now = new Date()
      const actualTime = now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
      await medicationService.setDoseStatus({
        email,
        medication_id: medication.id,
        dose_date: getTodayIsoDate(),
        status: nextStatus,
        actual_taken_time: nextStatus === 'TAKEN' ? actualTime : '',
        medication_name: medication.name,
        dosage: medication.dosage,
        tablet_count: medication.tablet_count || '1 tablet',
        instructions: medication.instructions,
        scheduled_time: medication.scheduled_time || medication.time,
      })
      await loadAll('refresh')
      showToast({
        variant: nextStatus === 'TAKEN' ? 'success' : 'info',
        title: nextStatus === 'TAKEN' ? 'Dose recorded' : 'Dose updated',
        description: `${medication.name} marked as ${nextStatus.toLowerCase()}.`,
      })
    },
    [email, loadAll, showToast],
  )

  const handleFallAction = useCallback(
    async (
      action: 'acknowledge' | 'resolve' | 'dismiss',
      record: NormalizedFallRecord,
      notes?: string,
    ) => {
      if (!email) return
      const actor = dataset.profile?.fullname || user?.fullname || 'Caregiver'
      if (action === 'acknowledge') {
        await fallService.acknowledgeEvent({
          email,
          id: record.id,
          incident_id: record.incident_id,
          acknowledged_by: actor,
        })
      } else if (action === 'resolve') {
        await fallService.resolveEvent({
          email,
          id: record.id,
          incident_id: record.incident_id,
          resolved_by: actor,
          resolution_notes: notes || 'Verified safe via Safe Fall dashboard.',
        })
      } else {
        await fallService.dismissEvent({
          email,
          id: record.id,
          incident_id: record.incident_id,
          resolution_notes: notes || 'Dismissed from dashboard review.',
        })
      }

      await loadAll('refresh')
      showToast({
        variant: 'success',
        title: `Incident ${action === 'acknowledge' ? 'acknowledged' : action === 'resolve' ? 'resolved' : 'dismissed'}`,
        description: `${record.location || 'Room'} incident updated.`,
      })
    },
    [email, dataset.profile?.fullname, user?.fullname, loadAll, showToast],
  )

  const markNotificationRead = useCallback(
    async (id: string) => {
      if (!email) return
      await notificationsService.markAsRead(id, email)
      await loadAll('refresh')
    },
    [email, loadAll],
  )

  const markAllNotificationsRead = useCallback(async () => {
    if (!email) return
    await notificationsService.markAllAsRead(email)
    await loadAll('refresh')
    showToast({
      variant: 'success',
      title: 'Notifications cleared',
      description: 'All notifications marked as read.',
    })
  }, [email, loadAll, showToast])

  const dispatchSosAlert = useCallback(
    async (params: {
      message?: string
      latitude?: number | null
      longitude?: number | null
      locationText?: string
    }): Promise<SendSosResponse | null> => {
      if (!email) return null
      const userName = dataset.profile?.fullname || user?.fullname || email
      const res = await sosService.sendSosAlert({
        email,
        user_name: userName,
        message: params.message,
        latitude: params.latitude,
        longitude: params.longitude,
        location_text: params.locationText,
      })
      if (typeof res.cooldown_remaining === 'number' && res.cooldown_remaining > 0) {
        setSosCooldownSeconds(res.cooldown_remaining)
      } else if (res.success) {
        setSosCooldownSeconds(30)
      }
      await loadAll('refresh')
      return res
    },
    [email, dataset.profile?.fullname, user?.fullname, loadAll],
  )

  const computed = useMemo(() => {
    const today = getTodayIsoDate()
    const unreadNotifications = dataset.notifications.filter((n) => !n.is_read)
    const activeFalls = dataset.falls.filter(isActiveFallIncident)
    const connectedCameras = dataset.cameras.filter(
      (c) => (c.connection_status || '').toUpperCase() === 'CONNECTED',
    )

    const todayTakenIds = new Set(
      dataset.doseLogs
        .filter((log) => log.dose_date === today && (log.status || '').toUpperCase() === 'TAKEN')
        .map((log) => String(log.medication_id)),
    )

    const medicationsWithTodayStatus = dataset.medications.map((med) => ({
      medication: med,
      isTakenToday: todayTakenIds.has(String(med.id)) || Boolean(med.is_taken),
    }))

    const takenTodayCount = medicationsWithTodayStatus.filter((m) => m.isTakenToday).length
    const totalMedicationsCount = dataset.medications.length
    const primaryContact =
      dataset.contacts.find((c) => c.is_primary) ?? dataset.contacts[0] ?? null

    return {
      unreadNotificationsCount: unreadNotifications.length,
      activeFalls,
      connectedCamerasCount: connectedCameras.length,
      medicationsWithTodayStatus,
      takenTodayCount,
      totalMedicationsCount,
      primaryContact,
    }
  }, [dataset])

  return {
    user,
    dataset,
    computed,
    isLoading,
    isRefreshing,
    failedSources,
    lastUpdatedAt,
    sosCooldownSeconds,
    refresh: () => loadAll('refresh'),
    updateVitals,
    logMedicationDose,
    handleFallAction,
    markNotificationRead,
    markAllNotificationsRead,
    dispatchSosAlert,
  }
}
