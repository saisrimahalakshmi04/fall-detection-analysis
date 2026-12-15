import {
  CheckCircle2,
  Compass,
  MapPin,
  RefreshCw,
  Shield,
  ShieldAlert,
  ShieldCheck,
} from 'lucide-react'
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  Input,
  PageHeader,
  ToggleSwitch,
} from '../../components'
import { clearDashboardCache, fetchDashboardOutcome, useAuth, useToast } from '../../hooks'
import { notificationsService } from '../../services'
import { getApiErrorMessage } from '../../utils'

interface SafeZoneConfigLocal {
  zoneName: string
  centerLat: number
  centerLng: number
  radiusMeters: number
  enabled: boolean
  updatedAt: string
}

interface SafeZoneLogEntry {
  id: string
  status: 'SAFE' | 'OUTSIDE_SAFE_ZONE'
  distanceMeters: number
  timestamp: string
}

function haversineDistanceMeters(
  lat1: number,
  lon1: number,
  lat2: number,
  lon2: number,
): number {
  const R = 6371000
  const toRad = (deg: number) => (deg * Math.PI) / 180
  const dLat = toRad(lat2 - lat1)
  const dLon = toRad(lon2 - lon1)
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2)
  return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

function loadStoredConfig(storageKey: string): SafeZoneConfigLocal | null {
  try {
    const raw = window.localStorage.getItem(storageKey)
    if (!raw) return null
    return JSON.parse(raw) as SafeZoneConfigLocal
  } catch {
    return null
  }
}

export function SafeZonePage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''
  const storageKey = `safe_fall_safezone_v1_${email}`

  const [savedConfig, setSavedConfig] = useState<SafeZoneConfigLocal | null>(() =>
    email ? loadStoredConfig(`safe_fall_safezone_v1_${email}`) : null,
  )
  const [zoneName, setZoneName] = useState(savedConfig?.zoneName ?? 'Home Safe Zone')
  const [centerLatInput, setCenterLatInput] = useState(
    savedConfig ? String(savedConfig.centerLat) : '',
  )
  const [centerLngInput, setCenterLngInput] = useState(
    savedConfig ? String(savedConfig.centerLng) : '',
  )
  const [radiusMeters, setRadiusMeters] = useState(savedConfig?.radiusMeters ?? 250)
  const [enabled, setEnabled] = useState(savedConfig?.enabled ?? true)

  const [currentCoords, setCurrentCoords] = useState<{ lat: number; lng: number } | null>(null)
  const [gpsError, setGpsError] = useState<string | null>(null)
  const [isLocating, setIsLocating] = useState(false)
  const [events, setEvents] = useState<SafeZoneLogEntry[]>([])

  const checkCurrentPosition = useCallback((fillCenterIfEmpty = false) => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setGpsError('Browser Geolocation is unavailable.')
      return
    }
    setIsLocating(true)
    setGpsError(null)
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = Number(pos.coords.latitude.toFixed(6))
        const lng = Number(pos.coords.longitude.toFixed(6))
        setCurrentCoords({ lat, lng })
        if (fillCenterIfEmpty) {
          setCenterLatInput(String(lat))
          setCenterLngInput(String(lng))
        }
        setIsLocating(false)
      },
      (err) => {
        setGpsError(err.message || 'Location permission required to check distance.')
        setIsLocating(false)
      },
      { enableHighAccuracy: true, timeout: 8000 },
    )
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      checkCurrentPosition(false)
    }, 0)
    return () => window.clearTimeout(timer)
  }, [checkCurrentPosition])

  const evaluation = useMemo(() => {
    if (!savedConfig) {
      return { status: 'UNCONFIGURED' as const, distanceMeters: null }
    }
    if (!savedConfig.enabled) {
      return { status: 'DISABLED' as const, distanceMeters: null }
    }
    if (!currentCoords) {
      return { status: 'WAITING_GPS' as const, distanceMeters: null }
    }
    const distance = Math.round(
      haversineDistanceMeters(
        savedConfig.centerLat,
        savedConfig.centerLng,
        currentCoords.lat,
        currentCoords.lng,
      ),
    )
    return {
      status:
        distance <= savedConfig.radiusMeters ? ('SAFE' as const) : ('OUTSIDE_SAFE_ZONE' as const),
      distanceMeters: distance,
    }
  }, [savedConfig, currentCoords])

  const handleSaveZone = async (e: FormEvent) => {
    e.preventDefault()
    const lat = Number(centerLatInput)
    const lng = Number(centerLngInput)
    if (!Number.isFinite(lat) || !Number.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
      showToast({
        variant: 'warning',
        title: 'Invalid coordinates',
        description: 'Use "Set Center to Current GPS" or enter valid latitude & longitude values.',
      })
      return
    }

    const nextConfig: SafeZoneConfigLocal = {
      zoneName: zoneName.trim() || 'Home Safe Zone',
      centerLat: lat,
      centerLng: lng,
      radiusMeters,
      enabled,
      updatedAt: new Date().toLocaleTimeString(),
    }

    try {
      window.localStorage.setItem(storageKey, JSON.stringify(nextConfig))
    } catch {
      // Ignore storage error
    }
    setSavedConfig(nextConfig)

    if (currentCoords) {
      const dist = Math.round(
        haversineDistanceMeters(lat, lng, currentCoords.lat, currentCoords.lng),
      )
      const nextStatus = dist <= radiusMeters ? 'SAFE' : 'OUTSIDE_SAFE_ZONE'
      setEvents((prev) => [
        {
          id: `${Date.now()}`,
          status: nextStatus,
          distanceMeters: dist,
          timestamp: new Date().toLocaleTimeString(),
        },
        ...prev.slice(0, 9),
      ])

      if (enabled && nextStatus === 'OUTSIDE_SAFE_ZONE' && email) {
        try {
          await notificationsService.addNotification({
            email,
            title: `Safe Zone Exit · ${nextConfig.zoneName}`,
            description: `Current position is ${dist}m from zone center (radius ${radiusMeters}m).`,
            time_text: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
            tag_text: 'Safe Zone',
            tag_type: 'EMERGENCY',
          })
          clearDashboardCache(email)
          void fetchDashboardOutcome(email, { force: true })
        } catch (err) {
          showToast({
            variant: 'warning',
            title: 'Notification sync skipped',
            description: getApiErrorMessage(err, 'Could not log exit notification.'),
          })
        }
      }
    }

    showToast({
      variant: 'success',
      title: 'Safe Zone saved',
      description: `${nextConfig.zoneName} (${nextConfig.radiusMeters}m radius) updated.`,
    })
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Geofence Boundary"
        title="Safe Zone Monitoring"
        description="Configure a home boundary radius and verify distance using browser GPS."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isLocating}
              onClick={() => checkCurrentPosition(false)}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Check Position
            </Button>
            <Link to="/live-location">
              <Button variant="outline" leftIcon={<MapPin className="h-4 w-4" />}>
                Live GPS Map
              </Button>
            </Link>
          </>
        }
      />

      <AlertBanner
        variant="info"
        title="Browser Safe Zone Scope"
        message="Consistent with Android SafeZoneRepository (which stores geofence rules locally rather than in MySQL), your Safe Zone center & radius are saved per account in this browser. Live distance monitoring checks browser Geolocation while the app is open; background OS geofencing when closed requires the Android mobile app."
      />

      {gpsError && <AlertBanner variant="warning" message={gpsError} />}

      {/* Live Status Banner */}
      <Card
        padding="md"
        className={
          evaluation.status === 'OUTSIDE_SAFE_ZONE'
            ? 'border-[#FECACA] bg-[#FEF2F2]'
            : evaluation.status === 'SAFE'
              ? 'border-[#BBF7D0] bg-[#F0FDF4]'
              : 'border-[#E2ECF6] bg-white'
        }
      >
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div
              className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl text-white ${
                evaluation.status === 'OUTSIDE_SAFE_ZONE'
                  ? 'bg-[#DC2626]'
                  : evaluation.status === 'SAFE'
                    ? 'bg-[#16A34A]'
                    : 'bg-[#2563EB]'
              }`}
            >
              {evaluation.status === 'OUTSIDE_SAFE_ZONE' ? (
                <ShieldAlert className="h-5 w-5" />
              ) : evaluation.status === 'SAFE' ? (
                <ShieldCheck className="h-5 w-5" />
              ) : (
                <Shield className="h-5 w-5" />
              )}
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-base font-bold text-[#1E293B]">
                  {savedConfig?.zoneName || 'Safe Zone Not Configured'}
                </h2>
                <Badge
                  variant={
                    evaluation.status === 'SAFE'
                      ? 'safe'
                      : evaluation.status === 'OUTSIDE_SAFE_ZONE'
                        ? 'emergency'
                        : 'neutral'
                  }
                >
                  {evaluation.status.replace(/_/g, ' ')}
                </Badge>
              </div>
              <p className="text-xs text-[#475569]">
                {evaluation.distanceMeters !== null
                  ? `Measured ${evaluation.distanceMeters}m from center (allowed radius: ${savedConfig?.radiusMeters ?? radiusMeters}m).`
                  : 'Save a zone center and enable browser GPS to calculate live distance.'}
              </p>
            </div>
          </div>

          <ToggleSwitch
            checked={enabled}
            onChange={setEnabled}
            label="Zone alerts enabled"
          />
        </div>
      </Card>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Safe Zone Config Form */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Boundary Configuration"
            title="Center & Radius Settings"
            subtitle="Set your home zone coordinates and boundary radius"
          />

          <form onSubmit={handleSaveZone} className="mt-4 space-y-4">
            <Input
              label="Zone label"
              value={zoneName}
              onChange={(e) => setZoneName(e.target.value)}
              placeholder="Home Safe Zone"
              required
            />

            <div className="grid grid-cols-2 gap-3">
              <Input
                label="Center latitude"
                value={centerLatInput}
                onChange={(e) => setCenterLatInput(e.target.value)}
                placeholder="e.g. 13.0827"
                required
              />
              <Input
                label="Center longitude"
                value={centerLngInput}
                onChange={(e) => setCenterLngInput(e.target.value)}
                placeholder="e.g. 80.2707"
                required
              />
            </div>

            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                size="sm"
                variant="outline"
                isLoading={isLocating}
                onClick={() => checkCurrentPosition(true)}
                leftIcon={<Compass className="h-3.5 w-3.5" />}
              >
                Use Current GPS as Center
              </Button>
            </div>

            <div className="space-y-1.5">
              <div className="flex items-center justify-between text-xs font-semibold text-[#1E293B]">
                <span>Safe boundary radius</span>
                <span className="font-mono text-[#2563EB]">{radiusMeters} meters</span>
              </div>
              <input
                type="range"
                min={50}
                max={2000}
                step={50}
                value={radiusMeters}
                onChange={(e) => setRadiusMeters(Number(e.target.value))}
                className="w-full cursor-pointer accent-[#2563EB]"
              />
              <div className="flex justify-between text-[11px] text-[#64748B]">
                <span>50m (Home)</span>
                <span>500m (Block)</span>
                <span>2,000m (Neighborhood)</span>
              </div>
            </div>

            <Button type="submit" fullWidth size="lg" leftIcon={<CheckCircle2 className="h-4 w-4" />}>
              Save Safe Zone Configuration
            </Button>
          </form>
        </Card>

        {/* Zone Check Log */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Session Checks"
            title="Zone Boundary Checks"
            subtitle="Evaluations performed during this session"
          />
          {events.length === 0 ? (
            <p className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF] p-6 text-center text-xs text-[#64748B]">
              Save your Safe Zone or click Check Position to record a live boundary distance check.
            </p>
          ) : (
            <div className="mt-4 space-y-2.5">
              {events.map((ev) => (
                <div
                  key={ev.id}
                  className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 text-xs"
                >
                  <div>
                    <div className="font-bold text-[#1E293B]">
                      Distance: {ev.distanceMeters}m from center
                    </div>
                    <div className="text-[#64748B]">Checked at {ev.timestamp}</div>
                  </div>
                  <Badge variant={ev.status === 'SAFE' ? 'safe' : 'emergency'}>
                    {ev.status === 'SAFE' ? 'Inside Zone' : 'Outside Zone'}
                  </Badge>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  )
}

