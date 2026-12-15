import {
  Compass,
  Copy,
  ExternalLink,
  Home,
  MapPin,
  Navigation,
  RefreshCw,
  Shield,
  Siren,
} from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  PageHeader,
} from '../../components'
import { useAuth, useToast } from '../../hooks'
import { profileService, sosService, type NormalizedUserProfile } from '../../services'
import type { EmergencyContactDto } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

interface GpsReading {
  latitude: number
  longitude: number
  accuracyMeters: number
  capturedAt: string
}

export function LiveLocationPage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [profile, setProfile] = useState<NormalizedUserProfile | null>(null)
  const [contacts, setContacts] = useState<EmergencyContactDto[]>([])
  const [gps, setGps] = useState<GpsReading | null>(null)
  const [gpsError, setGpsError] = useState<string | null>(null)
  const [isLocating, setIsLocating] = useState(false)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isSendingSos, setIsSendingSos] = useState(false)

  const requestBrowserGps = useCallback(() => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setGpsError('Browser Geolocation API is unavailable in this environment.')
      return
    }
    setIsLocating(true)
    setGpsError(null)
    navigator.geolocation.getCurrentPosition(
      (position) => {
        setGps({
          latitude: position.coords.latitude,
          longitude: position.coords.longitude,
          accuracyMeters: Math.round(position.coords.accuracy),
          capturedAt: new Date().toLocaleTimeString(),
        })
        setIsLocating(false)
      },
      (err) => {
        setGpsError(err.message || 'Location permission denied or unavailable.')
        setIsLocating(false)
      },
      { enableHighAccuracy: true, timeout: 8000 },
    )
  }, [])

  useEffect(() => {
    if (!email) return
    const timer = window.setTimeout(() => {
      void Promise.allSettled([
        profileService.fetchProfile(email),
        sosService.listContacts(email),
      ]).then(([pRes, cRes]) => {
        if (pRes.status === 'fulfilled') setProfile(pRes.value)
        if (cRes.status === 'fulfilled') setContacts(cRes.value)
        setIsLoading(false)
      })
      requestBrowserGps()
    }, 0)
    return () => window.clearTimeout(timer)
  }, [email, requestBrowserGps])

  const handleCopyCoords = async () => {
    if (!gps) return
    const text = `Safe Fall Location: ${gps.latitude.toFixed(6)}, ${gps.longitude.toFixed(6)} (https://www.google.com/maps?q=${gps.latitude},${gps.longitude})`
    try {
      await navigator.clipboard.writeText(text)
      showToast({
        variant: 'success',
        title: 'Coordinates copied',
        description: 'Location link copied to clipboard.',
      })
    } catch {
      showToast({
        variant: 'info',
        title: 'Coordinates',
        description: text,
      })
    }
  }

  const handleShareViaSos = async () => {
    if (!email || isSendingSos) return
    setIsSendingSos(true)
    try {
      const locationText = gps
        ? `Lat ${gps.latitude.toFixed(5)}, Lng ${gps.longitude.toFixed(5)}`
        : profile?.home_address || 'Web Live Location'
      const res = await sosService.sendSosAlert({
        email,
        user_name: profile?.fullname || user?.fullname || email,
        message: 'Live location update shared from Safe Fall web portal.',
        latitude: gps?.latitude ?? null,
        longitude: gps?.longitude ?? null,
        location_text: locationText,
      })
      showToast({
        variant: res.success ? 'success' : 'warning',
        title: `Location SOS: ${res.delivery_status}`,
        description: res.message,
      })
      navigate('/sos-confirmation', { state: { sosResult: res } })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'SOS share failed',
        description: getApiErrorMessage(err, 'Unable to share location via SOS.'),
      })
    } finally {
      setIsSendingSos(false)
    }
  }

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  const mapEmbedUrl = gps
    ? `https://www.openstreetmap.org/export/embed.html?bbox=${gps.longitude - 0.006},${gps.latitude - 0.006},${gps.longitude + 0.006},${gps.latitude + 0.006}&layer=mapnik&marker=${gps.latitude},${gps.longitude}`
    : null
  const googleMapsUrl = gps
    ? `https://www.google.com/maps?q=${gps.latitude},${gps.longitude}`
    : profile?.home_address
      ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(profile.home_address)}`
      : null

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="GPS & Responder Directions"
        title="Live GPS Location"
        description="Inspect real browser coordinates, open map directions, or share location with emergency contacts."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isLocating}
              onClick={requestBrowserGps}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh GPS
            </Button>
            <Link to="/safe-zone">
              <Button variant="primary" leftIcon={<Shield className="h-4 w-4" />}>
                Safe Zone Geofence
              </Button>
            </Link>
          </>
        }
      />

      {gpsError && (
        <AlertBanner
          variant="warning"
          title="Browser GPS unavailable"
          message={`${gpsError} Grant location access in your browser bar and click Refresh GPS.`}
        />
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Map Frame */}
        <Card padding="md" className="lg:col-span-7">
          <CardHeader
            eyebrow="Interactive Map"
            title={gps ? 'Current Browser Position' : 'Location Preview'}
            subtitle={
              gps
                ? `Updated at ${gps.capturedAt} · Accuracy ±${gps.accuracyMeters}m`
                : 'Waiting for browser GPS coordinates'
            }
            action={
              gps && (
                <Badge variant="safe" dot>
                  GPS Active
                </Badge>
              )
            }
          />

          <div className="mt-4 overflow-hidden rounded-2xl border border-[#E2ECF6] bg-[#F8FBFF]">
            {mapEmbedUrl ? (
              <iframe
                title="Live GPS Map"
                src={mapEmbedUrl}
                className="h-80 w-full border-0"
                loading="lazy"
              />
            ) : (
              <div className="flex h-80 flex-col items-center justify-center px-6 text-center">
                <Compass className="h-10 w-10 text-[#94A3B8]" />
                <div className="mt-3 text-sm font-bold text-[#1E293B]">
                  Waiting on Browser GPS Fix
                </div>
                <p className="mt-1 max-w-xs text-xs text-[#64748B]">
                  Click Refresh GPS above and allow browser location access to render your live map pin.
                </p>
                <Button size="sm" className="mt-4" onClick={requestBrowserGps} isLoading={isLocating}>
                  Locate Me
                </Button>
              </div>
            )}
          </div>

          <div className="mt-4 flex flex-wrap gap-2.5">
            {gps && (
              <Button variant="outline" size="sm" onClick={() => void handleCopyCoords()} leftIcon={<Copy className="h-3.5 w-3.5" />}>
                Copy Coordinates
              </Button>
            )}
            {googleMapsUrl && (
              <a href={googleMapsUrl} target="_blank" rel="noreferrer">
                <Button variant="outline" size="sm" leftIcon={<ExternalLink className="h-3.5 w-3.5" />}>
                  Open in Google Maps
                </Button>
              </a>
            )}
          </div>
        </Card>

        {/* Right: Coordinates, Home Address & Share SOS */}
        <div className="space-y-6 lg:col-span-5">
          <Card padding="md">
            <CardHeader eyebrow="Coordinates" title="Location Details" />
            <div className="mt-4 space-y-3 text-xs">
              <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5">
                <span className="flex items-center gap-2 font-medium text-[#64748B]">
                  <Navigation className="h-4 w-4 text-[#2563EB]" />
                  <span>Latitude / Longitude</span>
                </span>
                <span className="font-mono font-bold text-[#1E293B]">
                  {gps ? `${gps.latitude.toFixed(5)}, ${gps.longitude.toFixed(5)}` : 'Pending'}
                </span>
              </div>

              <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5">
                <span className="flex items-center gap-2 font-medium text-[#64748B]">
                  <Home className="h-4 w-4 text-[#0F766E]" />
                  <span>Saved Home Address</span>
                </span>
                <span className="max-w-[180px] truncate font-semibold text-[#1E293B]">
                  {profile?.home_address || 'Not set'}
                </span>
              </div>

              <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5">
                <span className="flex items-center gap-2 font-medium text-[#64748B]">
                  <MapPin className="h-4 w-4 text-[#2563EB]" />
                  <span>Emergency Recipients</span>
                </span>
                <span className="font-bold text-[#1E293B]">{contacts.length} contact(s)</span>
              </div>
            </div>

            <div className="mt-5">
              <Button
                type="button"
                variant="danger"
                fullWidth
                size="lg"
                isLoading={isSendingSos}
                onClick={() => void handleShareViaSos()}
                leftIcon={<Siren className="h-4 w-4" />}
              >
                Share Location via SOS
              </Button>
            </div>
          </Card>
        </div>
      </div>
    </div>
  )
}

