import { Activity, ArrowRight, BrainCircuit, Camera, Cpu, RefreshCw, ShieldAlert } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  EmptyState,
  PageHeader,
} from '../../components'
import { isActiveFallIncident, useAuth } from '../../hooks'
import { cctvService, fallService, type NormalizedCctvCamera, type NormalizedFallRecord } from '../../services'
import type { CctvServiceStatusResponse } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

export function AiAnalysisPage() {
  const { user } = useAuth()
  const email = user?.email?.trim() ?? ''

  const [serviceStatus, setServiceStatus] = useState<CctvServiceStatusResponse | null>(null)
  const [cameras, setCameras] = useState<NormalizedCctvCamera[]>([])
  const [falls, setFalls] = useState<NormalizedFallRecord[]>([])
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadAnalysis = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') setIsRefreshing(true)
      setError(null)
      try {
        const [svc, cams, history] = await Promise.all([
          cctvService.checkServiceStatus(),
          cctvService.listCameras(email),
          fallService.listHistory(email),
        ])
        setServiceStatus(svc)
        setCameras(cams)
        setFalls(history)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Failed to load AI analysis telemetry.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadAnalysis('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadAnalysis])

  const aiOnline = Boolean(serviceStatus?.service_online)
  const telemetryEntries = serviceStatus?.details?.cameras
    ? Object.entries(serviceStatus.details.cameras)
    : []
  const recentEvidenceIncidents = falls.filter((f) => Boolean(f.resolvedPhotoUrl)).slice(0, 6)

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={3} />
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <CardSkeleton lines={5} />
          <CardSkeleton lines={5} />
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="AI Movement Analysis"
        description="Real-time telemetry reported by the Safe Fall AI daemon and AI-captured fall frames."
        badges={
          <>
            <Badge variant={aiOnline ? 'safe' : 'warning'} dot={aiOnline} pulse={aiOnline}>
              {aiOnline ? 'YOLOv8 Pipeline Online' : 'AI Worker Offline'}
            </Badge>
            <Badge variant="teal">17-Keypoint Pose &amp; Motion</Badge>
          </>
        }
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={() => void loadAnalysis('refresh')}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh telemetry
            </Button>
            <Link to="/detection-result">
              <Button variant="primary" rightIcon={<ArrowRight className="h-4 w-4" />}>
                Review Detection Result
              </Button>
            </Link>
          </>
        }
      />

      {error && (
        <AlertBanner
          variant="error"
          title="Unable to reach AI endpoints"
          message={
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span>{error}</span>
              <Button
                size="sm"
                variant="outline"
                isLoading={isRefreshing}
                onClick={() => void loadAnalysis('refresh')}
              >
                Retry
              </Button>
            </div>
          }
        />
      )}

      {!aiOnline && (
        <AlertBanner
          variant="warning"
          title="Python AI Monitoring Daemon Offline"
          message={
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span>
                Local YOLOv8 daemon (port 8080) is currently stopped, so `/api/cctv/service_status.php` returned offline. Start `cctv_service/main.py` for live pose streams; stored detections remain available below.
              </span>
              <Button
                size="sm"
                variant="outline"
                isLoading={isRefreshing}
                onClick={() => void loadAnalysis('refresh')}
              >
                Retry status check
              </Button>
            </div>
          }
        />
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Live Camera Posture Telemetry */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Pose Classification"
            title="Active Camera Posture Telemetry"
            subtitle="Live metrics per camera reported by /api/cctv/service_status.php"
            action={
              <Link to="/monitoring" className="text-xs font-semibold text-[#2563EB]">
                Live Monitor →
              </Link>
            }
          />

          {telemetryEntries.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
              <EmptyState
                icon={<BrainCircuit className="h-5 w-5" />}
                title={aiOnline ? 'No active camera streams processing' : 'AI telemetry waiting on daemon'}
                description={
                  cameras.length > 0
                    ? `${cameras.length} camera station(s) registered in MySQL. Open Live Monitor to test connection and start AI streaming.`
                    : 'Register a CCTV camera in Live Monitor to track posture and fall state.'
                }
                action={
                  <Link to="/monitoring">
                    <Button size="sm">Open Live Monitor</Button>
                  </Link>
                }
              />
            </div>
          ) : (
            <div className="mt-4 space-y-3">
              {telemetryEntries.map(([key, cam]) => (
                <div
                  key={key}
                  className="rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-4"
                >
                  <div className="flex items-center justify-between gap-2">
                    <div>
                      <div className="text-sm font-bold text-[#1E293B]">{cam.camera_name}</div>
                      <div className="text-xs text-[#64748B]">
                        {cam.room_name} · {cam.resolution} @ {cam.fps} fps
                      </div>
                    </div>
                    <Badge variant={cam.is_running ? 'safe' : 'warning'}>
                      {cam.is_running ? 'Running' : 'Stopped'}
                    </Badge>
                  </div>

                  <div className="mt-3 grid grid-cols-3 gap-2 text-xs">
                    <div className="rounded-lg border border-[#E2ECF6] bg-white p-2.5">
                      <div className="text-[11px] text-[#64748B]">Posture</div>
                      <div className="mt-0.5 font-bold text-[#1E293B]">
                        {cam.actions?.posture || 'Unknown'}
                      </div>
                    </div>
                    <div className="rounded-lg border border-[#E2ECF6] bg-white p-2.5">
                      <div className="text-[11px] text-[#64748B]">Gesture</div>
                      <div className="mt-0.5 font-bold text-[#1E293B]">
                        {cam.actions?.hand_gesture || 'None'}
                      </div>
                    </div>
                    <div className="rounded-lg border border-[#E2ECF6] bg-white p-2.5">
                      <div className="text-[11px] text-[#64748B]">Fall State</div>
                      <div className="mt-0.5 font-bold text-[#0F766E]">
                        {cam.actions?.fall_state || 'Normal'}
                      </div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>

        {/* AI Processing Pipeline & Incident Classification Summary */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Detection Breakdown"
            title="AI Classification Summary"
            subtitle="Aggregated strictly from stored fall_events records"
          />

          <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
            <div className="rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3.5">
              <div className="text-xs text-[#64748B]">Total Incidents</div>
              <div className="mt-1 text-2xl font-bold text-[#1E293B]">{falls.length}</div>
            </div>
            <div className="rounded-xl border border-[#FECACA] bg-[#FEF2F2] p-3.5">
              <div className="text-xs text-[#991B1B]">Active / Unresolved</div>
              <div className="mt-1 text-2xl font-bold text-[#DC2626]">
                {falls.filter(isActiveFallIncident).length}
              </div>
            </div>
            <div className="col-span-2 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3.5 sm:col-span-1">
              <div className="text-xs text-[#64748B]">Photo Evidence</div>
              <div className="mt-1 text-2xl font-bold text-[#0F766E]">
                {recentEvidenceIncidents.length}
              </div>
            </div>
          </div>

          <div className="mt-4 space-y-2.5">
            {[
              {
                icon: Camera,
                title: '1. Frame Acquisition',
                desc: 'Captures live frames via RTSP camera proxy or WebRTC webcam.',
              },
              {
                icon: Activity,
                title: '2. 17-Keypoint YOLOv8 Pose Analysis',
                desc: 'Uses yolov8n-pose.pt (confidence ≥ 0.40) and a 25-frame temporal window checking inclination ≥ 50°, descent velocity ≥ 0.035, and post-impact inactivity.',
              },
              {
                icon: Cpu,
                title: '3. Fall Verification & Evidence',
                desc: 'Logs confirmed fall records and uploads snapshots/videos to PHP storage.',
              },
              {
                icon: ShieldAlert,
                title: '4. Caregiver & SOS Dispatch',
                desc: 'Notifies saved emergency contacts with GPS coordinates and media links.',
              },
            ].map((step) => {
              const Icon = step.icon
              return (
                <div
                  key={step.title}
                  className="flex items-start gap-3 rounded-xl border border-[#E2ECF6] bg-white px-3.5 py-2.5 text-xs"
                >
                  <div className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-[#EBF3FE] text-[#2563EB]">
                    <Icon className="h-3.5 w-3.5" />
                  </div>
                  <div>
                    <div className="font-bold text-[#1E293B]">{step.title}</div>
                    <div className="text-[#64748B]">{step.desc}</div>
                  </div>
                </div>
              )
            })}
          </div>
        </Card>
      </div>

      {/* Captured AI Photo Evidence Gallery */}
      <Card padding="md">
        <CardHeader
          eyebrow="Captured Frames"
          title="Recent AI-Captured Evidence"
          subtitle="Photos recorded during detected fall incidents"
          action={
            <Link to="/fall-history" className="text-xs font-semibold text-[#2563EB]">
              Open Fall History →
            </Link>
          }
        />

        {recentEvidenceIncidents.length === 0 ? (
          <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
            <EmptyState
              icon={<Camera className="h-5 w-5" />}
              title="No photo evidence uploaded yet"
              description="Snapshots uploaded from Android, Python CCTV AI, or Web Webcam capture will display here."
            />
          </div>
        ) : (
          <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {recentEvidenceIncidents.map((record) => (
              <Link
                key={record.id || record.incident_id}
                to="/detection-result"
                state={{ incidentId: record.incident_id }}
                className="group overflow-hidden rounded-2xl border border-[#E2ECF6] bg-white transition-all hover:border-[#2563EB]/40 hover:shadow-xs"
              >
                <div className="aspect-video w-full overflow-hidden bg-[#0F2548]">
                  <img
                    src={record.resolvedPhotoUrl ?? undefined}
                    alt={`Evidence from ${record.location}`}
                    loading="lazy"
                    decoding="async"
                    className="h-full w-full object-cover transition-transform duration-200 group-hover:scale-105"
                  />
                </div>
                <div className="p-3.5">
                  <div className="flex items-center justify-between gap-2">
                    <span className="truncate text-sm font-bold text-[#1E293B]">
                      {record.location || 'Monitored Room'}
                    </span>
                    <Badge variant={isActiveFallIncident(record) ? 'emergency' : 'safe'}>
                      {record.status}
                    </Badge>
                  </div>
                  <div className="mt-1 text-xs text-[#64748B]">
                    {record.event_time || record.created_at} · {record.detection_result || 'Recorded'}
                  </div>
                </div>
              </Link>
            ))}
          </div>
        )}
      </Card>
    </div>
  )
}

