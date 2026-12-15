import { ArrowRight, Lock, Mail, Phone, Stethoscope, User, UserPlus } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { AlertBanner, Button, Card, Input, PasswordInput } from '../../components'
import { useAuth, useToast } from '../../hooks'
import { AuthLayout } from '../../layouts'
import { authService } from '../../services'
import type { AuthUser, UserRole } from '../../types'
import {
  cn,
  getApiErrorMessage,
  getPasswordStrength,
  getWebDeviceId,
  validateEmail,
  validateFullName,
  validatePassword,
  validatePhone,
} from '../../utils'

interface RegisterFieldErrors {
  fullname?: string
  email?: string
  phone?: string
  password?: string
  terms?: string
}

export function RegisterPage() {
  const navigate = useNavigate()
  const { setSessionUser, clearSessionExpiredNotice } = useAuth()
  const { showToast } = useToast()

  const [selectedRole, setSelectedRole] = useState<UserRole>('PATIENT')
  const [fullname, setFullname] = useState('')
  const [email, setEmail] = useState('')
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState('')
  const [acceptedTerms, setAcceptedTerms] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<RegisterFieldErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  const strength = getPasswordStrength(password)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (isSubmitting) return

    const nextErrors: RegisterFieldErrors = {
      fullname: validateFullName(fullname) ?? undefined,
      email: validateEmail(email) ?? undefined,
      phone: validatePhone(phone) ?? undefined,
      password: validatePassword(password, 6) ?? undefined,
      terms: acceptedTerms ? undefined : 'Please agree to the Terms & Privacy Notice.',
    }

    if (Object.values(nextErrors).some(Boolean)) {
      setFieldErrors(nextErrors)
      return
    }

    setFieldErrors({})
    setFormError(null)
    setIsSubmitting(true)

    const trimmedEmail = email.trim()
    const trimmedName = fullname.trim()
    const trimmedPhone = phone.trim()

    try {
      await authService.signup({
        fullname: trimmedName,
        email: trimmedEmail,
        phone: trimmedPhone,
        password,
        role: selectedRole,
      })

      let signedInUser: AuthUser = {
        id: '',
        fullname: trimmedName,
        email: trimmedEmail,
        role: selectedRole,
      }

      try {
        const loginResponse = await authService.login({
          email: trimmedEmail,
          password,
        })
        if (loginResponse.user) {
          signedInUser = {
            id: String(loginResponse.user.id ?? ''),
            fullname: loginResponse.user.fullname || trimmedName,
            email: loginResponse.user.email || trimmedEmail,
            role:
              loginResponse.user.role === 'CAREGIVER' || loginResponse.user.role === 'PATIENT'
                ? loginResponse.user.role
                : selectedRole,
          }
        }
      } catch {
        // Fallback to signed-up payload if immediate auto-login returns temporary error
      }

      void authService
        .registerDevice({
          email: signedInUser.email,
          device_id: getWebDeviceId(),
          device_name: 'Safe Fall Web Browser',
          device_type: 'Web',
        })
        .catch(() => {
          // Non-blocking device registration
        })

      clearSessionExpiredNotice()
      setSessionUser(signedInUser)
      showToast({
        variant: 'success',
        title: 'Account created',
        description: 'Now complete your profile details to finish setting up Safe Fall.',
      })
      navigate('/profile-setup', {
        replace: true,
        state: { initialPhone: trimmedPhone },
      })
    } catch (err) {
      setFormError(
        getApiErrorMessage(err, 'Registration failed. Please check your details and try again.'),
      )
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <AuthLayout>
      <Card padding="lg" className="shadow-(--shadow-sf-elevated)">
        <div className="mb-5">
          <div className="inline-flex items-center gap-1.5 rounded-full bg-[#CCFBF1] px-2.5 py-1 text-[11px] font-bold tracking-[0.05em] text-[#0F766E] uppercase">
            <UserPlus className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Create Account</span>
          </div>
          <h1 className="mt-3 text-2xl font-bold tracking-tight text-[#1E293B]">
            Join Safe Fall
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Choose your care role and set up your account connected to the Safe Fall platform.
          </p>
        </div>

        {/* Role Selector */}
        <div className="mb-5">
          <span className="mb-1.5 block text-xs font-semibold text-[#1E293B]">I am registering as</span>
          <div className="grid grid-cols-2 gap-2">
            {(
              [
                {
                  value: 'PATIENT',
                  label: "I'm a patient",
                  desc: 'Personal monitoring & SOS',
                  icon: User,
                },
                {
                  value: 'CAREGIVER',
                  label: "I'm a caregiver",
                  desc: 'Track loved ones & alerts',
                  icon: Stethoscope,
                },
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
                    'flex cursor-pointer flex-col items-start rounded-xl border p-3 text-left transition-all duration-150',
                    active
                      ? 'border-[#2563EB] bg-[#EBF3FE]/70 ring-2 ring-[#2563EB]/15'
                      : 'border-[#E2ECF6] bg-white hover:border-[#CBD5E1] hover:bg-[#F8FBFF]',
                  )}
                >
                  <div className="flex items-center gap-2">
                    <Icon
                      className={cn('h-4 w-4', active ? 'text-[#2563EB]' : 'text-[#64748B]')}
                      aria-hidden="true"
                    />
                    <span className="text-xs font-bold text-[#1E293B]">{option.label}</span>
                  </div>
                  <span className="mt-1 text-[11px] text-[#64748B]">{option.desc}</span>
                </button>
              )
            })}
          </div>
        </div>

        {formError && (
          <AlertBanner
            variant="error"
            title="Registration failed"
            message={formError}
            onDismiss={() => setFormError(null)}
            className="mb-4"
          />
        )}

        <form onSubmit={handleSubmit} className="space-y-3.5" noValidate>
          <Input
            label="Full name"
            type="text"
            autoComplete="name"
            placeholder="Jane Cooper"
            value={fullname}
            onChange={(e) => {
              setFullname(e.target.value)
              if (fieldErrors.fullname) {
                setFieldErrors((prev) => ({ ...prev, fullname: undefined }))
              }
            }}
            error={fieldErrors.fullname}
            leftIcon={<User className="h-4 w-4" />}
            disabled={isSubmitting}
            required
          />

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

          <Input
            label="Phone number"
            type="tel"
            autoComplete="tel"
            placeholder="+1 (555) 234-5678"
            value={phone}
            onChange={(e) => {
              setPhone(e.target.value)
              if (fieldErrors.phone) setFieldErrors((prev) => ({ ...prev, phone: undefined }))
            }}
            error={fieldErrors.phone}
            leftIcon={<Phone className="h-4 w-4" />}
            disabled={isSubmitting}
            required
          />

          <div className="space-y-1.5">
            <PasswordInput
              label="Password"
              autoComplete="new-password"
              placeholder="Minimum 6 characters"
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
            {password && (
              <div className="space-y-1">
                <div className="h-1.5 w-full overflow-hidden rounded-full bg-[#E2ECF6]">
                  <div
                    className={cn(
                      'h-full rounded-full transition-all duration-200',
                      strength.barColor,
                      strength.widthClass,
                    )}
                  />
                </div>
                <p className={cn('text-[11px] font-medium', strength.textColor)}>{strength.label}</p>
              </div>
            )}
          </div>

          <div className="pt-1">
            <label className="flex cursor-pointer items-start gap-2.5 text-xs text-[#475569]">
              <input
                type="checkbox"
                checked={acceptedTerms}
                onChange={(e) => {
                  setAcceptedTerms(e.target.checked)
                  if (fieldErrors.terms) setFieldErrors((prev) => ({ ...prev, terms: undefined }))
                }}
                disabled={isSubmitting}
                className="mt-0.5 h-4 w-4 cursor-pointer rounded border-[#CBD5E1] text-[#2563EB] focus:ring-[#2563EB]"
              />
              <span>
                I agree to the Safe Fall Terms of Service and Clinical Privacy Notice for health
                monitoring and caregiver notifications.
              </span>
            </label>
            {fieldErrors.terms && (
              <p className="mt-1 text-xs font-medium text-[#DC2626]">{fieldErrors.terms}</p>
            )}
          </div>

          <Button
            type="submit"
            size="lg"
            fullWidth
            isLoading={isSubmitting}
            rightIcon={<ArrowRight className="h-4 w-4" />}
          >
            {isSubmitting ? 'Creating account...' : 'Create account'}
          </Button>
        </form>

        <div className="mt-5 border-t border-[#E2ECF6] pt-4 text-center text-xs text-[#64748B]">
          Already registered?{' '}
          <Link to="/login" className="font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
            Sign in instead
          </Link>
        </div>
      </Card>
    </AuthLayout>
  )
}
