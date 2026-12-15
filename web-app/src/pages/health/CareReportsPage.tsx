import { Download, FileText, HeartPulse, Pill, Printer, RefreshCw, ShieldAlert } from 'lucide-react'
import { useMemo, useState } from 'react'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  PageHeader,
  StatCard,
  Tabs,
} from '../../components'
import { isActiveFallIncident, useDashboardData, useToast } from '../../hooks'
import { getApiErrorMessage } from '../../utils'

type ReportWindow = '7D' | '30D' | 'ALL'

function isWithinDays(dateString: string | undefined, days: number | null): boolean {
  if (!days || !dateString) return true
  const parsed = new Date(dateString)
  if (Number.isNaN(parsed.getTime())) return true
  const cutoff = Date.now() - days * 24 * 60 * 60 * 1000
  return parsed.getTime() >= cutoff
}

export function CareReportsPage() {
  const { showToast } = useToast()
  const { user, dataset, isLoading, isRefreshing, failedSources, refresh } = useDashboardData()
  const [windowFilter, setWindowFilter] = useState<ReportWindow>('30D')

  const daysLimit = windowFilter === '7D' ? 7 : windowFilter === '30D' ? 30 : null

  const filteredData = useMemo(() => {
    const falls = dataset.falls.filter((f) => isWithinDays(f.created_at || f.event_time, daysLimit))
    const doseLogs = dataset.doseLogs.filter((d) => isWithinDays(d.dose_date, daysLimit))
    const sosAlerts = dataset.sosHistory.filter((s) => isWithinDays(s.created_at, daysLimit))

    const takenDoses = doseLogs.filter((d) => (d.status || '').toUpperCase() === 'TAKEN').length
    const adherencePct =
      doseLogs.length > 0 ? Math.round((takenDoses / doseLogs.length) * 100) : null
    const resolvedFalls = falls.filter((f) => !isActiveFallIncident(f)).length

    return {
      falls,
      doseLogs,
      sosAlerts,
      takenDoses,
      adherencePct,
      resolvedFalls,
    }
  }, [dataset, daysLimit])

  const handleDownloadCsv = () => {
    try {
      const lines = [
        'Safe Fall Health & Care Report',
        `Account,${dataset.profile?.fullname || user?.fullname || ''},${user?.email || ''}`,
        `Timeframe,${windowFilter}`,
        `Safety Status,${dataset.vitals?.safety_status || 'Unknown'}`,
        `Heart Rate (bpm),${dataset.vitals?.heart_rate || ''}`,
        `SpO2 (%),${dataset.vitals?.blood_oxygen || ''}`,
        `Total Fall Incidents,${filteredData.falls.length}`,
        `Resolved Fall Incidents,${filteredData.resolvedFalls}`,
        `Dose Logs Recorded,${filteredData.doseLogs.length}`,
        `Doses Taken,${filteredData.takenDoses}`,
        `SOS Dispatches,${filteredData.sosAlerts.length}`,
        '',
        'Incident ID,Time,Location,Source,Status,Details',
        ...filteredData.falls.map((f) =>
          [f.incident_id, f.event_time || f.created_at, f.location, f.source_type, f.status, f.details]
            .map((cell) => `"${String(cell || '').replace(/"/g, '""')}"`)
            .join(','),
        ),
      ]
      const blob = new Blob([lines.join('\n')], { type: 'text/csv;charset=utf-8;' })
      const url = URL.createObjectURL(blob)
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.download = `safe-fall-report-${windowFilter.toLowerCase()}.csv`
      anchor.click()
      URL.revokeObjectURL(url)
      showToast({
        variant: 'success',
        title: 'Report exported',
        description: `Downloaded CSV report (${windowFilter}).`,
      })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Export failed',
        description: getApiErrorMessage(err, 'Could not generate CSV file.'),
      })
    }
  }

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={2} />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Clinical Care Summary"
        title="Health & Care Reports"
        description="Aggregated vitals, fall incidents, medication adherence, and SOS records from MySQL."
        actions={
          <>
            <Tabs<ReportWindow>
              value={windowFilter}
              onChange={setWindowFilter}
              options={[
                { value: '7D', label: '7 Days' },
                { value: '30D', label: '30 Days' },
                { value: 'ALL', label: 'All Time' },
              ]}
            />
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={refresh}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Button
              variant="outline"
              onClick={() => window.print()}
              leftIcon={<Printer className="h-4 w-4" />}
            >
              Print
            </Button>
            <Button
              variant="primary"
              onClick={handleDownloadCsv}
              leftIcon={<Download className="h-4 w-4" />}
            >
              Export CSV
            </Button>
          </>
        }
      />

      {failedSources.length > 0 && (
        <AlertBanner variant="warning" message={failedSources[0]} />
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Latest Vitals"
          value={dataset.vitals ? `${dataset.vitals.heart_rate} bpm` : '—'}
          unit={dataset.vitals ? `· ${dataset.vitals.blood_oxygen}% SpO2` : undefined}
          helper={dataset.vitals?.safety_status || 'Safe Fall Dashboard'}
          icon={<HeartPulse className="h-5 w-5" />}
          accent="teal"
        />
        <StatCard
          label={`Fall Incidents (${windowFilter})`}
          value={String(filteredData.falls.length)}
          unit={`${filteredData.resolvedFalls} resolved`}
          helper="Recorded fall_events entries"
          icon={<ShieldAlert className="h-5 w-5" />}
          accent="danger"
        />
        <StatCard
          label={`Medication Adherence (${windowFilter})`}
          value={filteredData.adherencePct !== null ? `${filteredData.adherencePct}%` : '—'}
          unit={`${filteredData.takenDoses}/${filteredData.doseLogs.length} doses`}
          helper={
            filteredData.doseLogs.length === 0
              ? 'No dose logs recorded in this range'
              : 'Based on recorded dose logs'
          }
          icon={<Pill className="h-5 w-5" />}
          accent="blue"
        />
        <StatCard
          label={`SOS Dispatches (${windowFilter})`}
          value={String(filteredData.sosAlerts.length)}
          unit="alerts"
          helper={`${dataset.contacts.length} emergency contact(s)`}
          icon={<FileText className="h-5 w-5" />}
          accent="amber"
        />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card padding="md">
          <CardHeader
            eyebrow="Patient & Safety Context"
            title="Account Health Profile"
            subtitle={user?.email}
            action={<Badge variant="info">{user?.role}</Badge>}
          />
          <div className="mt-4 divide-y divide-[#E2ECF6] text-xs">
            {[
              { label: 'Full Name', value: dataset.profile?.fullname || user?.fullname || '—' },
              { label: 'Phone', value: dataset.profile?.phone || 'Not set' },
              { label: 'Date of Birth', value: dataset.profile?.dob || 'Not set' },
              { label: 'Home Address', value: dataset.profile?.home_address || 'Not set' },
              { label: 'Connected Device', value: dataset.vitals?.connected_device || 'Not set' },
              {
                label: 'Active Cameras',
                value: `${dataset.cameras.length} camera(s) configured`,
              },
            ].map((row) => (
              <div key={row.label} className="flex items-center justify-between py-2.5">
                <span className="font-medium text-[#64748B]">{row.label}</span>
                <span className="font-semibold text-[#1E293B]">{row.value}</span>
              </div>
            ))}
          </div>
        </Card>

        <Card padding="md">
          <CardHeader
            eyebrow="Incident Summary"
            title="Recent Events Included in Report"
            subtitle={`${filteredData.falls.length} incident(s) in selected window`}
          />
          {filteredData.falls.length === 0 ? (
            <p className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF] p-6 text-center text-xs text-[#64748B]">
              No fall incidents recorded within this reporting window.
            </p>
          ) : (
            <div className="mt-4 space-y-2.5">
              {filteredData.falls.slice(0, 6).map((item) => (
                <div
                  key={item.id || item.incident_id}
                  className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 text-xs"
                >
                  <div className="min-w-0">
                    <div className="truncate font-bold text-[#1E293B]">
                      {item.location || 'Room'} · {item.event_time || item.created_at}
                    </div>
                    <div className="truncate text-[#64748B]">{item.details || item.source_type}</div>
                  </div>
                  <Badge variant={isActiveFallIncident(item) ? 'emergency' : 'safe'}>
                    {item.status}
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

