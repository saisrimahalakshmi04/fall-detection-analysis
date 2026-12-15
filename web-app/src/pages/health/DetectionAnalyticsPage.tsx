import { BarChart3, Camera, MapPin, RefreshCw, ShieldAlert } from 'lucide-react'
import { useMemo } from 'react'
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
  StatCard,
} from '../../components'
import { FallActivityChart } from '../../components/dashboard'
import { isActiveFallIncident, useDashboardData } from '../../hooks'

export function DetectionAnalyticsPage() {
  const { dataset, isLoading, isRefreshing, failedSources, refresh } = useDashboardData()

  const analytics = useMemo(() => {
    const falls = dataset.falls
    const total = falls.length
    const active = falls.filter(isActiveFallIncident).length
    const resolved = total - active
    const resolutionRate = total > 0 ? Math.round((resolved / total) * 100) : null

    const roomMap = new Map<string, number>()
    const sourceMap = new Map<string, number>()
    for (const f of falls) {
      const room = (f.location || 'Unspecified').trim()
      roomMap.set(room, (roomMap.get(room) ?? 0) + 1)

      const src = (f.source_type || 'Unknown').trim()
      sourceMap.set(src, (sourceMap.get(src) ?? 0) + 1)
    }

    const topRoom = Array.from(roomMap.entries()).sort((a, b) => b[1] - a[1])[0] ?? null
    const sourceBreakdown = Array.from(sourceMap.entries())
      .sort((a, b) => b[1] - a[1])
      .map(([source, count]) => ({ source, count }))

    return {
      total,
      active,
      resolved,
      resolutionRate,
      topRoom,
      sourceBreakdown,
    }
  }, [dataset.falls])

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={2} />
        <CardSkeleton lines={6} />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Detection Metrics"
        title="Detection Analytics"
        description="Incident trends, room distribution, and detection source breakdown from MySQL fall records."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={refresh}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Link to="/fall-history">
              <Button variant="primary">Open Fall History</Button>
            </Link>
          </>
        }
      />

      {failedSources.length > 0 && <AlertBanner variant="warning" message={failedSources[0]} />}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Total Recorded Falls"
          value={String(analytics.total)}
          helper="Total records in fall_history"
          icon={<BarChart3 className="h-5 w-5" />}
          accent="blue"
        />
        <StatCard
          label="Active / Unresolved"
          value={String(analytics.active)}
          helper={`${analytics.resolved} resolved or dismissed`}
          icon={<ShieldAlert className="h-5 w-5" />}
          accent={analytics.active > 0 ? 'danger' : 'teal'}
        />
        <StatCard
          label="Resolution Rate"
          value={analytics.resolutionRate !== null ? `${analytics.resolutionRate}%` : '—'}
          helper="Proportion closed or verified safe"
          icon={<Camera className="h-5 w-5" />}
          accent="teal"
        />
        <StatCard
          label="Most Frequent Location"
          value={analytics.topRoom ? analytics.topRoom[0] : '—'}
          unit={analytics.topRoom ? `(${analytics.topRoom[1]})` : undefined}
          helper="Highest incident location count"
          icon={<MapPin className="h-5 w-5" />}
          accent="amber"
        />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="lg:col-span-7">
          <FallActivityChart falls={dataset.falls} />
        </div>

        <Card padding="md" className="lg:col-span-5">
          <CardHeader
            eyebrow="Detection Sources"
            title="Incidents by Source Channel"
            subtitle="CCTV, Web Webcam, Mobile Camera, or Manual logs"
          />

          {analytics.sourceBreakdown.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
              <EmptyState
                icon={<Camera className="h-5 w-5" />}
                title="No source data yet"
                description="Once fall incidents are recorded, source distribution will appear here."
              />
            </div>
          ) : (
            <div className="mt-4 space-y-3">
              {analytics.sourceBreakdown.map((item) => {
                const pct = Math.round((item.count / Math.max(1, analytics.total)) * 100)
                return (
                  <div key={item.source} className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-semibold text-[#1E293B]">{item.source}</span>
                      <Badge variant="info">
                        {item.count} ({pct}%)
                      </Badge>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-[#EBF3FE]">
                      <div
                        className="h-full rounded-full bg-[#2563EB]"
                        style={{ width: `${Math.max(8, pct)}%` }}
                      />
                    </div>
                  </div>
                )
              })}
            </div>
          )}
        </Card>
      </div>
    </div>
  )
}

