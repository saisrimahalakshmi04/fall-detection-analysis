import { Edit3, PauseCircle, PlayCircle, RefreshCw, ShieldAlert, ShieldCheck, Watch } from 'lucide-react'
import { Badge, Button, Card } from '..'
import type { DashboardVitalsDto } from '../../types/backend.types'
import { cn } from '../../utils'

export interface SafetyHeroCardProps {
  vitals: DashboardVitalsDto | null
  activeFallCount: number
  isRefreshing: boolean
  isUpdatingMonitoring: boolean
  onRefresh: () => void
  onEditStatus: () => void
  onToggleMonitoring: () => void
}

export function SafetyHeroCard({
  vitals,
  activeFallCount,
  isRefreshing,
  isUpdatingMonitoring,
  onRefresh,
  onEditStatus,
  onToggleMonitoring,
}: SafetyHeroCardProps) {
  const statusText = vitals?.safety_status || 'Safe'
  const isEmergencyStatus =
    activeFallCount > 0 ||
    statusText.toLowerCase().includes('fall') ||
    statusText.toLowerCase().includes('emergency') ||
    statusText.toLowerCase().includes('alert')
  const isWarningStatus =
    !isEmergencyStatus &&
    (statusText.toLowerCase().includes('check') || statusText.toLowerCase().includes('attention'))
  const monitoringActive = (vitals?.monitoring_active ?? 1) === 1

  const headline =
    vitals?.safety_headline ||
    (isEmergencyStatus ? 'Active fall alert requires attention.' : 'All is well at home.')
  const subtext =
    vitals?.safety_subtext ||
    (monitoringActive
      ? 'Monitoring is active. Your care circle is connected and ready.'
      : 'Monitoring is currently paused. Resume anytime from this panel.')
  const connectedDevice = vitals?.connected_device || 'No wearable linked'

  return (
    <Card
      padding="lg"
      className={cn(
        'relative overflow-hidden border-none text-white shadow-(--shadow-sf-elevated)',
        isEmergencyStatus
          ? 'bg-linear-to-br from-[#7F1D1D] via-[#991B1B] to-[#0F2548]'
          : 'bg-linear-to-br from-[#0F2548] via-[#13325F] to-[#173A6E]',
      )}
    >
      <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
        <div className="min-w-0 flex-1 space-y-3">
          <div className="flex flex-wrap items-center gap-2">
            <Badge
              variant={isEmergencyStatus ? 'emergency' : isWarningStatus ? 'warning' : 'safe'}
              dot
              pulse={isEmergencyStatus}
            >
              {statusText}
            </Badge>

            <span className="inline-flex items-center gap-1.5 rounded-full bg-white/10 px-2.5 py-0.5 text-xs font-medium text-slate-200">
              <Watch className="h-3.5 w-3.5 text-[#5EEAD4]" aria-hidden="true" />
              <span>{connectedDevice}</span>
            </span>

            {activeFallCount > 0 && (
              <span className="inline-flex items-center gap-1 rounded-full bg-[#DC2626] px-2.5 py-0.5 text-xs font-bold text-white">
                <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
                <span>
                  {activeFallCount} active incident{activeFallCount > 1 ? 's' : ''}
                </span>
              </span>
            )}
          </div>

          <div>
            <h2 className="text-xl leading-snug font-bold tracking-tight text-white sm:text-2xl">
              {headline}
            </h2>
            <p className="mt-1 max-w-2xl text-sm leading-relaxed text-slate-200/90">{subtext}</p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 lg:shrink-0 lg:flex-col lg:items-end">
          <div className="flex flex-wrap items-center gap-2">
            <Button
              type="button"
              size="sm"
              variant={monitoringActive ? 'teal' : 'secondary'}
              isLoading={isUpdatingMonitoring}
              onClick={onToggleMonitoring}
              leftIcon={
                monitoringActive ? (
                  <PauseCircle className="h-3.5 w-3.5" />
                ) : (
                  <PlayCircle className="h-3.5 w-3.5" />
                )
              }
            >
              {monitoringActive ? 'Pause Monitoring' : 'Resume Monitoring'}
            </Button>

            <Button
              type="button"
              size="sm"
              variant="outline"
              onClick={onEditStatus}
              className="border-white/25 bg-white/10 text-white hover:border-white/40 hover:bg-white/20"
              leftIcon={<Edit3 className="h-3.5 w-3.5" />}
            >
              Update Status
            </Button>

            <Button
              type="button"
              size="sm"
              variant="outline"
              isLoading={isRefreshing}
              onClick={onRefresh}
              className="border-white/25 bg-white/10 text-white hover:border-white/40 hover:bg-white/20"
              aria-label="Refresh dashboard"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
            >
              Sync
            </Button>
          </div>

          <div className="flex items-center gap-1.5 text-[11px] text-slate-300">
            <ShieldCheck className="h-3.5 w-3.5 text-[#5EEAD4]" aria-hidden="true" />
            <span>
              {vitals?.updated_at ? `Last synced: ${vitals.updated_at}` : 'Connected to PHP backend'}
            </span>
          </div>
        </div>
      </div>
    </Card>
  )
}
