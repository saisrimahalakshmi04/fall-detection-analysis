import {
  Camera,
  Check,
  CheckCircle2,
  Edit3,
  Film,
  Image as ImageIcon,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  Upload,
} from 'lucide-react'
import { useCallback, useEffect, useMemo, useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardSkeleton,
  ConfirmDialog,
  DataTable,
  Dialog,
  Input,
  PageHeader,
  Select,
  Tabs,
  Textarea,
  type BadgeVariant,
  type TableColumn,
} from '../../components'
import {
  clearDashboardCache,
  fetchDashboardOutcome,
  isActiveFallIncident,
  useAuth,
  useDebounce,
  useToast,
} from '../../hooks'
import { fallService, type NormalizedFallRecord } from '../../services'
import { getApiErrorMessage } from '../../utils'

type StatusFilter = 'ALL' | 'ACTIVE' | 'ACKNOWLEDGED' | 'RESOLVED'

function getStatusVariant(record: NormalizedFallRecord): BadgeVariant {
  if (isActiveFallIncident(record)) return 'emergency'
  const status = (record.status || '').toLowerCase()
  if (status.includes('acknowledg')) return 'warning'
  if (status.includes('resolv') || status.includes('safe')) return 'safe'
  return 'neutral'
}

export function FallHistoryPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [records, setRecords] = useState<NormalizedFallRecord[]>([])
  const [searchQuery, setSearchQuery] = useState('')
  const debouncedSearch = useDebounce(searchQuery, 200)
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL')
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busyActionKey, setBusyActionKey] = useState<string | null>(null)

  const [mediaRecord, setMediaRecord] = useState<NormalizedFallRecord | null>(null)
  const [editingRecord, setEditingRecord] = useState<NormalizedFallRecord | null>(null)
  const [showAddModal, setShowAddModal] = useState(false)
  const [deletingRecord, setDeletingRecord] = useState<NormalizedFallRecord | null>(null)
  const [isDeleting, setIsDeleting] = useState(false)

  // Evidence file upload refs
  const uploadInputRef = useRef<HTMLInputElement | null>(null)
  const [uploadTargetRecord, setUploadTargetRecord] = useState<NormalizedFallRecord | null>(null)
  const [uploadProgress, setUploadProgress] = useState<number | null>(null)

  const loadHistory = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') {
        setIsRefreshing(true)
        clearDashboardCache(email)
        void fetchDashboardOutcome(email, { force: true })
      }
      setError(null)
      try {
        const list = await fallService.listHistory(email)
        setRecords(list)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Unable to load fall incident records.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadHistory('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadHistory])

  const counts = useMemo(() => {
    let active = 0
    let acknowledged = 0
    let resolved = 0
    for (const r of records) {
      const s = (r.status || '').toLowerCase()
      if (isActiveFallIncident(r)) active += 1
      else if (s.includes('acknowledg')) acknowledged += 1
      else resolved += 1
    }
    return { total: records.length, active, acknowledged, resolved }
  }, [records])

  const filteredRecords = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase()
    return records.filter((record) => {
      const s = (record.status || '').toLowerCase()
      if (statusFilter === 'ACTIVE' && !isActiveFallIncident(record)) return false
      if (statusFilter === 'ACKNOWLEDGED' && !s.includes('acknowledg')) return false
      if (
        statusFilter === 'RESOLVED' &&
        (isActiveFallIncident(record) || s.includes('acknowledg'))
      ) {
        return false
      }
      if (!q) return true
      return [
        record.incident_id,
        record.location,
        record.details,
        record.status,
        record.source_type,
        record.person_name,
        record.event_time,
      ]
        .filter(Boolean)
        .some((v) => String(v).toLowerCase().includes(q))
    })
  }, [records, debouncedSearch, statusFilter])

  const handleLifecycleAction = async (
    action: 'acknowledge' | 'resolve' | 'dismiss',
    record: NormalizedFallRecord,
  ) => {
    if (!email || busyActionKey) return
    const key = `${action}-${record.id}`
    setBusyActionKey(key)
    try {
      const actor = user?.fullname || 'Caregiver'
      if (action === 'acknowledge') {
        await fallService.acknowledgeEvent({
          email,
          id: record.id,
          incident_id: record.incident_id,
          acknowledged_by: actor,
        })
      } else if (action === 'resolve') {
        await fallService.resolveEvent({
          email,
          id: record.id,
          incident_id: record.incident_id,
          resolved_by: actor,
          resolution_notes: 'Confirmed safe via Fall History.',
        })
      } else {
        await fallService.dismissEvent({
          email,
          id: record.id,
          incident_id: record.incident_id,
          resolution_notes: 'Dismissed from Fall History.',
        })
      }
      showToast({
        variant: 'success',
        title: `Incident ${action === 'acknowledge' ? 'acknowledged' : action === 'resolve' ? 'resolved' : 'dismissed'}`,
        description: `${record.location || 'Incident'} updated.`,
      })
      await loadHistory('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Update failed',
        description: getApiErrorMessage(err, 'Could not update incident.'),
      })
    } finally {
      setBusyActionKey(null)
    }
  }

  const handleDeleteConfirm = async () => {
    if (!email || !deletingRecord || isDeleting) return
    setIsDeleting(true)
    try {
      await fallService.deleteEvent({
        email,
        id: deletingRecord.id,
        incident_id: deletingRecord.incident_id,
      })
      showToast({
        variant: 'info',
        title: 'Incident deleted',
        description: `${deletingRecord.incident_id || 'Record'} removed.`,
      })
      setDeletingRecord(null)
      await loadHistory('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Delete failed',
        description: getApiErrorMessage(err, 'Could not remove incident record.'),
      })
    } finally {
      setIsDeleting(false)
    }
  }

  const handleFileChosen = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file || !uploadTargetRecord || !email) return

    const lowerName = file.name.toLowerCase()
    const isVideo =
      file.type.startsWith('video/') ||
      lowerName.endsWith('.mp4') ||
      lowerName.endsWith('.mov') ||
      lowerName.endsWith('.webm')
    const isPhoto =
      file.type.startsWith('image/') ||
      lowerName.endsWith('.jpg') ||
      lowerName.endsWith('.jpeg') ||
      lowerName.endsWith('.png')

    if (!isPhoto && !isVideo) {
      showToast({
        variant: 'warning',
        title: 'Unsupported file format',
        description: 'PHP backend accepts jpg, jpeg, png, mp4, mov, and webm evidence files.',
      })
      return
    }

    setUploadProgress(0)
    try {
      await fallService.uploadEvidence({
        email,
        incidentId: uploadTargetRecord.incident_id || `INC-${uploadTargetRecord.id}`,
        mediaType: isVideo ? 'video' : 'photo',
        file,
        fileName: file.name,
        onUploadProgress: setUploadProgress,
      })
      showToast({
        variant: 'success',
        title: 'Evidence uploaded',
        description: `Attached ${isVideo ? 'video clip' : 'photo'} to ${uploadTargetRecord.incident_id}.`,
      })
      await loadHistory('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Upload failed',
        description: getApiErrorMessage(err, 'Failed to upload evidence file.'),
      })
    } finally {
      setUploadProgress(null)
      setUploadTargetRecord(null)
    }
  }

  const columns: TableColumn<NormalizedFallRecord>[] = [
    {
      key: 'incident',
      header: 'Incident & Time',
      render: (row) => (
        <div>
          <div className="font-semibold text-[#1E293B]">
            {row.event_time || row.created_at || 'Recorded event'}
          </div>
          <div className="font-mono text-[11px] text-[#64748B]">
            {row.incident_id || `ID #${row.id}`}
          </div>
        </div>
      ),
    },
    {
      key: 'location',
      header: 'Location & Details',
      render: (row) => (
        <div className="max-w-xs">
          <div className="font-semibold text-[#1E293B]">{row.location || 'Unspecified room'}</div>
          <div className="truncate text-xs text-[#64748B]">
            {row.source_type || 'Monitoring'}
            {row.details ? ` · ${row.details}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'evidence',
      header: 'Evidence',
      render: (row) => (
        <div className="flex flex-wrap items-center gap-1.5">
          {row.resolvedPhotoUrl && (
            <Button
              size="sm"
              variant="outline"
              onClick={() => setMediaRecord(row)}
              leftIcon={<ImageIcon className="h-3.5 w-3.5 text-[#2563EB]" />}
            >
              Photo
            </Button>
          )}
          {row.resolvedVideoUrl && (
            <Button
              size="sm"
              variant="outline"
              onClick={() => setMediaRecord(row)}
              leftIcon={<Film className="h-3.5 w-3.5 text-[#0F766E]" />}
            >
              Video
            </Button>
          )}
          <Button
            size="sm"
            variant="ghost"
            onClick={() => {
              setUploadTargetRecord(row)
              uploadInputRef.current?.click()
            }}
            leftIcon={<Upload className="h-3.5 w-3.5" />}
          >
            Attach
          </Button>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (row) => (
        <div className="space-y-1">
          <Badge
            variant={getStatusVariant(row)}
            dot={isActiveFallIncident(row)}
            pulse={isActiveFallIncident(row)}
          >
            {row.status || 'Recorded'}
          </Badge>
          {row.resolved_by && (
            <div className="text-[11px] text-[#64748B]">By {row.resolved_by}</div>
          )}
        </div>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (row) => {
        const s = (row.status || '').toLowerCase()
        const done = s.includes('resolv') || s.includes('dismiss')
        return (
          <div className="flex flex-wrap items-center justify-end gap-1.5">
            {!done && !s.includes('acknowledg') && (
              <Button
                size="sm"
                variant="secondary"
                isLoading={busyActionKey === `acknowledge-${row.id}`}
                onClick={() => void handleLifecycleAction('acknowledge', row)}
                leftIcon={<Check className="h-3 w-3" />}
              >
                Acknowledge
              </Button>
            )}
            {!done && (
              <Button
                size="sm"
                variant="teal"
                isLoading={busyActionKey === `resolve-${row.id}`}
                onClick={() => void handleLifecycleAction('resolve', row)}
                leftIcon={<CheckCircle2 className="h-3 w-3" />}
              >
                Resolve
              </Button>
            )}
            <button
              type="button"
              onClick={() => setEditingRecord(row)}
              className="cursor-pointer rounded-lg p-1.5 text-[#475569] hover:bg-[#EBF3FE] hover:text-[#2563EB]"
              title="Edit incident"
              aria-label="Edit incident"
            >
              <Edit3 className="h-4 w-4" />
            </button>
            <button
              type="button"
              onClick={() => setDeletingRecord(row)}
              className="cursor-pointer rounded-lg p-1.5 text-[#64748B] hover:bg-[#FEF2F2] hover:text-[#DC2626]"
              title="Delete incident"
              aria-label="Delete incident"
            >
              <Trash2 className="h-4 w-4" />
            </button>
          </div>
        )
      },
    },
  ]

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
      <input
        ref={uploadInputRef}
        type="file"
        accept="image/jpeg,image/png,video/mp4,video/quicktime,video/webm"
        className="hidden"
        onChange={handleFileChosen}
      />

      <PageHeader
        eyebrow="Safety & Incident Archive"
        title="Fall Incident History"
        description="Filter incidents, inspect captured photo/video evidence, and manage caregiver response actions."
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
            <Button
              variant="primary"
              onClick={() => setShowAddModal(true)}
              leftIcon={<Plus className="h-4 w-4" />}
            >
              Log Incident
            </Button>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      {uploadProgress !== null && (
        <AlertBanner
          variant="info"
          title="Uploading incident evidence..."
          message={`Upload progress: ${uploadProgress}%`}
        />
      )}

      {/* Search & Status Filters */}
      <Card padding="md">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <Tabs<StatusFilter>
            value={statusFilter}
            onChange={setStatusFilter}
            options={[
              { value: 'ALL', label: 'All', count: counts.total },
              { value: 'ACTIVE', label: 'Active', count: counts.active },
              { value: 'ACKNOWLEDGED', label: 'Acknowledged', count: counts.acknowledged },
              { value: 'RESOLVED', label: 'Resolved', count: counts.resolved },
            ]}
          />

          <div className="w-full lg:max-w-xs">
            <Input
              placeholder="Search room, ID, status, details..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              leftIcon={<Search className="h-4 w-4" />}
            />
          </div>
        </div>
      </Card>

      {/* Incidents Table */}
      <DataTable
        columns={columns}
        data={filteredRecords}
        rowKey={(row) => String(row.id || row.incident_id)}
        emptyTitle="No matching fall incidents"
        emptyDescription="Adjust your search filter or log a new incident record."
        emptyAction={
          <Button variant="outline" size="sm" onClick={() => setShowAddModal(true)}>
            Log Incident
          </Button>
        }
      />

      {/* Evidence Lightbox & Video Dialog */}
      <Dialog
        open={Boolean(mediaRecord)}
        onClose={() => setMediaRecord(null)}
        title={`Evidence · ${mediaRecord?.location || 'Incident'}`}
        subtitle={`${mediaRecord?.incident_id || ''} · ${mediaRecord?.event_time || ''}`}
        size="lg"
      >
        <div className="space-y-4">
          {mediaRecord?.resolvedPhotoUrl && (
            <div>
              <div className="mb-1.5 flex items-center gap-1.5 text-xs font-bold text-[#1E293B]">
                <Camera className="h-4 w-4 text-[#2563EB]" />
                <span>Captured Photo</span>
              </div>
              <img
                src={mediaRecord.resolvedPhotoUrl}
                alt="Incident photo evidence"
                loading="lazy"
                decoding="async"
                className="max-h-[420px] w-full rounded-xl border border-[#E2ECF6] bg-[#0F2548] object-contain"
              />
            </div>
          )}

          {mediaRecord?.resolvedVideoUrl && (
            <div>
              <div className="mb-1.5 flex items-center gap-1.5 text-xs font-bold text-[#1E293B]">
                <Film className="h-4 w-4 text-[#0F766E]" />
                <span>Recorded Video Clip</span>
              </div>
              <video
                src={mediaRecord.resolvedVideoUrl}
                controls
                autoPlay
                className="max-h-[420px] w-full rounded-xl border border-[#E2ECF6] bg-black"
              />
            </div>
          )}
        </div>
      </Dialog>

      {/* Add Incident Modal */}
      <AddIncidentModal
        open={showAddModal}
        email={email}
        defaultPerson={user?.fullname || 'Patient'}
        onClose={() => setShowAddModal(false)}
        onSaved={() => loadHistory('refresh')}
      />

      {/* Edit Incident Modal */}
      <EditIncidentModal
        open={Boolean(editingRecord)}
        email={email}
        record={editingRecord}
        onClose={() => setEditingRecord(null)}
        onSaved={() => loadHistory('refresh')}
      />

      {/* Delete Confirmation */}
      <ConfirmDialog
        open={Boolean(deletingRecord)}
        onClose={() => setDeletingRecord(null)}
        onConfirm={() => void handleDeleteConfirm()}
        title="Delete Incident Record"
        description={`Permanently remove incident "${deletingRecord?.incident_id || deletingRecord?.id || ''}" from fall history?`}
        confirmLabel="Delete"
        variant="danger"
        isLoading={isDeleting}
      />
    </div>
  )
}

function AddIncidentModal({
  open,
  email,
  defaultPerson,
  onClose,
  onSaved,
}: {
  open: boolean
  email: string
  defaultPerson: string
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  if (!open) return null
  return (
    <AddIncidentModalInner
      email={email}
      defaultPerson={defaultPerson}
      onClose={onClose}
      onSaved={onSaved}
    />
  )
}

function AddIncidentModalInner({
  email,
  defaultPerson,
  onClose,
  onSaved,
}: {
  email: string
  defaultPerson: string
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  const { showToast } = useToast()
  const [location, setLocation] = useState('Living Room')
  const [status, setStatus] = useState('Emergency')
  const [details, setDetails] = useState('Manual incident entry recorded from Safe Fall web.')
  const [evidenceFile, setEvidenceFile] = useState<File | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving) return
    setError(null)
    setIsSaving(true)

    const incidentId = `INC-${Date.now()}`
    try {
      await fallService.addIncident({
        email,
        incident_id: incidentId,
        person_name: defaultPerson,
        event_time: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        location: location.trim() || 'Living Room',
        status,
        details: details.trim(),
        source_type: 'Web Portal',
        is_red_dot: status === 'Resolved' ? 0 : 1,
      })

      if (evidenceFile) {
        const isVideo = evidenceFile.type.startsWith('video/')
        await fallService.uploadEvidence({
          email,
          incidentId,
          mediaType: isVideo ? 'video' : 'photo',
          file: evidenceFile,
          fileName: evidenceFile.name,
        })
      }

      showToast({
        variant: 'success',
        title: 'Incident logged',
        description: `Created incident ${incidentId}.`,
      })
      await onSaved()
      onClose()
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to save incident record.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title="Log Fall Incident"
      subtitle="Create an incident record in MySQL with optional photo/video evidence."
      size="sm"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        <Input
          label="Room / Location"
          value={location}
          onChange={(e) => setLocation(e.target.value)}
          disabled={isSaving}
          required
        />

        <Select
          label="Initial status"
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          options={[
            { value: 'Emergency', label: 'Emergency' },
            { value: 'Active', label: 'Active' },
            { value: 'Resolved', label: 'Resolved' },
          ]}
          disabled={isSaving}
        />

        <Textarea
          label="Incident notes"
          rows={3}
          value={details}
          onChange={(e) => setDetails(e.target.value)}
          disabled={isSaving}
        />

        <div className="space-y-1">
          <label className="block text-xs font-semibold text-[#1E293B]">
            Optional photo/video evidence
          </label>
          <input
            type="file"
            accept="image/jpeg,image/png,video/mp4,video/webm"
            onChange={(e) => setEvidenceFile(e.target.files?.[0] ?? null)}
            className="block w-full text-xs text-[#475569]"
            disabled={isSaving}
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSaving}>
            Save Incident
          </Button>
        </div>
      </form>
    </Dialog>
  )
}

function EditIncidentModal({
  open,
  email,
  record,
  onClose,
  onSaved,
}: {
  open: boolean
  email: string
  record: NormalizedFallRecord | null
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  if (!open || !record) return null
  return <EditIncidentModalInner email={email} record={record} onClose={onClose} onSaved={onSaved} />
}

function EditIncidentModalInner({
  email,
  record,
  onClose,
  onSaved,
}: {
  email: string
  record: NormalizedFallRecord
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  const { showToast } = useToast()
  const [status, setStatus] = useState(record.status || 'Active')
  const [location, setLocation] = useState(record.location || '')
  const [details, setDetails] = useState(record.details || '')
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving) return
    setIsSaving(true)
    setError(null)
    try {
      await fallService.editEvent({
        email,
        id: record.id,
        status: status.trim(),
        location: location.trim() || 'Unspecified',
        details: details.trim(),
      })
      showToast({
        variant: 'success',
        title: 'Incident updated',
        description: `${record.incident_id || `ID #${record.id}`} saved.`,
      })
      await onSaved()
      onClose()
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to update incident.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title="Edit Incident Details"
      subtitle={record.incident_id || `Record #${record.id}`}
      size="sm"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        <Select
          label="Status"
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          options={[
            { value: 'Emergency', label: 'Emergency' },
            { value: 'Active', label: 'Active' },
            { value: 'Acknowledged', label: 'Acknowledged' },
            { value: 'Resolved', label: 'Resolved' },
            { value: 'Dismissed', label: 'Dismissed' },
          ]}
          disabled={isSaving}
        />

        <Input
          label="Location"
          value={location}
          onChange={(e) => setLocation(e.target.value)}
          disabled={isSaving}
          required
        />

        <Textarea
          label="Details"
          rows={3}
          value={details}
          onChange={(e) => setDetails(e.target.value)}
          disabled={isSaving}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSaving}>
            Update
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
