import { ArrowRight, Lock, Mail, Shield, Stethoscope, User } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { AlertBanner, Button, Card, Input, PasswordInput } from '../../components'
import { useAuth, useToast } from '../../hooks'
import { AuthLayout } from '../../layouts'
import { authService, profileService } from '../../services'
import type { AuthUser, UserRole } from '../../types'
import { cn, getApiErrorMessage, getRoleHomeRoute, getWebDeviceId, validateEmail } from '../../utils'

interface LoginLocationState {
  from?: { pathname?: string }
  prefillEmail?: string
  passwordResetSuccess?: boolean
}

export function LoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const locationState = (location.state as LoginLocationState | null) ?? null

  const { setSessionUser, sessionExpiredReason, clearSessionExpiredNotice } = useAuth()
  const { showToast } = useToast()

  const [selectedRole, setSelectedRole] = useState<UserRole>('PATIENT')
  const [email, setEmail] = useState(locationState?.prefillEmail ?? '')
  const [password, setPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<{ email?: string; password?: string }>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (isSubmitting) return

    const emailError = validateEmail(email)
    const passwordError = password ? null : 'Password is required.'

    if (emailError || passwordError) {
      setFieldErrors({
        email: emailError ?? undefined,
        password: passwordError ?? undefined,
      })
      return
    }

    setFieldErrors({})
    setFormError(null)
    setIsSubmitting(true)

    try {
      const response = await authService.login({
        email: email.trim(),
        password,
      })

      if (!response.user) {
        setFormError(response.message || 'Sign in failed. Please try again.')
        return
      }

      const dbRole: UserRole =
        response.user.role === 'CAREGIVER' || response.user.role === 'PATIENT'
          ? response.user.role
          : selectedRole

      let resolvedFullname = response.user.fullname
      try {
        const fetchedProfile = await profileService.fetchProfile(response.user.email)
        if (fetchedProfile?.fullname) {
          resolvedFullname = fetchedProfile.fullname
        }
      } catch {
        // Non-blocking: login succeeds even if optional profile enrichment fails
      }

      const authUser: AuthUser = {
        id: String(response.user.id ?? ''),
        fullname: resolvedFullname || response.user.email,
        email: response.user.email,
        role: dbRole,
      }

      void authService
        .registerDevice({
          email: authUser.email,
          device_id: getWebDeviceId(),
          device_name: 'Safe Fall Web Browser',
          device_type: 'Web',
        })
        .catch(() => {
          // Non-blocking web device registration
        })

      clearSessionExpiredNotice()
      setSessionUser(authUser)

      if (dbRole !== selectedRole) {
        showToast({
          variant: 'info',
          title: `Signed in as ${dbRole === 'CAREGIVER' ? 'Caregiver' : 'Patient'}`,
          description: `Your account is registered as a ${dbRole.toLowerCase()}, so we opened your ${dbRole.toLowerCase()} workspace.`,
        })
      } else {
        showToast({
          variant: 'success',
          title: 'Welcome back',
          description: `Signed in as ${authUser.fullname}.`,
        })
      }

      const requestedPath = locationState?.from?.pathname
      const destination =
        requestedPath && requestedPath !== '/' && requestedPath !== '/login'
          ? requestedPath
          : getRoleHomeRoute(authUser.role)

      navigate(destination, { replace: true })
    } catch (err) {
      setFormError(
        getApiErrorMessage(err, 'Unable to sign in. Please verify your email and password.'),
      )
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <AuthLayout>
      <Card padding="lg" className="shadow-(--shadow-sf-elevated)">
        <div className="mb-5">
          <div className="inline-flex items-center gap-1.5 rounded-full bg-[#EBF3FE] px-2.5 py-1 text-[11px] font-bold tracking-[0.05em] text-[#2563EB] uppercase">
            <Shield className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Safe Fall Portal</span>
          </div>
          <h1 className="mt-3 text-2xl font-bold tracking-tight text-[#1E293B]">
            Welcome back
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Sign in with your Safe Fall account to access real-time monitoring and care tools.
          </p>
        </div>

        {/* Role Selector Toggle */}
        <div className="mb-5">
          <span className="mb-1.5 block text-xs font-semibold text-[#1E293B]">Sign in role</span>
          <div className="grid grid-cols-2 gap-2 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-1">
            {(
              [
                { value: 'PATIENT', label: 'Patient', icon: User },
                { value: 'CAREGIVER', label: 'Caregiver', icon: Stethoscope },
              ] as const
            ).map((option) => {
              const Icon = option.icon
              const active = selectedRole === option.value
              return (
                <button
                  key={option.value}
                  type="button"
                  onClick={() => setSelectedRole(option.value)}
                  disabled={isSubmitting}
                  className={cn(
                    'flex cursor-pointer items-center justify-center gap-2 rounded-lg px-3 py-2 text-xs font-semibold transition-all duration-150',
                    active
                      ? 'bg-[#2563EB] text-white shadow-xs'
                      : 'text-[#475569] hover:bg-white hover:text-[#1E293B]',
                  )}
                >
                  <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>{option.label}</span>
                </button>
              )
            })}
          </div>
        </div>

        <div className="space-y-3">
          {sessionExpiredReason && (
            <AlertBanner
              variant="warning"
              title="Session expired"
              message={sessionExpiredReason}
              onDismiss={clearSessionExpiredNotice}
            />
          )}

          {locationState?.passwordResetSuccess && (
            <AlertBanner
              variant="success"
              title="Password updated"
              message="Your new password is saved. Sign in with your updated credentials."
            />
          )}

          {formError && (
            <AlertBanner
              variant="error"
              title="Unable to sign in"
              message={formError}
              onDismiss={() => setFormError(null)}
            />
          )}
        </div>

        <form onSubmit={handleSubmit} className="mt-4 space-y-4" noValidate>
          <Input
            label="Email address"
            type="email"
            autoComplete="email"
            placeholder="name@example.com"
            value={email}
            onChange={(e) => {
              setEmail(e.target.value)
              if (fieldErrors.email) setFieldErrors((prev) => ({ ...prev, email: undefined }))
            }}
            error={fieldErrors.email}
            leftIcon={<Mail className="h-4 w-4" />}
            disabled={isSubmitting}
            required
          />

          <div className="space-y-1.5">
            <PasswordInput
              label="Password"
              autoComplete="current-password"
              placeholder="Enter your password"
              value={password}
              onChange={(e) => {
                setPassword(e.target.value)
                if (fieldErrors.password) {
                  setFieldErrors((prev) => ({ ...prev, password: undefined }))
                }
              }}
              error={fieldErrors.password}
              leftIcon={<Lock className="h-4 w-4" />}
              disabled={isSubmitting}
              required
            />
            <div className="flex justify-end">
              <Link
                to="/forgot-password"
                state={{ prefillEmail: email.trim() }}
                className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
              >
                Forgot password?
              </Link>
            </div>
          </div>

          <Button
            type="submit"
            size="lg"
            fullWidth
            isLoading={isSubmitting}
            rightIcon={<ArrowRight className="h-4 w-4" />}
          >
            {isSubmitting ? 'Signing in...' : 'Sign in'}
          </Button>
        </form>

        <div className="mt-6 flex flex-col items-center gap-2 border-t border-[#E2ECF6] pt-4 text-xs text-[#64748B]">
          <div>
            New to Safe Fall?{' '}
            <Link to="/register" className="font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
              Create an account
            </Link>
          </div>
          <Link to="/splash" className="text-[11px] font-medium text-[#64748B] hover:text-[#1E293B]">
            Back to overview
          </Link>
        </div>
      </Card>
    </AuthLayout>
  )
}
