import { Bell, Check, CheckCheck, Plus, RefreshCw, Search, Trash2 } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardSkeleton,
  ConfirmDialog,
  Dialog,
  EmptyState,
  Input,
  PageHeader,
  Select,
  Tabs,
  Textarea,
  type BadgeVariant,
} from '../../components'
import { clearDashboardCache, fetchDashboardOutcome, useAuth, useDebounce, useToast } from '../../hooks'
import { notificationsService } from '../../services'
import type { NotificationDto } from '../../types/backend.types'
import { cn, getApiErrorMessage } from '../../utils'

type NotificationFilter = 'ALL' | 'UNREAD' | 'EMERGENCY' | 'INFO'

function tagVariant(tagType: string): BadgeVariant {
  const norm = tagType.toUpperCase()
  if (norm === 'EMERGENCY') return 'emergency'
  if (norm === 'SAFE' || norm === 'DELIVERED') return 'safe'
  return 'info'
}

export function NotificationsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [items, setItems] = useState<NotificationDto[]>([])
  const [filter, setFilter] = useState<NotificationFilter>('ALL')
  const [searchQuery, setSearchQuery] = useState('')
  const debouncedSearch = useDebounce(searchQuery, 200)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [isMarkingAll, setIsMarkingAll] = useState(false)
  const [busyId, setBusyId] = useState<string | null>(null)
  const [deletingItem, setDeletingItem] = useState<NotificationDto | null>(null)
  const [isDeleting, setIsDeleting] = useState(false)
  const [showAddModal, setShowAddModal] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadNotifications = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') {
        setIsRefreshing(true)
        clearDashboardCache(email)
        void fetchDashboardOutcome(email, { force: true })
      }
      setError(null)
      try {
        const list = await notificationsService.listNotifications(email)
        setItems(list)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Unable to load notifications.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadNotifications('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadNotifications])

  const counts = useMemo(() => {
    const unread = items.filter((n) => !n.is_read).length
    const emergency = items.filter((n) => (n.tag_type || '').toUpperCase() === 'EMERGENCY').length
    return {
      total: items.length,
      unread,
      emergency,
      info: items.length - emergency,
    }
  }, [items])

  const filteredItems = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase()
    return items.filter((n) => {
      const tag = (n.tag_type || '').toUpperCase()
      if (filter === 'UNREAD' && n.is_read) return false
      if (filter === 'EMERGENCY' && tag !== 'EMERGENCY') return false
      if (filter === 'INFO' && tag === 'EMERGENCY') return false
      if (!q) return true
      return [n.title, n.description, n.tag_text, n.time_text]
        .filter(Boolean)
        .some((v) => v.toLowerCase().includes(q))
    })
  }, [items, filter, debouncedSearch])

  const handleMarkRead = async (id: string) => {
    if (!email || busyId) return
    setBusyId(id)
    try {
      await notificationsService.markAsRead(id, email)
      await loadNotifications('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Failed to mark read',
        description: getApiErrorMessage(err, 'Could not update notification.'),
      })
    } finally {
      setBusyId(null)
    }
  }

  const handleMarkAllRead = async () => {
    if (!email || isMarkingAll) return
    setIsMarkingAll(true)
    try {
      await notificationsService.markAllAsRead(email)
      showToast({
        variant: 'success',
        title: 'All read',
        description: 'Marked all notifications as read.',
      })
      await loadNotifications('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Update failed',
        description: getApiErrorMessage(err, 'Could not mark notifications as read.'),
      })
    } finally {
      setIsMarkingAll(false)
    }
  }

  const handleDelete = async () => {
    if (!email || !deletingItem || isDeleting) return
    setIsDeleting(true)
    try {
      await notificationsService.deleteNotification(deletingItem.id, email)
      showToast({
        variant: 'info',
        title: 'Notification deleted',
        description: 'Notification removed from inbox.',
      })
      setDeletingItem(null)
      await loadNotifications('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Delete failed',
        description: getApiErrorMessage(err, 'Could not delete notification.'),
      })
    } finally {
      setIsDeleting(false)
    }
  }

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
        eyebrow="Alerts & Care Updates"
        title="Notifications"
        description="Real-time fall alerts, SOS logs, and care updates synced with MySQL."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={() => void loadNotifications('refresh')}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            {counts.unread > 0 && (
              <Button
                variant="outline"
                isLoading={isMarkingAll}
                onClick={() => void handleMarkAllRead()}
                leftIcon={<CheckCheck className="h-4 w-4" />}
              >
                Mark all read ({counts.unread})
              </Button>
            )}
            <Button
              variant="primary"
              onClick={() => setShowAddModal(true)}
              leftIcon={<Plus className="h-4 w-4" />}
            >
              Add Notice
            </Button>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      <Card padding="md">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <Tabs<NotificationFilter>
            value={filter}
            onChange={setFilter}
            options={[
              { value: 'ALL', label: 'All', count: counts.total },
              { value: 'UNREAD', label: 'Unread', count: counts.unread },
              { value: 'EMERGENCY', label: 'Emergency', count: counts.emergency },
              { value: 'INFO', label: 'Updates', count: counts.info },
            ]}
          />

          <div className="w-full lg:max-w-xs">
            <Input
              placeholder="Search notifications..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              leftIcon={<Search className="h-4 w-4" />}
            />
          </div>
        </div>
      </Card>

      {filteredItems.length === 0 ? (
        <Card padding="lg">
          <EmptyState
            icon={<Bell className="h-6 w-6" />}
            title="No matching notifications"
            description="Notifications from fall events, SOS dispatches, and monitoring updates appear here."
          />
        </Card>
      ) : (
        <div className="space-y-3">
          {filteredItems.map((item) => (
            <Card
              key={item.id}
              padding="md"
              className={cn(
                'transition-colors',
                !item.is_read && 'border-[#BFDBFE] bg-[#EBF3FE]/40',
              )}
            >
              <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                <div className="min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    {!item.is_read && (
                      <span className="h-2.5 w-2.5 shrink-0 rounded-full bg-[#2563EB]" />
                    )}
                    <span className="text-sm font-bold text-[#1E293B]">{item.title}</span>
                    <Badge variant={tagVariant(item.tag_type)}>
                      {item.tag_text || item.tag_type || 'Update'}
                    </Badge>
                  </div>
                  {item.description && (
                    <p className="text-xs leading-relaxed text-[#475569]">{item.description}</p>
                  )}
                  <div className="text-[11px] text-[#64748B]">
                    {item.time_text || item.created_at || 'Recent'}
                  </div>
                </div>

                <div className="flex shrink-0 items-center gap-2">
                  {!item.is_read && (
                    <Button
                      size="sm"
                      variant="outline"
                      isLoading={busyId === item.id}
                      onClick={() => void handleMarkRead(item.id)}
                      leftIcon={<Check className="h-3.5 w-3.5" />}
                    >
                      Mark read
                    </Button>
                  )}
                  <button
                    type="button"
                    onClick={() => setDeletingItem(item)}
                    className="cursor-pointer rounded-lg p-1.5 text-[#64748B] hover:bg-[#FEF2F2] hover:text-[#DC2626]"
                    aria-label="Delete notification"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      <AddNotificationModal
        open={showAddModal}
        email={email}
        onClose={() => setShowAddModal(false)}
        onCreated={() => loadNotifications('refresh')}
      />

      <ConfirmDialog
        open={Boolean(deletingItem)}
        onClose={() => setDeletingItem(null)}
        onConfirm={() => void handleDelete()}
        title="Delete Notification"
        description={`Delete "${deletingItem?.title ?? ''}" from your notifications list?`}
        confirmLabel="Delete"
        variant="danger"
        isLoading={isDeleting}
      />
    </div>
  )
}

function AddNotificationModal({
  open,
  email,
  onClose,
  onCreated,
}: {
  open: boolean
  email: string
  onClose: () => void
  onCreated: () => Promise<void>
}) {
  if (!open) return null
  return <AddNotificationModalInner email={email} onClose={onClose} onCreated={onCreated} />
}

function AddNotificationModalInner({
  email,
  onClose,
  onCreated,
}: {
  email: string
  onClose: () => void
  onCreated: () => Promise<void>
}) {
  const { showToast } = useToast()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [tagType, setTagType] = useState<'EMERGENCY' | 'DELIVERED' | 'NEW_REPORT' | 'SAFE'>('SAFE')
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!title.trim() || isSaving) return
    setIsSaving(true)
    setError(null)
    try {
      await notificationsService.addNotification({
        email,
        title: title.trim(),
        description: description.trim(),
        time_text: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        tag_text:
          tagType === 'EMERGENCY'
            ? 'Emergency'
            : tagType === 'NEW_REPORT'
              ? 'Report'
              : 'Safe',
        tag_type: tagType,
      })
      showToast({
        variant: 'success',
        title: 'Notification added',
        description: 'Created notification entry in MySQL.',
      })
      await onCreated()
      onClose()
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to add notification.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title="Create Care Notification"
      subtitle="Persist a caregiver reminder or check-in update to notifications."
      size="sm"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        <Input
          label="Title"
          placeholder="Evening check-in reminder"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          disabled={isSaving}
          required
        />

        <Select
          label="Priority category"
          value={tagType}
          onChange={(e) =>
            setTagType(e.target.value as 'EMERGENCY' | 'DELIVERED' | 'NEW_REPORT' | 'SAFE')
          }
          options={[
            { value: 'SAFE', label: 'Safe / Routine' },
            { value: 'NEW_REPORT', label: 'New Report' },
            { value: 'DELIVERED', label: 'Delivered' },
            { value: 'EMERGENCY', label: 'Emergency' },
          ]}
          disabled={isSaving}
        />

        <Textarea
          label="Description"
          rows={3}
          placeholder="Message for patient and caregivers"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          disabled={isSaving}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSaving}>
            Create
          </Button>
        </div>
      </form>
    </Dialog>
  )
}

