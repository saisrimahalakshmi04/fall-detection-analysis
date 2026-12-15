import { Edit3, Phone, Plus, RefreshCw, Search, Star, Trash2, Users } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Avatar,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  ConfirmDialog,
  DataTable,
  Dialog,
  EmptyState,
  Input,
  PageHeader,
  Select,
  type TableColumn,
} from '../../components'
import { clearDashboardCache, useAuth, useDebounce, useToast } from '../../hooks'
import { sosService } from '../../services'
import type { EmergencyContactDto, SosHistoryRecordDto } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

const RELATIONSHIP_OPTIONS = [
  { value: 'Family', label: 'Family' },
  { value: 'Caregiver', label: 'Caregiver' },
  { value: 'Spouse', label: 'Spouse / Partner' },
  { value: 'Child', label: 'Son / Daughter' },
  { value: 'Doctor', label: 'Doctor / Physician' },
  { value: 'Neighbor', label: 'Neighbor' },
]

export function ContactsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [contacts, setContacts] = useState<EmergencyContactDto[]>([])
  const [sosHistory, setSosHistory] = useState<SosHistoryRecordDto[]>([])
  const [searchQuery, setSearchQuery] = useState('')
  const debouncedSearch = useDebounce(searchQuery, 200)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const [showModal, setShowModal] = useState(false)
  const [editingContact, setEditingContact] = useState<EmergencyContactDto | null>(null)
  const [deletingContact, setDeletingContact] = useState<EmergencyContactDto | null>(null)
  const [isDeleting, setIsDeleting] = useState(false)

  const loadContacts = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') setIsRefreshing(true)
      setError(null)
      try {
        const [cList, hList] = await Promise.all([
          sosService.listContacts(email),
          sosService.listSosHistory(email),
        ])
        setContacts(cList)
        setSosHistory(hList)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Failed to fetch emergency contacts.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadContacts('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadContacts])

  const filteredContacts = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase()
    if (!q) return contacts
    return contacts.filter((c) =>
      [c.contact_name, c.full_phone, c.phone_number, c.relationship]
        .filter(Boolean)
        .some((v) => v.toLowerCase().includes(q)),
    )
  }, [contacts, debouncedSearch])

  const handleSetPrimary = async (contact: EmergencyContactDto) => {
    if (!email || contact.is_primary) return
    try {
      await sosService.updateContact({
        id: contact.id,
        email,
        contact_name: contact.contact_name,
        country_code: contact.country_code,
        phone_number: contact.phone_number,
        relationship: contact.relationship,
        is_primary: true,
      })
      showToast({
        variant: 'success',
        title: 'Primary responder updated',
        description: `${contact.contact_name} is now your primary emergency contact.`,
      })
      clearDashboardCache(email)
      await loadContacts('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Update failed',
        description: getApiErrorMessage(err, 'Could not update primary responder.'),
      })
    }
  }

  const handleDelete = async () => {
    if (!email || !deletingContact || isDeleting) return
    setIsDeleting(true)
    try {
      await sosService.deleteContact(deletingContact.id, email)
      showToast({
        variant: 'info',
        title: 'Contact removed',
        description: `${deletingContact.contact_name} was deleted.`,
      })
      setDeletingContact(null)
      clearDashboardCache(email)
      await loadContacts('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Delete failed',
        description: getApiErrorMessage(err, 'Could not delete contact.'),
      })
    } finally {
      setIsDeleting(false)
    }
  }

  const historyColumns: TableColumn<SosHistoryRecordDto>[] = [
    {
      key: 'created_at',
      header: 'Dispatched At',
      render: (row) => <span className="font-mono text-xs">{row.created_at}</span>,
    },
    {
      key: 'location',
      header: 'Location',
      render: (row) => <span className="text-xs font-semibold">{row.location_text}</span>,
    },
    {
      key: 'contacts',
      header: 'Targeted Contacts',
      render: (row) => (
        <span className="text-xs">
          {row.delivered_count}/{row.total_contacts} delivered
        </span>
      ),
    },
    {
      key: 'status',
      header: 'Status',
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
        <CardSkeleton lines={2} />
        <CardSkeleton lines={5} />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Care Circle & Responders"
        title="Emergency Contacts"
        description="Trusted caregivers and family numbers notified whenever SOS alerts trigger."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={() => void loadContacts('refresh')}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Button
              variant="primary"
              onClick={() => {
                setEditingContact(null)
                setShowModal(true)
              }}
              leftIcon={<Plus className="h-4 w-4" />}
            >
              Add Contact
            </Button>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      <Card padding="md">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="text-xs font-semibold text-[#475569]">
            {contacts.length} emergency contact{contacts.length === 1 ? '' : 's'} registered in MySQL
          </div>
          <div className="w-full sm:max-w-xs">
            <Input
              placeholder="Search name, relationship, phone..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              leftIcon={<Search className="h-4 w-4" />}
            />
          </div>
        </div>
      </Card>

      {filteredContacts.length === 0 ? (
        <Card padding="lg">
          <EmptyState
            icon={<Users className="h-6 w-6" />}
            title={contacts.length === 0 ? 'No emergency contacts yet' : 'No contacts match search'}
            description={
              contacts.length === 0
                ? 'Add at least one family member or caregiver so SOS emergency alerts know who to notify.'
                : 'Clear your search query to see all saved contacts.'
            }
            action={
              <Button
                onClick={() => {
                  setEditingContact(null)
                  setShowModal(true)
                }}
              >
                Add Emergency Contact
              </Button>
            }
          />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
          {filteredContacts.map((contact) => (
            <Card key={contact.id} padding="md" className="flex flex-col justify-between gap-4">
              <div className="flex items-start justify-between gap-3">
                <div className="flex min-w-0 items-center gap-3">
                  <Avatar name={contact.contact_name} size="md" />
                  <div className="min-w-0">
                    <div className="truncate text-sm font-bold text-[#1E293B]">
                      {contact.contact_name}
                    </div>
                    <div className="text-xs text-[#64748B]">{contact.relationship}</div>
                  </div>
                </div>
                {contact.is_primary ? (
                  <Badge variant="info">
                    <Star className="mr-1 inline h-3 w-3" />
                    Primary
                  </Badge>
                ) : (
                  <button
                    type="button"
                    onClick={() => void handleSetPrimary(contact)}
                    className="cursor-pointer rounded-lg px-2 py-1 text-[11px] font-semibold text-[#2563EB] hover:bg-[#EBF3FE]"
                  >
                    Set Primary
                  </button>
                )}
              </div>

              <div className="rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 font-mono text-sm font-semibold text-[#1E293B]">
                {contact.full_phone || `${contact.country_code} ${contact.phone_number}`}
              </div>

              <div className="flex items-center justify-between gap-2 border-t border-[#E2ECF6] pt-3">
                <a
                  href={`tel:${(contact.full_phone || contact.phone_number).replace(/\s+/g, '')}`}
                  className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0F766E] hover:text-[#0D9488]"
                >
                  <Phone className="h-3.5 w-3.5" />
                  <span>Call</span>
                </a>

                <div className="flex items-center gap-1.5">
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setEditingContact(contact)
                      setShowModal(true)
                    }}
                    leftIcon={<Edit3 className="h-3.5 w-3.5" />}
                  >
                    Edit
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() => setDeletingContact(contact)}
                    className="text-[#DC2626] hover:bg-[#FEF2F2] hover:text-[#B91C1C]"
                    aria-label={`Remove ${contact.contact_name}`}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </Button>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* SOS Dispatch History Preview */}
      <Card padding="md">
        <CardHeader
          eyebrow="Recent Dispatches"
          title="SOS Alert History"
          subtitle="Alerts logged via /api/sos/sos_history.php"
          action={
            <Link to="/sos-confirmation" className="text-xs font-semibold text-[#2563EB]">
              Full SOS log →
            </Link>
          }
          className="mb-4"
        />
        <DataTable
          columns={historyColumns}
          data={sosHistory.slice(0, 5)}
          rowKey={(row) => String(row.id)}
          emptyTitle="No SOS alerts recorded"
          emptyDescription="Whenever an SOS alert is dispatched, delivery attempts appear here."
        />
      </Card>

      <ContactFormModal
        open={showModal}
        email={email}
        editingContact={editingContact}
        onClose={() => setShowModal(false)}
        onSaved={() => loadContacts('refresh')}
      />

      <ConfirmDialog
        open={Boolean(deletingContact)}
        onClose={() => setDeletingContact(null)}
        onConfirm={() => void handleDelete()}
        title="Remove Emergency Contact"
        description={`Remove "${deletingContact?.contact_name ?? ''}" from your emergency contacts list?`}
        confirmLabel="Remove"
        variant="danger"
        isLoading={isDeleting}
      />
    </div>
  )
}

function ContactFormModal({
  open,
  email,
  editingContact,
  onClose,
  onSaved,
}: {
  open: boolean
  email: string
  editingContact: EmergencyContactDto | null
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  if (!open) return null
  return (
    <ContactFormModalInner
      email={email}
      editingContact={editingContact}
      onClose={onClose}
      onSaved={onSaved}
    />
  )
}

function ContactFormModalInner({
  email,
  editingContact,
  onClose,
  onSaved,
}: {
  email: string
  editingContact: EmergencyContactDto | null
  onClose: () => void
  onSaved: () => Promise<void>
}) {
  const { showToast } = useToast()
  const isEditing = Boolean(editingContact)

  const [name, setName] = useState(editingContact?.contact_name ?? '')
  const [countryCode, setCountryCode] = useState(editingContact?.country_code ?? '+91')
  const [phone, setPhone] = useState(editingContact?.phone_number ?? '')
  const [relationship, setRelationship] = useState(editingContact?.relationship ?? 'Family')
  const [isPrimary, setIsPrimary] = useState(Boolean(editingContact?.is_primary))
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving) return
    if (!name.trim()) {
      setError('Contact name is required.')
      return
    }
    if (phone.replace(/\D/g, '').length < 6) {
      setError('Enter a valid phone number.')
      return
    }

    setError(null)
    setIsSaving(true)
    try {
      if (editingContact) {
        await sosService.updateContact({
          id: editingContact.id,
          email,
          contact_name: name.trim(),
          country_code: countryCode.trim() || '+91',
          phone_number: phone.trim(),
          relationship,
          is_primary: isPrimary,
        })
      } else {
        await sosService.addContact({
          email,
          contact_name: name.trim(),
          country_code: countryCode.trim() || '+91',
          phone_number: phone.trim(),
          relationship,
          is_primary: isPrimary,
        })
      }

      showToast({
        variant: 'success',
        title: isEditing ? 'Contact updated' : 'Contact added',
        description: `${name.trim()} saved to your emergency circle.`,
      })
      clearDashboardCache(email)
      await onSaved()
      onClose()
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to save emergency contact.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title={isEditing ? 'Edit Emergency Contact' : 'Add Emergency Contact'}
      subtitle="Responders saved here receive SOS emergency notifications."
      size="sm"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        <Input
          label="Contact full name"
          placeholder="Sarah Johnson"
          value={name}
          onChange={(e) => setName(e.target.value)}
          disabled={isSaving}
          required
        />

        <div className="grid grid-cols-3 gap-3">
          <Input
            label="Country code"
            placeholder="+91"
            value={countryCode}
            onChange={(e) => setCountryCode(e.target.value)}
            disabled={isSaving}
          />
          <div className="col-span-2">
            <Input
              label="Phone number"
              type="tel"
              placeholder="9876543210"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              disabled={isSaving}
              required
            />
          </div>
        </div>

        <Select
          label="Relationship"
          value={relationship}
          onChange={(e) => setRelationship(e.target.value)}
          options={RELATIONSHIP_OPTIONS}
          disabled={isSaving}
        />

        <label className="flex cursor-pointer items-center gap-2.5 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 text-xs font-medium text-[#1E293B]">
          <input
            type="checkbox"
            checked={isPrimary}
            onChange={(e) => setIsPrimary(e.target.checked)}
            disabled={isSaving}
            className="h-4 w-4 rounded border-[#CBD5E1] text-[#2563EB]"
          />
          <span>Set as primary emergency responder</span>
        </label>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSaving}>
            {isEditing ? 'Save Changes' : 'Add Contact'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}

