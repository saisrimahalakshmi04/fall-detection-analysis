import { ArrowLeft, RefreshCw, Search } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardSkeleton,
  DataTable,
  Input,
  PageHeader,
  Tabs,
  type BadgeVariant,
  type TableColumn,
} from '../../components'
import { useAuth, useDebounce } from '../../hooks'
import { medicationService } from '../../services'
import type { MedicationDoseLogDto } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

type HistoryStatusFilter = 'ALL' | 'TAKEN' | 'SKIPPED' | 'MISSED'

function statusBadgeVariant(status: string): BadgeVariant {
  const s = status.toUpperCase()
  if (s === 'TAKEN') return 'safe'
  if (s === 'SKIPPED') return 'warning'
  if (s === 'MISSED') return 'emergency'
  return 'neutral'
}

export function MedicationHistoryPage() {
  const { user } = useAuth()
  const email = user?.email?.trim() ?? ''

  const [history, setHistory] = useState<MedicationDoseLogDto[]>([])
  const [statusFilter, setStatusFilter] = useState<HistoryStatusFilter>('ALL')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [searchQuery, setSearchQuery] = useState('')
  const debouncedStartDate = useDebounce(startDate, 250)
  const debouncedEndDate = useDebounce(endDate, 250)
  const debouncedSearch = useDebounce(searchQuery, 200)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadHistory = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') setIsRefreshing(true)
      setError(null)
      try {
        const list = await medicationService.fetchHistory({
          email,
          start_date: debouncedStartDate || undefined,
          end_date: debouncedEndDate || undefined,
          status: statusFilter,
        })
        setHistory(list)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Failed to fetch dose history.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email, debouncedStartDate, debouncedEndDate, statusFilter],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadHistory('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadHistory])

  const filteredHistory = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase()
    if (!q) return history
    return history.filter((item) =>
      [
        item.medication_name_snapshot,
        item.dosage_snapshot,
        item.instructions_snapshot,
        item.dose_date,
        item.status,
      ]
        .filter(Boolean)
        .some((v) => String(v).toLowerCase().includes(q)),
    )
  }, [history, debouncedSearch])

  const columns: TableColumn<MedicationDoseLogDto>[] = [
    {
      key: 'date',
      header: 'Dose Date',
      render: (row) => (
        <div>
          <div className="font-mono text-xs font-semibold text-[#1E293B]">{row.dose_date}</div>
          <div className="text-[11px] text-[#64748B]">{row.scheduled_time_snapshot}</div>
        </div>
      ),
    },
    {
      key: 'medication',
      header: 'Medication & Dosage',
      render: (row) => (
        <div>
          <div className="font-bold text-[#1E293B]">{row.medication_name_snapshot}</div>
          <div className="text-xs text-[#64748B]">
            {row.dosage_snapshot} · {row.tablet_count_snapshot}
          </div>
        </div>
      ),
    },
    {
      key: 'actual',
      header: 'Logged Time',
      render: (row) => (
        <span className="text-xs text-[#475569]">{row.actual_taken_time || '—'}</span>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (row) => (
        <Badge variant={statusBadgeVariant(row.status)}>{row.status}</Badge>
      ),
    },
  ]

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Medication Audit Log"
        title="Dose History"
        description="Historical medication logs queried from /api/medication/medication_history.php."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={() => void loadHistory('refresh')}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Link to="/medications">
              <Button variant="outline" leftIcon={<ArrowLeft className="h-4 w-4" />}>
                Schedule
              </Button>
            </Link>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      <Card padding="md" className="space-y-4">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <Tabs<HistoryStatusFilter>
            value={statusFilter}
            onChange={setStatusFilter}
            options={[
              { value: 'ALL', label: 'All' },
              { value: 'TAKEN', label: 'Taken' },
              { value: 'SKIPPED', label: 'Skipped' },
              { value: 'MISSED', label: 'Missed' },
            ]}
          />

          <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
            <Input
              type="date"
              aria-label="Start date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
            />
            <Input
              type="date"
              aria-label="End date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
            />
            <Input
              placeholder="Search medication..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              leftIcon={<Search className="h-4 w-4" />}
            />
          </div>
        </div>
      </Card>

      <DataTable
        columns={columns}
        data={filteredHistory}
        rowKey={(row) => String(row.id)}
        emptyTitle="No medication history found"
        emptyDescription="Logged doses (Taken, Skipped, or Missed) will appear here."
      />
    </div>
  )
}

