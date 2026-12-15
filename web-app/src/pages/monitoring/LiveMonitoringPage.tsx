import {
  Activity,
  Camera,
  CheckCircle2,
  Cpu,
  Edit3,
  Eye,
  EyeOff,
  Maximize2,
  Minimize2,
  PauseCircle,
  PlayCircle,
  Plus,
  Radio,
  RefreshCw,
  ShieldAlert,
  Trash2,
  Video,
  VideoOff,
  Wifi,
} from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  ConfirmDialog,
  EmptyState,
  PageHeader,
  Tabs,
} from '../../components'
import { useAuth, useToast } from '../../hooks'
import { cctvService, fallService, type NormalizedCctvCamera } from '../../services'
import type { CctvServiceStatusResponse, TestCameraResponse } from '../../types/backend.types'
import { cn, getApiErrorMessage } from '../../utils'
import { CameraFormModal } from './CameraFormModal'

export function LiveMonitoringPage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [sourceMode, setSourceMode] = useState<'CCTV' | 'WEBCAM'>('CCTV')
  const [cameras, setCameras] = useState<NormalizedCctvCamera[]>([])
  const [selectedCameraId, setSelectedCameraId] = useState<string>('')
  const [serviceStatus, setServiceStatus] = useState<CctvServiceStatusResponse | null>(null)
  const [testResult, setTestResult] = useState<TestCameraResponse | null>(null)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isTesting, setIsTesting] = useState(false)
  const [isStreamingEnabled, setIsStreamingEnabled] = useState(false)
  const [privacyShield, setPrivacyShield] = useState(false)
  const [isFullscreen, setIsFullscreen] = useState(false)
  const [streamError, setStreamError] = useState<string | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [snapshotTick, setSnapshotTick] = useState(0)

  const [showCameraModal, setShowCameraModal] = useState(false)
  const [editingCamera, setEditingCamera] = useState<NormalizedCctvCamera | null>(null)
  const [deletingCamera, setDeletingCamera] = useState<NormalizedCctvCamera | null>(null)
  const [isDeleting, setIsDeleting] = useState(false)
  const [isLoggingIncident, setIsLoggingIncident] = useState(false)

  // Local browser webcam refs & state
  const videoRef = useRef<HTMLVideoElement | null>(null)
  const streamRef = useRef<MediaStream | null>(null)
  const [isWebcamActive, setIsWebcamActive] = useState(false)
  const [webcamError, setWebcamError] = useState<string | null>(null)
  const [isCapturingSnapshot, setIsCapturingSnapshot] = useState(false)

  const loadMonitoringData = useCallback(async () => {
    if (!email) return
    setLoadError(null)
    try {
      const [cameraList, svcStatus] = await Promise.all([
        cctvService.listCameras(email),
        cctvService.checkServiceStatus(),
      ])
      setCameras(cameraList)
      setServiceStatus(svcStatus)
      setSelectedCameraId((prev) => {
        if (prev && cameraList.some((c) => c.id === prev)) return prev
        return cameraList[0]?.id ?? ''
      })
    } catch (err) {
      setLoadError(getApiErrorMessage(err, 'Failed to load CCTV cameras and service status.'))
    } finally {
      setIsLoading(false)
    }
  }, [email])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadMonitoringData()
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadMonitoringData])

  // Poll AI service status every 5 seconds while monitoring is enabled
  useEffect(() => {
    if (!isStreamingEnabled || sourceMode !== 'CCTV') return
    const timer = window.setInterval(() => {
      void cctvService
        .checkServiceStatus()
        .then((svc) => setServiceStatus(svc))
        .catch(() => {
          // Keep current state cleanly
        })
    }, 5000)
    return () => window.clearInterval(timer)
  }, [isStreamingEnabled, sourceMode])

  const stopWebcam = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((track) => track.stop())
      streamRef.current = null
    }
    if (videoRef.current) {
      videoRef.current.srcObject = null
    }
    setIsWebcamActive(false)
  }, [])

  useEffect(() => {
    return () => {
      stopWebcam()
    }
  }, [stopWebcam])

  const startWebcam = async () => {
    setWebcamError(null)
    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      setWebcamError('This browser does not support camera capture via navigator.mediaDevices.')
      return
    }
    try {
      const mediaStream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
        audio: false,
      })
      streamRef.current = mediaStream
      if (videoRef.current) {
        videoRef.current.srcObject = mediaStream
      }
      setIsWebcamActive(true)
    } catch (err) {
      setWebcamError(
        getApiErrorMessage(err, 'Camera permission was denied or no webcam device was found.'),
      )
    }
  }

  const selectedCamera =
    cameras.find((cam) => cam.id === selectedCameraId) ?? cameras[0] ?? null

  const aiOnline = Boolean(serviceStatus?.service_online)
  const cameraTelemetry = selectedCamera && serviceStatus?.details?.cameras
    ? Object.values(serviceStatus.details.cameras).find(
        (t) =>
          t.camera_name.toLowerCase() === selectedCamera.camera_name.toLowerCase() ||
          t.room_name.toLowerCase() === selectedCamera.room_name.toLowerCase(),
      )
    : undefined

  const handleTestSelectedCamera = async () => {
    if (!selectedCamera || !email || isTesting) return
    setIsTesting(true)
    setTestResult(null)
    try {
      const res = await cctvService.testConnection({
        email,
        camera_id: Number(selectedCamera.id),
      })
      setTestResult(res)
      await loadMonitoringData()
      showToast({
        variant: res.success ? 'success' : 'warning',
        title: `Connection test: ${res.connection_status}`,
        description: res.message,
      })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Test failed',
        description: getApiErrorMessage(err, 'Unable to test camera connection.'),
      })
    } finally {
      setIsTesting(false)
    }
  }

  const handleToggleStream = async () => {
    if (!selectedCamera) return
    const nextEnabled = !isStreamingEnabled
    setStreamError(null)
    setIsStreamingEnabled(nextEnabled)
    setSnapshotTick(Date.now())

    if (nextEnabled) {
      const latestStatus = await cctvService.checkServiceStatus()
      setServiceStatus(latestStatus)
      if (!latestStatus.service_online) {
        setStreamError(
          'Python CCTV AI monitoring service on port 8080 is currently OFFLINE. Browsers require the MJPEG/Snapshot proxy from that service to view RTSP cameras.',
        )
      }
    }
  }

  const handleConfirmDelete = async () => {
    if (!deletingCamera || !email || isDeleting) return
    setIsDeleting(true)
    try {
      await cctvService.deleteCamera(deletingCamera.id, email)
      showToast({
        variant: 'info',
        title: 'Camera removed',
        description: `${deletingCamera.camera_name} was removed.`,
      })
      setDeletingCamera(null)
      await loadMonitoringData()
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Delete failed',
        description: getApiErrorMessage(err, 'Failed to delete camera.'),
      })
    } finally {
      setIsDeleting(false)
    }
  }

  const handleRecordIncident = async (photoUrl = '', source = 'CCTV Monitor') => {
    if (!email || isLoggingIncident) return
    setIsLoggingIncident(true)
    const incidentId = `INC-${Date.now()}`
    const room = selectedCamera?.room_name || 'Living Room'

    try {
      const created = await fallService.addIncident({
        email,
        incident_id: incidentId,
        person_name: user?.fullname || 'Patient',
        event_time: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        location: room,
        status: 'Active',
        details: `Alert logged from Web ${source} (${selectedCamera?.camera_name || 'Browser Camera'}).`,
        photo_url: photoUrl,
        detection_result: 'Possible Fall Logged',
        source_type: source,
        camera_id: selectedCamera ? Number(selectedCamera.id) : undefined,
        is_red_dot: 1,
      })

      showToast({
        variant: 'warning',
        title: 'Incident logged',
        description: 'Reviewing alert details & emergency response controls.',
      })

      navigate('/detection-result', {
        state: { incidentId: created.incident_id || incidentId },
      })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Could not log incident',
        description: getApiErrorMessage(err, 'Failed to create fall incident record.'),
      })
    } finally {
      setIsLoggingIncident(false)
    }
  }

  const handleCaptureWebcamEvidence = async () => {
    if (!videoRef.current || !email || isCapturingSnapshot) return
    const video = videoRef.current
    if (!video.videoWidth || !video.videoHeight) return

    setIsCapturingSnapshot(true)
    try {
      const canvas = document.createElement('canvas')
      canvas.width = video.videoWidth
      canvas.height = video.videoHeight
      const ctx = canvas.getContext('2d')
      if (!ctx) throw new Error('Canvas unavailable')
      ctx.drawImage(video, 0, 0, canvas.width, canvas.height)

      const blob = await new Promise<Blob | null>((resolve) =>
        canvas.toBlob(resolve, 'image/jpeg', 0.85),
      )
      if (!blob) throw new Error('Unable to encode snapshot image.')

      const incidentId = `WEB-${Date.now()}`
      const uploadRes = await fallService.uploadEvidence({
        email,
        incidentId,
        mediaType: 'photo',
        file: blob,
        fileName: `${incidentId}.jpg`,
      })

      await fallService.addIncident({
        email,
        incident_id: incidentId,
        person_name: user?.fullname || 'Patient',
        event_time: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        location: selectedCamera?.room_name || 'Web Camera Room',
        status: 'Active',
        details: 'Manual webcam snapshot evidence uploaded from Safe Fall web monitor.',
        photo_url: uploadRes.relative_url,
        detection_result: 'Snapshot Captured',
        source_type: 'Web Webcam',
        is_red_dot: 1,
      })

      showToast({
        variant: 'success',
        title: 'Evidence uploaded',
        description: 'Snapshot saved and attached to new incident record.',
      })
      navigate('/detection-result', { state: { incidentId } })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Capture failed',
        description: getApiErrorMessage(err, 'Failed to capture or upload webcam snapshot.'),
      })
    } finally {
      setIsCapturingSnapshot(false)
    }
  }

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={2} />
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="lg:col-span-8">
            <CardSkeleton lines={8} />
          </div>
          <div className="lg:col-span-4">
            <CardSkeleton lines={6} />
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      {/* Top Action Header */}
      <PageHeader
        title="Live CCTV & AI Monitoring"
        description="Manage RTSP cameras, inspect AI pose streams via MJPEG proxy, or capture webcam evidence."
        badges={
          <>
            <Badge variant={aiOnline ? 'safe' : 'warning'} dot={aiOnline} pulse={aiOnline}>
              {aiOnline ? 'Python AI Service ONLINE (:8080)' : 'Python AI Service OFFLINE (:8080)'}
            </Badge>
            <Badge variant="info">{cameras.length} Camera Station(s)</Badge>
          </>
        }
        actions={
          <>
            <Tabs<'CCTV' | 'WEBCAM'>
              value={sourceMode}
              onChange={(next) => {
                setSourceMode(next)
                if (next === 'CCTV') stopWebcam()
              }}
              options={[
                { value: 'CCTV', label: 'CCTV Stations' },
                { value: 'WEBCAM', label: 'Web Camera' },
              ]}
            />
            <Button
              variant="primary"
              size="md"
              onClick={() => {
                setEditingCamera(null)
                setShowCameraModal(true)
              }}
              leftIcon={<Plus className="h-4 w-4" />}
            >
              Add Camera
            </Button>
          </>
        }
      />

      {loadError && (
        <AlertBanner
          variant="error"
          title="Could not load CCTV workspace"
          message={
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span>{loadError}</span>
              <Button size="sm" variant="outline" onClick={() => void loadMonitoringData()}>
                Retry
              </Button>
            </div>
          }
        />
      )}

      {sourceMode === 'CCTV' ? (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Primary Video & Stream Viewer */}
          <div className={cn('space-y-4', isFullscreen ? 'lg:col-span-12' : 'lg:col-span-8')}>
            <Card padding="md">
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E2ECF6] pb-3.5">
                <div className="flex min-w-0 items-center gap-2.5">
                  <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#EBF3FE] text-[#2563EB]">
                    <Camera className="h-4 w-4" />
                  </div>
                  <div className="min-w-0">
                    <div className="truncate text-sm font-bold text-[#1E293B]">
                      {selectedCamera ? selectedCamera.camera_name : 'No camera selected'}
                    </div>
                    <div className="truncate font-mono text-[11px] text-[#64748B]">
                      {selectedCamera
                        ? `${selectedCamera.room_name} · ${selectedCamera.rtsp_url_masked || selectedCamera.ip_address}`
                        : 'Register a camera station to stream video'}
                    </div>
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => setPrivacyShield((p) => !p)}
                    leftIcon={privacyShield ? <Eye className="h-3.5 w-3.5" /> : <EyeOff className="h-3.5 w-3.5" />}
                  >
                    {privacyShield ? 'Show Feed' : 'Privacy Shield'}
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => setIsFullscreen((f) => !f)}
                    leftIcon={isFullscreen ? <Minimize2 className="h-3.5 w-3.5" /> : <Maximize2 className="h-3.5 w-3.5" />}
                  >
                    {isFullscreen ? 'Exit Wide' : 'Wide View'}
                  </Button>
                </div>
              </div>

              {/* Video Canvas */}
              <div className="relative mt-4 flex aspect-video w-full items-center justify-center overflow-hidden rounded-2xl border border-[#1E293B]/15 bg-[#0F2548] text-white">
                {!selectedCamera ? (
                  <div className="px-6 text-center">
                    <VideoOff className="mx-auto h-10 w-10 text-slate-400" />
                    <div className="mt-3 text-sm font-bold">No CCTV Camera Selected</div>
                    <p className="mt-1 text-xs text-slate-300">
                      Add a camera station using your RTSP IP camera credentials.
                    </p>
                    <Button
                      size="sm"
                      className="mt-4"
                      onClick={() => {
                        setEditingCamera(null)
                        setShowCameraModal(true)
                      }}
                    >
                      Register Camera
                    </Button>
                  </div>
                ) : privacyShield ? (
                  <div className="px-6 text-center">
                    <EyeOff className="mx-auto h-10 w-10 text-[#5EEAD4]" />
                    <div className="mt-3 text-sm font-bold">Privacy Mode Active</div>
                    <p className="mt-1 text-xs text-slate-300">
                      Live video preview is obscured locally while monitoring controls stay ready.
                    </p>
                  </div>
                ) : isStreamingEnabled && aiOnline ? (
                  <>
                    <img
                      key={`${selectedCamera.id}-${snapshotTick}`}
                      src={`${selectedCamera.mjpegStreamUrl}&t=${snapshotTick}`}
                      alt={`Live stream from ${selectedCamera.camera_name}`}
                      onError={() =>
                        setStreamError(
                          'Live MJPEG proxy disconnected or returned no frames. Verify the camera is online and Python AI worker is active.',
                        )
                      }
                      className="h-full w-full object-contain"
                    />
                    <div className="absolute top-3 left-3 flex items-center gap-2 rounded-full bg-black/65 px-3 py-1 text-xs font-semibold text-white backdrop-blur-xs">
                      <span className="h-2 w-2 animate-pulse rounded-full bg-[#22C55E]" />
                      <span>LIVE MJPEG · {selectedCamera.room_name}</span>
                    </div>
                  </>
                ) : (
                  <div className="max-w-md px-6 text-center">
                    <Radio className="mx-auto h-10 w-10 text-[#5EEAD4]" />
                    <div className="mt-3 text-base font-bold">
                      {isStreamingEnabled
                        ? 'AI Video Proxy Offline'
                        : `${selectedCamera.camera_name} Ready`}
                    </div>
                    <p className="mt-1.5 text-xs leading-relaxed text-slate-300">
                      {isStreamingEnabled && !aiOnline
                        ? 'Browsers cannot play raw rtsp:// streams directly. Start the Python AI CCTV daemon on port 8080 so /api/cctv/stream.php can serve the MJPEG stream.'
                        : 'Click "Start Live Stream" to open the live MJPEG feed, or run Test Connection to verify camera reachability.'}
                    </p>
                  </div>
                )}
              </div>

              {streamError && (
                <AlertBanner
                  variant="warning"
                  title="Stream Diagnostic"
                  message={streamError}
                  className="mt-4"
                />
              )}

              {testResult && (
                <AlertBanner
                  variant={testResult.success ? 'success' : 'warning'}
                  title={`Camera Probe: ${testResult.connection_status}`}
                  message={
                    <div className="space-y-1">
                      <div>{testResult.message}</div>
                      {testResult.hint && <div className="text-[11px] opacity-90">{testResult.hint}</div>}
                    </div>
                  }
                  className="mt-4"
                  onDismiss={() => setTestResult(null)}
                />
              )}

              {/* Stream Control Bar */}
              <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-[#E2ECF6] pt-4">
                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    type="button"
                    variant={isStreamingEnabled ? 'outline' : 'teal'}
                    disabled={!selectedCamera}
                    onClick={() => void handleToggleStream()}
                    leftIcon={
                      isStreamingEnabled ? (
                        <PauseCircle className="h-4 w-4" />
                      ) : (
                        <PlayCircle className="h-4 w-4" />
                      )
                    }
                  >
                    {isStreamingEnabled ? 'Stop Live Stream' : 'Start Live Stream'}
                  </Button>

                  <Button
                    type="button"
                    variant="outline"
                    disabled={!selectedCamera}
                    isLoading={isTesting}
                    onClick={() => void handleTestSelectedCamera()}
                    leftIcon={<Wifi className="h-4 w-4" />}
                  >
                    Test Connection
                  </Button>

                  <Button
                    type="button"
                    variant="ghost"
                    onClick={() => {
                      setSnapshotTick(Date.now())
                      void loadMonitoringData()
                    }}
                    leftIcon={<RefreshCw className="h-4 w-4" />}
                  >
                    Refresh Status
                  </Button>
                </div>

                <Button
                  type="button"
                  variant="danger"
                  size="sm"
                  isLoading={isLoggingIncident}
                  onClick={() => void handleRecordIncident('', 'CCTV Monitor')}
                  leftIcon={<ShieldAlert className="h-4 w-4" />}
                >
                  Log Fall Incident
                </Button>
              </div>
            </Card>
          </div>

          {/* Right Panel: Camera Stations & Live AI Telemetry */}
          <div className={cn('space-y-6', isFullscreen ? 'lg:col-span-12' : 'lg:col-span-4')}>
            {/* Camera Inventory */}
            <Card padding="md">
              <CardHeader
                eyebrow="Camera Inventory"
                title="Registered Stations"
                subtitle="Select a camera to inspect or edit"
              />

              {cameras.length === 0 ? (
                <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
                  <EmptyState
                    icon={<Camera className="h-5 w-5" />}
                    title="No CCTV cameras added"
                    description="Register your home IP camera (RTSP) to monitor rooms and test connectivity."
                    action={
                      <Button
                        size="sm"
                        onClick={() => {
                          setEditingCamera(null)
                          setShowCameraModal(true)
                        }}
                      >
                        Add Camera
                      </Button>
                    }
                  />
                </div>
              ) : (
                <div className="mt-4 space-y-2.5">
                  {cameras.map((cam) => {
                    const isSelected = selectedCamera?.id === cam.id
                    const connected = (cam.connection_status || '').toUpperCase() === 'CONNECTED'
                    return (
                      <div
                        key={cam.id}
                        className={cn(
                          'rounded-xl border p-3 transition-all',
                          isSelected
                            ? 'border-[#2563EB] bg-[#EBF3FE]/60 ring-2 ring-[#2563EB]/15'
                            : 'border-[#E2ECF6] bg-white hover:border-[#CBD5E1]',
                        )}
                      >
                        <div className="flex items-start justify-between gap-2">
                          <button
                            type="button"
                            onClick={() => {
                              setSelectedCameraId(cam.id)
                              setStreamError(null)
                            }}
                            className="min-w-0 flex-1 cursor-pointer text-left"
                          >
                            <div className="truncate text-sm font-bold text-[#1E293B]">
                              {cam.camera_name}
                            </div>
                            <div className="truncate text-xs text-[#64748B]">
                              {cam.room_name} · {cam.ip_address || cam.stream_type}
                            </div>
                          </button>

                          <Badge variant={connected ? 'safe' : 'neutral'}>
                            {cam.connection_status || 'DISCONNECTED'}
                          </Badge>
                        </div>

                        <div className="mt-2.5 flex items-center justify-between border-t border-[#E2ECF6]/80 pt-2 text-[11px]">
                          <span className="font-mono text-[#64748B]">
                            {cam.resolution || 'RTSP'} {cam.fps ? `· ${cam.fps} fps` : ''}
                          </span>
                          <div className="flex items-center gap-1.5">
                            <button
                              type="button"
                              onClick={() => {
                                setEditingCamera(cam)
                                setShowCameraModal(true)
                              }}
                              className="inline-flex cursor-pointer items-center gap-1 rounded-md px-2 py-1 font-semibold text-[#2563EB] hover:bg-white"
                            >
                              <Edit3 className="h-3 w-3" />
                              <span>Edit</span>
                            </button>
                            <button
                              type="button"
                              onClick={() => setDeletingCamera(cam)}
                              className="inline-flex cursor-pointer items-center gap-1 rounded-md px-2 py-1 font-semibold text-[#DC2626] hover:bg-white"
                            >
                              <Trash2 className="h-3 w-3" />
                              <span>Remove</span>
                            </button>
                          </div>
                        </div>
                      </div>
                    )
                  })}
                </div>
              )}
            </Card>

            {/* Live AI Service Telemetry Card */}
            <Card padding="md">
              <CardHeader
                eyebrow="AI Pose Pipeline"
                title="Live Telemetry"
                subtitle="Reported by /api/cctv/service_status.php"
                action={
                  <Link
                    to="/ai-analysis"
                    className="text-xs font-semibold text-[#0F766E] hover:text-[#0D9488]"
                  >
                    Deep view →
                  </Link>
                }
              />

              <div className="mt-4 space-y-2.5 text-xs">
                <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5">
                  <span className="flex items-center gap-2 font-medium text-[#475569]">
                    <Cpu className="h-4 w-4 text-[#0F766E]" />
                    <span>Detection Service</span>
                  </span>
                  <Badge variant={aiOnline ? 'safe' : 'warning'}>
                    {serviceStatus?.status || 'OFFLINE'}
                  </Badge>
                </div>

                {cameraTelemetry ? (
                  <>
                    <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-white px-3.5 py-2.5">
                      <span className="font-medium text-[#475569]">Detected Posture</span>
                      <span className="font-bold text-[#1E293B]">
                        {cameraTelemetry.actions?.posture || 'Monitoring'}
                      </span>
                    </div>
                    <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-white px-3.5 py-2.5">
                      <span className="font-medium text-[#475569]">Fall State</span>
                      <Badge
                        variant={
                          (cameraTelemetry.actions?.fall_state || '').toLowerCase().includes('fall')
                            ? 'emergency'
                            : 'safe'
                        }
                      >
                        {cameraTelemetry.actions?.fall_state || 'NORMAL'}
                      </Badge>
                    </div>
                    <div className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-white px-3.5 py-2.5">
                      <span className="font-medium text-[#475569]">Stream Metrics</span>
                      <span className="font-mono text-[#1E293B]">
                        {cameraTelemetry.resolution} · {cameraTelemetry.fps} fps
                      </span>
                    </div>
                  </>
                ) : (
                  <p className="rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF] p-3 text-[#64748B]">
                    {aiOnline
                      ? 'Service is online, but this camera stream is not actively reporting posture frames yet.'
                      : 'Start the local Python YOLOv8 CCTV service on port 8080 to stream real-time skeleton posture telemetry.'}
                  </p>
                )}
              </div>
            </Card>
          </div>
        </div>
      ) : (
        /* Browser Webcam Mode */
        <Card padding="md">
          <CardHeader
            eyebrow="Browser Camera Mode"
            title="Live Webcam Evidence Capture"
            subtitle="Uses your device camera via browser WebRTC getUserMedia API"
          />

          <AlertBanner
            variant="info"
            className="mt-4"
            title="Browser capability note"
            message="On Android, on-device ML Kit skeletal pose tracking runs natively in real time. In a desktop/mobile web browser, Web Camera mode provides live video preview and one-click snapshot evidence upload directly into the Safe Fall incident log."
          />

          {webcamError && (
            <AlertBanner variant="error" className="mt-3" message={webcamError} />
          )}

          <div className="mt-4 grid grid-cols-1 gap-6 lg:grid-cols-12">
            <div className="lg:col-span-8">
              <div className="relative flex aspect-video w-full items-center justify-center overflow-hidden rounded-2xl border border-[#E2ECF6] bg-[#0F2548] text-white">
                <video
                  ref={videoRef}
                  autoPlay
                  muted
                  playsInline
                  className={cn('h-full w-full object-cover', !isWebcamActive && 'hidden')}
                />
                {!isWebcamActive && (
                  <div className="px-6 text-center">
                    <Video className="mx-auto h-10 w-10 text-[#5EEAD4]" />
                    <div className="mt-3 text-sm font-bold">Web Camera Ready</div>
                    <p className="mt-1 text-xs text-slate-300">
                      Click Start Web Camera to preview live local footage and capture incident photos.
                    </p>
                  </div>
                )}
              </div>
            </div>

            <div className="flex flex-col justify-between gap-4 lg:col-span-4">
              <div className="space-y-3 rounded-2xl border border-[#E2ECF6] bg-[#F8FBFF] p-4">
                <div className="flex items-center gap-2 text-sm font-bold text-[#1E293B]">
                  <Activity className="h-4 w-4 text-[#2563EB]" />
                  <span>Webcam Controls</span>
                </div>
                <p className="text-xs leading-relaxed text-[#64748B]">
                  Capture a frame to store photo evidence via `/api/fall/upload_evidence.php` and create a reviewable incident.
                </p>

                <div className="space-y-2.5 pt-2">
                  {!isWebcamActive ? (
                    <Button
                      type="button"
                      fullWidth
                      variant="teal"
                      onClick={() => void startWebcam()}
                      leftIcon={<PlayCircle className="h-4 w-4" />}
                    >
                      Start Web Camera
                    </Button>
                  ) : (
                    <>
                      <Button
                        type="button"
                        fullWidth
                        variant="primary"
                        isLoading={isCapturingSnapshot}
                        onClick={() => void handleCaptureWebcamEvidence()}
                        leftIcon={<CheckCircle2 className="h-4 w-4" />}
                      >
                        Capture &amp; Upload Evidence
                      </Button>
                      <Button
                        type="button"
                        fullWidth
                        variant="outline"
                        onClick={stopWebcam}
                        leftIcon={<PauseCircle className="h-4 w-4" />}
                      >
                        Stop Web Camera
                      </Button>
                    </>
                  )}
                </div>
              </div>

              <Link to="/fall-history" className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
                View uploaded evidence in Fall History →
              </Link>
            </div>
          </div>
        </Card>
      )}

      {/* Modals */}
      <CameraFormModal
        open={showCameraModal}
        email={email}
        editingCamera={editingCamera}
        onClose={() => setShowCameraModal(false)}
        onSaved={loadMonitoringData}
      />

      <ConfirmDialog
        open={Boolean(deletingCamera)}
        onClose={() => setDeletingCamera(null)}
        onConfirm={() => void handleConfirmDelete()}
        title="Remove CCTV Camera"
        description={`Remove "${deletingCamera?.camera_name ?? ''}" from your active CCTV monitoring stations?`}
        confirmLabel="Remove Camera"
        variant="danger"
        isLoading={isDeleting}
      />
    </div>
  )
}

