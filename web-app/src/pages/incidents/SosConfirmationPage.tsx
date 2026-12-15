import { CheckCircle2, Info, MapPin, Phone, RefreshCw, ShieldAlert } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  DataTable,
  PageHeader,
  type TableColumn,
} from '../../components'
import { useAuth } from '../../hooks'
import { sosService } from '../../services'
import type { EmergencyContactDto, SendSosResponse, SosHistoryRecordDto } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

interface SosConfirmationState {
  sosResult?: SendSosResponse
}

export function SosConfirmationPage() {
  const location = useLocation()
  const state = (location.state as SosConfirmationState | null) ?? null
  const { user } = useAuth()
  const email = user?.email?.trim() ?? ''

  const [contacts, setContacts] = useState<EmergencyContactDto[]>([])
  const [history, setHistory] = useState<SosHistoryRecordDto[]>([])
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [error, setError] = useState<string | null>(null)

  const loadData = useCallback(async () => {
    if (!email) return
    setError(null)
    try {
      const [cList, hList] = await Promise.all([
        sosService.listContacts(email),
        sosService.listSosHistory(email),
      ])
      setContacts(cList)
      setHistory(hList)
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to load SOS delivery history.'))
    } finally {
      setIsLoading(false)
    }
  }, [email])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadData()
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadData])

  const latestDispatch = state?.sosResult
  const latestRecord = history[0] ?? null

  const columns: TableColumn<SosHistoryRecordDto>[] = [
    {
      key: 'created_at',
      header: 'Timestamp',
      render: (row) => <span className="font-mono text-xs text-[#1E293B]">{row.created_at}</span>,
    },
    {
      key: 'location_text',
      header: 'Location & Message',
      render: (row) => (
        <div>
          <div className="font-semibold text-[#1E293B]">{row.location_text || 'Unspecified'}</div>
          <div className="max-w-xs truncate text-xs text-[#64748B]">{row.message}</div>
        </div>
      ),
    },
    {
      key: 'contacts',
      header: 'Recipients',
      render: (row) => (
        <span className="text-xs font-medium text-[#1E293B]">
          {row.delivered_count}/{row.total_contacts} delivered
        </span>
      ),
    },
    {
      key: 'status',
      header: 'Delivery Status',
      render: (row) => (
        <Badge variant={row.delivery_status === 'DELIVERED' ? 'safe' : 'warning'}>
          {row.delivery_status}
        </Badge>
      ),
    },
  ]

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={4} />
        <CardSkeleton lines={5} />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Emergency Response"
        title="SOS Delivery Confirmation & Log"
        actions={
          <>
            <Button
              variant="outline"
              onClick={() => void loadData()}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Link to="/contacts">
              <Button variant="primary">Manage Contacts</Button>
            </Link>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      {/* Latest Dispatch Banner */}
      {(latestDispatch || latestRecord) && (
        <Card padding="lg" className="border-[#BBF7D0] bg-[#F0FDF4]">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-3">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-[#16A34A] text-white">
                <CheckCircle2 className="h-5 w-5" />
              </div>
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-lg font-bold text-[#14532D]">
                    {latestDispatch
                      ? 'SOS Alert Logged'
                      : `Latest SOS · ${latestRecord?.created_at}`}
                  </h2>
                  <Badge variant="warning">
                    {latestDispatch?.delivery_status || latestRecord?.delivery_status}
                  </Badge>
                </div>
                <p className="mt-1 text-xs leading-relaxed text-[#166534]">
                  {latestDispatch?.message || latestRecord?.provider_summary || latestRecord?.message}
                </p>
              </div>
            </div>

            <Link to="/live-location">
              <Button variant="outline" size="sm" leftIcon={<MapPin className="h-4 w-4" />}>
                Share Live Location
              </Button>
            </Link>
          </div>
        </Card>
      )}

      {/* Honest Gateway Info */}
      <AlertBanner
        variant="info"
        title="Backend SOS Dispatch Status"
        message={
          <span className="inline-flex items-start gap-1.5">
            <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
            <span>
              <code>send_sos.php</code> logs SOS dispatches, recipient records, and caregiver notifications in MySQL. Use direct phone call links below if immediate voice contact is needed.
            </span>
          </span>
        }
      />

      {/* Saved Emergency Contacts Quick Call List */}
      <Card padding="md">
        <CardHeader
          eyebrow="Direct Responder Links"
          title="Emergency Contacts"
          subtitle="Tap to call responders directly from a mobile or VoIP-enabled device"
          action={
            <Link to="/emergency-alert" className="text-xs font-semibold text-[#DC2626]">
              Send another SOS →
            </Link>
          }
        />
        {contacts.length === 0 ? (
          <p className="mt-4 text-xs text-[#64748B]">
            No emergency contacts saved yet. Add responders on the Emergency Contacts page.
          </p>
        ) : (
          <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {contacts.map((c) => (
              <div
                key={c.id}
                className="flex items-center justify-between gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3.5"
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-1.5">
                    <span className="truncate text-sm font-bold text-[#1E293B]">
                      {c.contact_name}
                    </span>
                    {c.is_primary && <Badge variant="info">Primary</Badge>}
                  </div>
                  <div className="text-xs text-[#64748B]">
                    {c.relationship} · {c.full_phone}
                  </div>
                </div>
                <a
                  href={`tel:${c.full_phone.replace(/\s+/g, '')}`}
                  className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#2563EB] text-white transition-colors hover:bg-[#1D4ED8]"
                  aria-label={`Call ${c.contact_name}`}
                >
                  <Phone className="h-4 w-4" />
                </a>
              </div>
            ))}
          </div>
        )}
      </Card>

      {/* SOS History Table */}
      <Card padding="md">
        <CardHeader
          eyebrow="Audit Log"
          title="SOS Dispatch History"
          subtitle="Fetched from /api/sos/sos_history.php"
          className="mb-4"
        />
        <DataTable
          columns={columns}
          data={history}
          rowKey={(row) => String(row.id)}
          emptyTitle="No SOS alerts dispatched"
          emptyDescription="Emergency SOS triggers will be recorded here with delivery timestamps."
          emptyAction={
            <Link to="/emergency-alert">
              <Button size="sm" variant="danger" leftIcon={<ShieldAlert className="h-3.5 w-3.5" />}>
                Open SOS Trigger
              </Button>
            </Link>
          }
        />
      </Card>
    </div>
  )
}
