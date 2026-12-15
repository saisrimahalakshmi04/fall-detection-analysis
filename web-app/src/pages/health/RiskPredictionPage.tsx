import { AlertTriangle, CheckCircle2, Compass, HeartPulse, Pill, RefreshCw, ShieldAlert } from 'lucide-react'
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
} from '../../components'
import { useDashboardData } from '../../hooks'

export function RiskPredictionPage() {
  const { dataset, computed, isLoading, isRefreshing, failedSources, refresh } = useDashboardData()

  const factors = useMemo(() => {
    const activeFalls = computed.activeFalls.length
    const totalFalls = dataset.falls.length
    const totalMeds = computed.totalMedicationsCount
    const takenMeds = computed.takenTodayCount
    const monitoringActive = (dataset.vitals?.monitoring_active ?? 1) === 1
    const contactsCount = dataset.contacts.length

    const hasRealActivity =
      totalFalls > 0 || totalMeds > 0 || contactsCount > 0 || Boolean(dataset.vitals)

    const items = [
      {
        title: 'Recorded Fall Incidents',
        detail: `${activeFalls} unresolved / ${totalFalls} total incident(s) stored in MySQL`,
        status: activeFalls > 0 ? 'Attention' : totalFalls > 0 ? 'Monitored' : 'Clear',
        variant: (activeFalls > 0 ? 'emergency' : totalFalls > 0 ? 'warning' : 'safe') as
          | 'emergency'
          | 'warning'
          | 'safe',
        icon: ShieldAlert,
      },
      {
        title: 'Today Medication Adherence',
        detail:
          totalMeds > 0
            ? `${takenMeds} of ${totalMeds} scheduled medication(s) marked taken today`
            : 'No medications scheduled yet',
        status:
          totalMeds === 0
            ? 'Unconfigured'
            : takenMeds === totalMeds
              ? 'On Track'
              : 'Pending Doses',
        variant: (
          totalMeds === 0 ? 'neutral' : takenMeds === totalMeds ? 'safe' : 'warning'
        ) as 'neutral' | 'safe' | 'warning',
        icon: Pill,
      },
      {
        title: 'Continuous Monitoring Coverage',
        detail: monitoringActive
          ? `Monitoring active (${dataset.cameras.length} camera station(s) configured)`
          : 'Monitoring currently paused in dashboard settings',
        status: monitoringActive ? 'Active' : 'Paused',
        variant: (monitoringActive ? 'safe' : 'warning') as 'safe' | 'warning',
        icon: HeartPulse,
      },
      {
        title: 'Emergency Care Circle Readiness',
        detail:
          contactsCount > 0
            ? `${contactsCount} emergency responder contact(s) registered`
            : 'No emergency contacts saved yet',
        status: contactsCount > 0 ? 'Ready' : 'Action Needed',
        variant: (contactsCount > 0 ? 'safe' : 'emergency') as 'safe' | 'emergency',
        icon: contactsCount > 0 ? CheckCircle2 : AlertTriangle,
      },
    ]

    return { hasRealActivity, items }
  }, [dataset, computed])

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Preventive Safety Signals"
        title="AI Risk & Readiness Insights"
        description="Fact-based safety readiness signals derived directly from your live Safe Fall records."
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
            <Link to="/safety-tips">
              <Button variant="primary" leftIcon={<Compass className="h-4 w-4" />}>
                Home Safety Guide
              </Button>
            </Link>
          </>
        }
      />

      {failedSources.length > 0 && <AlertBanner variant="warning" message={failedSources[0]} />}

      <AlertBanner
        variant="info"
        title="Non-Diagnostic Readiness Summary"
        message="These readiness indicators reflect actual records stored in your Safe Fall database (fall history, medication logs, monitoring toggle, and saved contacts) and are not a clinical diagnosis."
      />

      {!factors.hasRealActivity ? (
        <Card padding="lg">
          <EmptyState
            icon={<HeartPulse className="h-6 w-6" />}
            title="Insufficient activity data"
            description="Record vitals, add emergency contacts, or enable cameras to view readiness indicators."
          />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {factors.items.map((factor) => {
            const Icon = factor.icon
            return (
              <Card key={factor.title} padding="md">
                <CardHeader
                  title={factor.title}
                  subtitle={factor.detail}
                  action={<Badge variant={factor.variant}>{factor.status}</Badge>}
                />
                <div className="mt-4 flex items-center gap-2 text-xs text-[#64748B]">
                  <Icon className="h-4 w-4 text-[#2563EB]" />
                  <span>Calculated directly from live MySQL tables</span>
                </div>
              </Card>
            )
          })}
        </div>
      )}
    </div>
  )
}

