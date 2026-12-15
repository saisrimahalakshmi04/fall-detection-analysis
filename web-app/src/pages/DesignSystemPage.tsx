import {
  Activity,
  ArrowRight,
  Bell,
  Camera,
  HeartPulse,
  Mail,
  Pill,
  Plus,
  Search,
  ShieldAlert,
  Users,
} from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  Avatar,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  ConfirmDialog,
  DataTable,
  Dialog,
  Input,
  PasswordInput,
  SafeFallLogo,
  Select,
  StatCard,
  Tabs,
  Textarea,
  ToggleSwitch,
  type TableColumn,
} from '../components'
import { useToast } from '../hooks'

interface DemoIncidentRow {
  id: string
  location: string
  time: string
  status: 'Emergency' | 'Resolved' | 'Dismissed'
  source: string
}

const DEMO_ROWS: DemoIncidentRow[] = [
  {
    id: 'INC-20261119-0812',
    location: 'Living room',
    time: 'Today · 8:12 AM',
    status: 'Emergency',
    source: 'CCTV Camera',
  },
  {
    id: 'INC-20261118-1334',
    location: 'Hallway',
    time: 'Yesterday · 1:34 PM',
    status: 'Resolved',
    source: 'On-Device AI',
  },
  {
    id: 'INC-20261117-0908',
    location: 'Bedroom',
    time: '17 Nov · 9:08 AM',
    status: 'Dismissed',
    source: 'CCTV Camera',
  },
]

export function DesignSystemPage() {
  const { showToast } = useToast()
  const [activeTab, setActiveTab] = useState<'all' | 'falls' | 'dismissed'>('all')
  const [showSkeleton, setShowSkeleton] = useState(false)
  const [alertsEnabled, setAlertsEnabled] = useState(true)
  const [locationEnabled, setLocationEnabled] = useState(true)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [confirmOpen, setConfirmOpen] = useState(false)

  const filteredRows = DEMO_ROWS.filter((row) => {
    if (activeTab === 'falls') return row.status === 'Emergency' || row.status === 'Resolved'
    if (activeTab === 'dismissed') return row.status === 'Dismissed'
    return true
  })

  const columns: TableColumn<DemoIncidentRow>[] = [
    {
      key: 'id',
      header: 'Incident ID',
      render: (row) => <span className="font-mono text-xs font-semibold text-[#2563EB]">{row.id}</span>,
    },
    {
      key: 'location',
      header: 'Room / Source',
      render: (row) => (
        <div>
          <div className="font-semibold text-[#1E293B]">{row.location}</div>
          <div className="text-xs text-[#64748B]">{row.source}</div>
        </div>
      ),
    },
    {
      key: 'time',
      header: 'Timestamp',
      render: (row) => <span className="text-xs text-[#64748B]">{row.time}</span>,
    },
    {
      key: 'status',
      header: 'Status',
      align: 'right',
      render: (row) => (
        <Badge
          variant={
            row.status === 'Emergency'
              ? 'emergency'
              : row.status === 'Resolved'
                ? 'safe'
                : 'neutral'
          }
          dot
          pulse={row.status === 'Emergency'}
        >
          {row.status}
        </Badge>
      ),
    },
  ]

  return (
    <div className="space-y-6">
      {/* Hero Banner */}
      <Card padding="lg" className="bg-white">
        <div className="flex flex-col gap-5 md:flex-row md:items-center md:justify-between">
          <div className="flex items-start gap-4">
            <SafeFallLogo size="lg" />
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="teal">Clinical Design System</Badge>
                <Badge variant="info">Responsive Desktop · Tablet · Mobile</Badge>
              </div>
              <h2 className="mt-2 text-xl font-bold tracking-tight text-[#1E293B] sm:text-2xl">
                Safe Fall Web Design System &amp; Layout Shell
              </h2>
              <p className="mt-1 max-w-2xl text-sm text-[#64748B]">
                Tokens, official branding, typography, reusable UI primitives, responsive navigation,
                and role-aware routing adapted from the Safe Fall Android application.
              </p>
            </div>
          </div>
          <div className="flex flex-wrap gap-2.5">
            <Link to="/login">
              <Button variant="outline" size="sm" rightIcon={<ArrowRight className="h-3.5 w-3.5" />}>
                Auth Layout
              </Button>
            </Link>
            <Link to="/splash">
              <Button variant="secondary" size="sm" rightIcon={<ArrowRight className="h-3.5 w-3.5" />}>
                Splash Preview
              </Button>
            </Link>
          </div>
        </div>
      </Card>

      {/* Stat Cards & Skeleton Toggle */}
      <section className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h3 className="text-sm font-bold tracking-tight text-[#1E293B]">
            Telemetry &amp; Metric Cards
          </h3>
          <Button
            variant="outline"
            size="sm"
            onClick={() => setShowSkeleton((prev) => !prev)}
          >
            {showSkeleton ? 'Show Live Cards' : 'Preview Loading Skeletons'}
          </Button>
        </div>

        {showSkeleton ? (
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <CardSkeleton lines={2} />
            <CardSkeleton lines={2} />
            <CardSkeleton lines={2} />
            <CardSkeleton lines={2} />
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard
              label="Safety Status"
              value="Protected"
              helper="Monitoring active · Living room"
              accent="teal"
              icon={<Activity className="h-5 w-5" />}
              badge={<Badge variant="safe" dot pulse>Live</Badge>}
            />
            <StatCard
              label="Heart Rate"
              value="72"
              unit="bpm"
              helper="Within your usual range"
              accent="blue"
              icon={<HeartPulse className="h-5 w-5" />}
              badge={<Badge variant="info">Wearable</Badge>}
            />
            <StatCard
              label="Medications Today"
              value="2 / 3"
              helper="Next dose 12:00 PM · Vitamin D"
              accent="amber"
              icon={<Pill className="h-5 w-5" />}
              badge={<Badge variant="warning">1 Pending</Badge>}
            />
            <StatCard
              label="Care Circle"
              value="3"
              unit="contacts"
              helper="Primary caregiver ready"
              accent="blue"
              icon={<Users className="h-5 w-5" />}
              badge={<Badge variant="neutral">Verified</Badge>}
            />
          </div>
        )}
      </section>

      {/* Colors & Branding + Buttons & Badges */}
      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader
            eyebrow="Palette & Identity"
            title="Clinical Color Tokens"
            subtitle="Directly aligned with Android Color.kt values"
          />
          <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
            {[
              { name: 'Primary Blue', hex: '#2563EB', bg: 'bg-[#2563EB]' },
              { name: 'Pulse Teal', hex: '#0D9488', bg: 'bg-[#0D9488]' },
              { name: 'Hero Navy', hex: '#0F2548', bg: 'bg-[#0F2548]' },
              { name: 'Success Green', hex: '#15803D', bg: 'bg-[#15803D]' },
              { name: 'Warning Amber', hex: '#B45309', bg: 'bg-[#B45309]' },
              { name: 'Danger Red', hex: '#DC2626', bg: 'bg-[#DC2626]' },
            ].map((swatch) => (
              <div
                key={swatch.hex}
                className="flex items-center gap-2.5 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-2.5"
              >
                <span className={`h-8 w-8 shrink-0 rounded-lg ${swatch.bg}`} />
                <div className="min-w-0">
                  <div className="truncate text-xs font-semibold text-[#1E293B]">{swatch.name}</div>
                  <div className="font-mono text-[11px] text-[#64748B]">{swatch.hex}</div>
                </div>
              </div>
            ))}
          </div>

          <div className="mt-5 flex flex-wrap items-center gap-3 border-t border-[#E2ECF6] pt-4">
            <Avatar name="Eleanor Williams" size="md" />
            <Avatar name="Sai Sri" size="md" />
            <Badge variant="safe" dot>Safe</Badge>
            <Badge variant="warning" dot>Warning</Badge>
            <Badge variant="emergency" dot pulse>Emergency</Badge>
            <Badge variant="info">CCTV Active</Badge>
            <Badge variant="teal">Caregiver</Badge>
          </div>
        </Card>

        <Card>
          <CardHeader
            eyebrow="Actions & Feedback"
            title="Buttons, Dialogs & Toast Alerts"
            subtitle="Trigger dialogs and live clinical notifications"
          />
          <div className="mt-4 flex flex-wrap gap-2.5">
            <Button variant="primary" leftIcon={<Plus className="h-4 w-4" />}>
              Primary
            </Button>
            <Button variant="teal" leftIcon={<Camera className="h-4 w-4" />}>
              Teal Action
            </Button>
            <Button variant="secondary">Secondary</Button>
            <Button variant="outline">Outline</Button>
            <Button variant="ghost">Ghost</Button>
            <Button variant="danger" leftIcon={<ShieldAlert className="h-4 w-4" />}>
              Trigger SOS
            </Button>
            <Button variant="primary" isLoading>
              Saving
            </Button>
          </div>

          <div className="mt-5 flex flex-wrap gap-2 border-t border-[#E2ECF6] pt-4">
            <Button
              size="sm"
              variant="outline"
              onClick={() => setDialogOpen(true)}
            >
              Open Modal Dialog
            </Button>
            <Button
              size="sm"
              variant="outline"
              onClick={() => setConfirmOpen(true)}
            >
              Open Confirm Dialog
            </Button>
            <Button
              size="sm"
              variant="secondary"
              leftIcon={<Bell className="h-3.5 w-3.5" />}
              onClick={() =>
                showToast({
                  title: 'Camera connection verified',
                  description: 'Living room Tapo C200 streaming via AI service.',
                  variant: 'success',
                })
              }
            >
              Success Toast
            </Button>
            <Button
              size="sm"
              variant="outline"
              onClick={() =>
                showToast({
                  title: 'Possible fall alert logged',
                  description: 'Emergency notification queued for your care circle.',
                  variant: 'error',
                })
              }
            >
              Alert Toast
            </Button>
          </div>
        </Card>
      </div>

      {/* Form Controls + Data Table */}
      <div className="grid gap-6 lg:grid-cols-12">
        <Card className="lg:col-span-5">
          <CardHeader
            eyebrow="Forms"
            title="Inputs & Preference Toggles"
            subtitle="Accessible focus states and validation feedback"
          />
          <div className="mt-4 space-y-4">
            <Input
              label="Search Events"
              placeholder="Filter by room, incident ID..."
              leftIcon={<Search className="h-4 w-4" />}
            />
            <Input
              label="Care Account Email"
              type="email"
              defaultValue="saisri@gmail.com"
              leftIcon={<Mail className="h-4 w-4" />}
              required
            />
            <PasswordInput
              label="Account Password"
              defaultValue="password123"
              helperText="Minimum 8 characters recommended"
            />
            <Select
              label="Assigned Camera Room"
              options={[
                { label: 'Living room', value: 'living' },
                { label: 'Bedroom', value: 'bedroom' },
                { label: 'Hallway', value: 'hallway' },
              ]}
            />
            <Textarea label="Care Notes" placeholder="Add mobility or medication notes..." rows={2} />
            <div className="space-y-3 border-t border-[#E2ECF6] pt-3">
              <ToggleSwitch
                label="Fall detection alerts"
                description="Notify approved emergency contacts automatically"
                checked={alertsEnabled}
                onChange={setAlertsEnabled}
              />
              <ToggleSwitch
                label="Location sharing"
                description="Share live GPS updates during active emergencies"
                checked={locationEnabled}
                onChange={setLocationEnabled}
              />
            </div>
          </div>
        </Card>

        <Card className="lg:col-span-7">
          <CardHeader
            eyebrow="Structured Data"
            title="Responsive Table & Segmented Filter Tabs"
            subtitle="Adapts cleanly across desktop, tablet, and horizontal mobile viewports"
            action={
              <Tabs
                value={activeTab}
                onChange={setActiveTab}
                options={[
                  { value: 'all', label: 'All Events', count: DEMO_ROWS.length },
                  { value: 'falls', label: 'Falls', count: 2 },
                  { value: 'dismissed', label: 'Dismissed', count: 1 },
                ]}
              />
            }
          />
          <div className="mt-4">
            <DataTable
              columns={columns}
              data={filteredRows}
              rowKey={(row) => row.id}
              isLoading={showSkeleton}
              onRowClick={(row) =>
                showToast({
                  title: `Selected ${row.id}`,
                  description: `${row.location} · ${row.status}`,
                  variant: 'info',
                })
              }
            />
          </div>
        </Card>
      </div>

      {/* Modals */}
      <Dialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        title="Register Monitoring Camera"
        subtitle="Example reusable clinical modal dialog"
        footer={
          <>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>
              Cancel
            </Button>
            <Button
              variant="primary"
              onClick={() => {
                setDialogOpen(false)
                showToast({ title: 'Dialog submitted', variant: 'success' })
              }}
            >
              Save Settings
            </Button>
          </>
        }
      >
        <div className="space-y-4">
          <Input label="Camera Name" placeholder="e.g., Living Room Tapo C200" />
          <Input label="Room Location" placeholder="Living room" />
        </div>
      </Dialog>

      <ConfirmDialog
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={() => {
          setConfirmOpen(false)
          showToast({ title: 'Action confirmed', variant: 'warning' })
        }}
        title="Dismiss fall alert?"
        description="Confirming will mark this event as dismissed in your timeline and notify caregivers."
        confirmLabel="Dismiss Alert"
      />
    </div>
  )
}
