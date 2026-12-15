import { ArrowLeft, ArrowRight, KeyRound, Lock, Mail, RefreshCw } from 'lucide-react'
import { useEffect, useRef, useState, type ClipboardEvent, type FormEvent, type KeyboardEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { AlertBanner, Button, Card, Input, PasswordInput } from '../../components'
import { useToast } from '../../hooks'
import { AuthLayout } from '../../layouts'
import { authService } from '../../services'
import { cn, getApiErrorMessage, getPasswordStrength, validateEmail, validatePassword } from '../../utils'

interface ForgotLocationState {
  prefillEmail?: string
}

const OTP_DURATION_SECONDS = 300

function generateSixDigitCode(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.getRandomValues === 'function') {
    const buf = new Uint32Array(1)
    crypto.getRandomValues(buf)
    return String(100000 + (buf[0] % 900000))
  }
  return String(Math.floor(100000 + Math.random() * 900000))
}

function formatCountdown(totalSeconds: number): string {
  const mins = Math.floor(totalSeconds / 60)
  const secs = totalSeconds % 60
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
}

export function ForgotPasswordPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const locationState = (location.state as ForgotLocationState | null) ?? null
  const { showToast } = useToast()

  const [step, setStep] = useState<'email' | 'verify'>('email')
  const [email, setEmail] = useState(locationState?.prefillEmail ?? '')
  const [otpDigits, setOtpDigits] = useState<string[]>(['', '', '', '', '', ''])
  const [expectedOtp, setExpectedOtp] = useState<string | null>(null)
  const [secondsLeft, setSecondsLeft] = useState(0)
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<{
    email?: string
    otp?: string
    newPassword?: string
    confirmPassword?: string
  }>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  const digitRefs = useRef<Array<HTMLInputElement | null>>([])

  useEffect(() => {
    if (step !== 'verify' || secondsLeft <= 0) return
    const timer = window.setInterval(() => {
      setSecondsLeft((prev) => Math.max(0, prev - 1))
    }, 1000)
    return () => window.clearInterval(timer)
  }, [step, secondsLeft])

  const issueVerificationChallenge = () => {
    const code = generateSixDigitCode()
    setExpectedOtp(code)
    setSecondsLeft(OTP_DURATION_SECONDS)
    setOtpDigits(['', '', '', '', '', ''])
    setFieldErrors((prev) => ({ ...prev, otp: undefined }))
    window.setTimeout(() => {
      digitRefs.current[0]?.focus()
    }, 30)
  }

  const handleRequestCode = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const emailErr = validateEmail(email)
    if (emailErr) {
      setFieldErrors({ email: emailErr })
      return
    }
    setFieldErrors({})
    setFormError(null)
    setStep('verify')
    issueVerificationChallenge()
  }

  const handleDigitChange = (index: number, rawValue: string) => {
    const cleaned = rawValue.replace(/\D/g, '')
    if (!cleaned) {
      setOtpDigits((prev) => prev.map((d, idx) => (idx === index ? '' : d)))
      return
    }

    const chars = cleaned.slice(0, 6 - index).split('')
    setOtpDigits((prev) => {
      const next = [...prev]
      chars.forEach((ch, offset) => {
        next[index + offset] = ch
      })
      return next
    })
    if (fieldErrors.otp) setFieldErrors((prev) => ({ ...prev, otp: undefined }))

    const nextFocus = Math.min(index + chars.length, 5)
    digitRefs.current[nextFocus]?.focus()
  }

  const handleDigitKeyDown = (index: number, event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Backspace' && !otpDigits[index] && index > 0) {
      digitRefs.current[index - 1]?.focus()
    }
  }

  const handleDigitPaste = (event: ClipboardEvent<HTMLInputElement>) => {
    const pasted = event.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6)
    if (!pasted) return
    event.preventDefault()
    const padded = Array.from({ length: 6 }, (_, i) => pasted[i] ?? '')
    setOtpDigits(padded)
    const targetIndex = Math.min(pasted.length, 5)
    digitRefs.current[targetIndex]?.focus()
  }

  const handleResetSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (isSubmitting) return

    const enteredOtp = otpDigits.join('')
    const otpError =
      enteredOtp.length !== 6
        ? 'Enter all 6 verification digits.'
        : secondsLeft <= 0
          ? 'This verification code expired. Click Resend code to generate a new one.'
          : enteredOtp !== expectedOtp
            ? 'The 6-digit code does not match the verification code shown above.'
            : undefined

    const newPassError = validatePassword(newPassword, 6) ?? undefined
    const confirmError =
      !confirmPassword
        ? 'Please confirm your new password.'
        : confirmPassword !== newPassword
          ? 'Passwords do not match.'
          : undefined

    if (otpError || newPassError || confirmError) {
      setFieldErrors({
        otp: otpError,
        newPassword: newPassError,
        confirmPassword: confirmError,
      })
      return
    }

    setFieldErrors({})
    setFormError(null)
    setIsSubmitting(true)

    const trimmedEmail = email.trim()
    try {
      await authService.forgotPassword({
        email: trimmedEmail,
        password: newPassword,
      })

      showToast({
        variant: 'success',
        title: 'Password reset complete',
        description: 'You can now sign in with your new password.',
      })
      navigate('/login', {
        replace: true,
        state: {
          prefillEmail: trimmedEmail,
          passwordResetSuccess: true,
        },
      })
    } catch (err) {
      setFormError(
        getApiErrorMessage(err, 'Unable to update password. Confirm the email is registered.'),
      )
    } finally {
      setIsSubmitting(false)
    }
  }

  const strength = getPasswordStrength(newPassword)

  return (
    <AuthLayout>
      <Card padding="lg" className="shadow-(--shadow-sf-elevated)">
        <div className="mb-5">
          <div className="inline-flex items-center gap-1.5 rounded-full bg-[#EBF3FE] px-2.5 py-1 text-[11px] font-bold tracking-[0.05em] text-[#2563EB] uppercase">
            <KeyRound className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Account Recovery</span>
          </div>
          <h1 className="mt-3 text-2xl font-bold tracking-tight text-[#1E293B]">
            Reset password
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            {step === 'email'
              ? 'Enter the email address registered with Safe Fall to begin password recovery.'
              : 'Confirm the 6-digit verification code and set a new password for your account.'}
          </p>
        </div>

        {formError && (
          <AlertBanner
            variant="error"
            title="Password reset failed"
            message={formError}
            onDismiss={() => setFormError(null)}
            className="mb-4"
          />
        )}

        {step === 'email' ? (
          <form onSubmit={handleRequestCode} className="space-y-4" noValidate>
            <Input
              label="Registered email address"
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
              required
            />

            <Button
              type="submit"
              size="lg"
              fullWidth
              rightIcon={<ArrowRight className="h-4 w-4" />}
            >
              Generate verification code
            </Button>
          </form>
        ) : (
          <form onSubmit={handleResetSubmit} className="space-y-4" noValidate>
            <AlertBanner
              variant="info"
              title={`Verification code for ${email.trim()}`}
              message={
                <span>
                  Confirmation code:{' '}
                  <strong className="font-mono text-sm tracking-widest text-[#0F2548]">
                    {expectedOtp}
                  </strong>{' '}
                  (required because the PHP backend updates passwords directly by verified email).
                </span>
              }
            />

            {/* 6-digit verification input boxes */}
            <div className="space-y-2">
              <div className="flex items-center justify-between text-xs">
                <span className="font-semibold text-[#1E293B]">Verification code</span>
                <span
                  className={cn(
                    'font-mono font-semibold tabular-nums',
                    secondsLeft > 0 ? 'text-[#0F766E]' : 'text-[#DC2626]',
                  )}
                >
                  {secondsLeft > 0 ? formatCountdown(secondsLeft) : 'Expired'}
                </span>
              </div>

              <div className="grid grid-cols-6 gap-1.5 sm:gap-2">
                {otpDigits.map((digit, index) => (
                  <input
                    key={index}
                    ref={(el) => {
                      digitRefs.current[index] = el
                    }}
                    type="text"
                    inputMode="numeric"
                    maxLength={1}
                    value={digit}
                    onChange={(e) => handleDigitChange(index, e.target.value)}
                    onKeyDown={(e) => handleDigitKeyDown(index, e)}
                    onPaste={handleDigitPaste}
                    aria-label={`Verification digit ${index + 1}`}
                    disabled={isSubmitting}
                    className={cn(
                      'h-11 w-full rounded-xl border bg-white text-center font-mono text-base font-bold text-[#1E293B] transition-colors focus:outline-none',
                      fieldErrors.otp
                        ? 'border-[#DC2626] focus:border-[#DC2626] focus:ring-2 focus:ring-[#DC2626]/15'
                        : 'border-[#E2ECF6] focus:border-[#2563EB] focus:ring-2 focus:ring-[#2563EB]/15',
                    )}
                  />
                ))}
              </div>
              {fieldErrors.otp && (
                <p className="text-xs font-medium text-[#DC2626]">{fieldErrors.otp}</p>
              )}

              <div className="flex items-center justify-between text-xs">
                <button
                  type="button"
                  onClick={() => {
                    setStep('email')
                    setFormError(null)
                    setFieldErrors({})
                  }}
                  className="inline-flex cursor-pointer items-center gap-1 font-medium text-[#64748B] hover:text-[#1E293B]"
                >
                  <ArrowLeft className="h-3.5 w-3.5" />
                  <span>Change email</span>
                </button>
                <button
                  type="button"
                  onClick={issueVerificationChallenge}
                  disabled={isSubmitting}
                  className="inline-flex cursor-pointer items-center gap-1 font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
                >
                  <RefreshCw className="h-3 w-3" />
                  <span>Resend code</span>
                </button>
              </div>
            </div>

            <div className="space-y-1.5">
              <PasswordInput
                label="New password"
                autoComplete="new-password"
                placeholder="At least 6 characters"
                value={newPassword}
                onChange={(e) => {
                  setNewPassword(e.target.value)
                  if (fieldErrors.newPassword) {
                    setFieldErrors((prev) => ({ ...prev, newPassword: undefined }))
                  }
                }}
                error={fieldErrors.newPassword}
                leftIcon={<Lock className="h-4 w-4" />}
                disabled={isSubmitting}
                required
              />
              {newPassword && (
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
                  <p className={cn('text-[11px] font-medium', strength.textColor)}>
                    {strength.label}
                  </p>
                </div>
              )}
            </div>

            <PasswordInput
              label="Confirm new password"
              autoComplete="new-password"
              placeholder="Re-enter your new password"
              value={confirmPassword}
              onChange={(e) => {
                setConfirmPassword(e.target.value)
                if (fieldErrors.confirmPassword) {
                  setFieldErrors((prev) => ({ ...prev, confirmPassword: undefined }))
                }
              }}
              error={fieldErrors.confirmPassword}
              leftIcon={<Lock className="h-4 w-4" />}
              disabled={isSubmitting}
              required
            />

            <Button type="submit" size="lg" fullWidth isLoading={isSubmitting}>
              {isSubmitting ? 'Updating password...' : 'Reset password'}
            </Button>
          </form>
        )}

        <div className="mt-5 border-t border-[#E2ECF6] pt-4 text-center text-xs text-[#64748B]">
          Remembered your password?{' '}
          <Link to="/login" className="font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
            Back to sign in
          </Link>
        </div>
      </Card>
    </AuthLayout>
  )
}
