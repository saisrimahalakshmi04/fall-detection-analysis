import { BarChart3 } from 'lucide-react'
import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Badge, Button, Card, CardHeader, EmptyState, Tabs } from '..'
import type { NormalizedFallRecord } from '../../services'
import { isActiveFallIncident } from '../../hooks'

export interface FallActivityChartProps {
  falls: NormalizedFallRecord[]
  isLoading?: boolean
}

function extractDateLabel(record: NormalizedFallRecord): string {
  const raw = record.created_at || record.event_time || ''
  const isoMatch = raw.match(/\d{4}-\d{2}-\d{2}/)
  if (isoMatch) {
    return isoMatch[0].slice(5)
  }
  const clean = raw.split(',')[0]?.trim()
  return clean ? clean.slice(0, 12) : 'Recent'
}

export function FallActivityChart({ falls }: FallActivityChartProps) {
  const [viewMode, setViewMode] = useState<'timeline' | 'breakdown'>('timeline')

  const chartStats = useMemo(() => {
    const dateCounts = new Map<string, number>()
    const roomCounts = new Map<string, number>()
    let activeCount = 0
    let acknowledgedCount = 0
    let resolvedCount = 0

    for (const record of falls) {
      const dateKey = extractDateLabel(record)
      dateCounts.set(dateKey, (dateCounts.get(dateKey) ?? 0) + 1)

      const roomKey = (record.location || 'Unspecified Room').trim()
      roomCounts.set(roomKey, (roomCounts.get(roomKey) ?? 0) + 1)

      const status = (record.status || '').toLowerCase()
      if (isActiveFallIncident(record)) {
        activeCount += 1
      } else if (status.includes('acknowledg')) {
        acknowledgedCount += 1
      } else {
        resolvedCount += 1
      }
    }

    const timelineBars = Array.from(dateCounts.entries())
      .slice(0, 7)
      .reverse()
      .map(([label, count]) => ({ label, count }))

    const maxTimelineCount = Math.max(1, ...timelineBars.map((b) => b.count))

    const topRooms = Array.from(roomCounts.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5)
      .map(([room, count]) => ({ room, count }))

    const maxRoomCount = Math.max(1, ...topRooms.map((r) => r.count))

    return {
      timelineBars,
      maxTimelineCount,
      topRooms,
      maxRoomCount,
      activeCount,
      acknowledgedCount,
      resolvedCount,
    }
  }, [falls])

  return (
    <Card padding="md" className="flex h-full flex-col justify-between">
      <CardHeader
        eyebrow="Incident Analytics"
        title="Fall Activity & Response Breakdown"
        subtitle="Calculated directly from MySQL fall history records"
        action={
          <Tabs<'timeline' | 'breakdown'>
            value={viewMode}
            onChange={setViewMode}
            options={[
              { value: 'timeline', label: 'By Date' },
              { value: 'breakdown', label: 'By Room' },
            ]}
          />
        }
      />

      {falls.length === 0 ? (
        <div className="my-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
          <EmptyState
            icon={<BarChart3 className="h-5 w-5" />}
            title="No incident data to chart yet"
            description="Once falls or test incidents are recorded, daily counts and room patterns will appear here automatically."
            action={
              <Link to="/monitoring">
                <Button size="sm" variant="outline">
                  Open Live Monitor
                </Button>
              </Link>
            }
          />
        </div>
      ) : viewMode === 'timeline' ? (
        <div className="mt-5 space-y-4">
          <div className="flex h-44 items-end gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-4 pt-6 pb-3">
            {chartStats.timelineBars.map((bar) => {
              const heightPct = Math.max(14, Math.round((bar.count / chartStats.maxTimelineCount) * 100))
              return (
                <div key={bar.label} className="flex h-full flex-1 flex-col items-center justify-end gap-1.5">
                  <span className="text-[11px] font-bold text-[#1E293B]">{bar.count}</span>
                  <div className="flex w-full max-w-10 flex-1 items-end">
                    <div
                      className="w-full rounded-t-lg bg-[#2563EB] transition-all duration-300"
                      style={{ height: `${heightPct}%` }}
                      title={`${bar.label}: ${bar.count} incident(s)`}
                    />
                  </div>
                  <span className="max-w-full truncate text-[10px] font-medium text-[#64748B]">
                    {bar.label}
                  </span>
                </div>
              )
            })}
          </div>

          <div className="flex flex-wrap items-center gap-2 border-t border-[#E2ECF6] pt-3">
            <Badge variant="emergency">Active: {chartStats.activeCount}</Badge>
            <Badge variant="warning">Acknowledged: {chartStats.acknowledgedCount}</Badge>
            <Badge variant="safe">Resolved / Dismissed: {chartStats.resolvedCount}</Badge>
          </div>
        </div>
      ) : (
        <div className="mt-5 space-y-3">
          {chartStats.topRooms.map((item) => {
            const widthPct = Math.max(10, Math.round((item.count / chartStats.maxRoomCount) * 100))
            return (
              <div key={item.room} className="space-y-1">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold text-[#1E293B]">{item.room}</span>
                  <span className="font-mono text-[#64748B]">
                    {item.count} incident{item.count > 1 ? 's' : ''}
                  </span>
                </div>
                <div className="h-2.5 w-full overflow-hidden rounded-full bg-[#EBF3FE]">
                  <div
                    className="h-full rounded-full bg-[#0D9488] transition-all duration-300"
                    style={{ width: `${widthPct}%` }}
                  />
                </div>
              </div>
            )
          })}
          <div className="border-t border-[#E2ECF6] pt-3 text-right">
            <Link to="/analytics" className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
              Open full analytics →
            </Link>
          </div>
        </div>
      )}
    </Card>
  )
}
