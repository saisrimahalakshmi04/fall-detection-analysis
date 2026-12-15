import { Calendar, Edit3, Home, Mail, Phone, RefreshCw, Shield, Users } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Avatar,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  PageHeader,
} from '../../components'
import { useAuth } from '../../hooks'
import { profileService, sosService, type NormalizedUserProfile } from '../../services'
import { formatRoleLabel, getApiErrorMessage } from '../../utils'

export function ProfilePage() {
  const { user } = useAuth()
  const email = user?.email?.trim() ?? ''

  const [profile, setProfile] = useState<NormalizedUserProfile | null>(null)
  const [contactsCount, setContactsCount] = useState(0)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadProfile = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') setIsRefreshing(true)
      setError(null)
      try {
        const [p, contacts] = await Promise.all([
          profileService.fetchProfile(email),
          sosService.listContacts(email),
        ])
        setProfile(p)
        setContactsCount(contacts.length)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Unable to load user profile.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadProfile('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadProfile])

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  const displayName = profile?.fullname || user?.fullname || 'User'

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Account Identity"
        title="User Profile"
        description="Personal details and home address synced with MySQL users table."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={() => void loadProfile('refresh')}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Link to="/profile/edit">
              <Button variant="primary" leftIcon={<Edit3 className="h-4 w-4" />}>
                Edit Profile
              </Button>
            </Link>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <Card padding="lg" className="lg:col-span-5">
          <div className="flex flex-col items-center text-center">
            <Avatar name={displayName} src={profile?.resolvedPhotoUrl} size="lg" />
            <h2 className="mt-4 text-xl font-bold text-[#1E293B]">{displayName}</h2>
            <p className="text-xs text-[#64748B]">{email}</p>
            <div className="mt-3 flex items-center gap-2">
              <Badge variant={user?.role === 'CAREGIVER' ? 'teal' : 'info'}>
                {formatRoleLabel(user?.role ?? 'PATIENT')}
              </Badge>
              <Badge variant="safe">Verified Account</Badge>
            </div>

            <div className="mt-6 grid w-full grid-cols-2 gap-2.5">
              <Link to="/profile/edit">
                <Button variant="outline" fullWidth size="sm">
                  Edit Details
                </Button>
              </Link>
              <Link to="/settings">
                <Button variant="outline" fullWidth size="sm">
                  Settings
                </Button>
              </Link>
            </div>
          </div>
        </Card>

        <Card padding="md" className="lg:col-span-7">
          <CardHeader
            eyebrow="Personal Information"
            title="Profile Details"
            subtitle="Shared across Android & Web sessions"
          />

          <div className="mt-4 divide-y divide-[#E2ECF6] text-xs">
            {[
              { icon: Mail, label: 'Email Address', value: profile?.email || email },
              { icon: Phone, label: 'Phone Number', value: profile?.phone || 'Not configured' },
              { icon: Calendar, label: 'Date of Birth', value: profile?.dob || 'Not configured' },
              { icon: Shield, label: 'Gender', value: profile?.gender || 'Not specified' },
              { icon: Home, label: 'Home Address', value: profile?.home_address || 'Not configured' },
              {
                icon: Users,
                label: 'Emergency Contacts',
                value: `${contactsCount} saved contact(s)`,
              },
            ].map((row) => {
              const Icon = row.icon
              return (
                <div key={row.label} className="flex items-center justify-between gap-4 py-3">
                  <span className="flex items-center gap-2 font-medium text-[#64748B]">
                    <Icon className="h-4 w-4 text-[#2563EB]" />
                    <span>{row.label}</span>
                  </span>
                  <span className="font-semibold text-[#1E293B]">{row.value}</span>
                </div>
              )
            })}
          </div>
        </Card>
      </div>
    </div>
  )
}

