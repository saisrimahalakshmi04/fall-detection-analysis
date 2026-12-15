import { ArrowRight, Calendar, Camera, Home, Phone, User } from 'lucide-react'
import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { AlertBanner, Avatar, Badge, Button, Card, Input, Select } from '../../components'
import { useAuth, useToast } from '../../hooks'
import { AuthLayout } from '../../layouts'
import { profileService } from '../../services'
import { getApiErrorMessage, validateFullName } from '../../utils'

interface ProfileSetupLocationState {
  initialPhone?: string
}

const GENDER_OPTIONS = [
  { value: '', label: 'Select gender (optional)' },
  { value: 'Female', label: 'Female' },
  { value: 'Male', label: 'Male' },
  { value: 'Other', label: 'Other / Prefer not to say' },
]

function resizeImageToDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const objectUrl = URL.createObjectURL(file)
    const image = new Image()

    image.onload = () => {
      try {
        const maxSide = 192
        const scale = Math.min(1, maxSide / Math.max(image.width, image.height))
        const width = Math.max(1, Math.round(image.width * scale))
        const height = Math.max(1, Math.round(image.height * scale))

        const canvas = document.createElement('canvas')
        canvas.width = width
        canvas.height = height
        const ctx = canvas.getContext('2d')
        if (!ctx) {
          reject(new Error('Image canvas context unavailable.'))
          return
        }
        ctx.drawImage(image, 0, 0, width, height)
        const dataUrl = canvas.toDataURL('image/jpeg', 0.75)
        resolve(dataUrl)
      } finally {
        URL.revokeObjectURL(objectUrl)
      }
    }

    image.onerror = () => {
      URL.revokeObjectURL(objectUrl)
      reject(new Error('Unable to read the selected image file.'))
    }

    image.src = objectUrl
  })
}

export function ProfileSetupPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const locationState = (location.state as ProfileSetupLocationState | null) ?? null

  const { user, setSessionUser } = useAuth()
  const { showToast } = useToast()

  const fileInputRef = useRef<HTMLInputElement | null>(null)
  const [fullname, setFullname] = useState(user?.fullname ?? '')
  const [phone, setPhone] = useState(locationState?.initialPhone ?? '')
  const [dob, setDob] = useState('')
  const [gender, setGender] = useState('')
  const [homeAddress, setHomeAddress] = useState('')
  const [profilePhoto, setProfilePhoto] = useState('')
  const [isLoadingProfile, setIsLoadingProfile] = useState(() => Boolean(user?.email))
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [fullnameError, setFullnameError] = useState<string | undefined>()
  const [formError, setFormError] = useState<string | null>(null)

  useEffect(() => {
    if (!user?.email) return

    let cancelled = false
    void (async () => {
      try {
        const existing = await profileService.fetchProfile(user.email)
        if (cancelled || !existing) return
        if (existing.fullname) setFullname(existing.fullname)
        if (existing.phone) setPhone(existing.phone)
        if (existing.dob) setDob(existing.dob)
        if (existing.gender) setGender(existing.gender)
        if (existing.home_address) setHomeAddress(existing.home_address)
        if (existing.resolvedPhotoUrl) {
          setProfilePhoto(existing.resolvedPhotoUrl)
        } else if (existing.profile_photo) {
          setProfilePhoto(existing.profile_photo)
        }
      } catch {
        // Non-blocking preload: setup works even if existing profile is empty
      } finally {
        if (!cancelled) setIsLoadingProfile(false)
      }
    })()

    return () => {
      cancelled = true
    }
  }, [user?.email])

  const handlePhotoSelect = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    if (!file) return

    if (!file.type.startsWith('image/')) {
      showToast({
        variant: 'warning',
        title: 'Unsupported file',
        description: 'Please choose a JPG, PNG, or WebP image file.',
      })
      return
    }

    try {
      const compactDataUrl = await resizeImageToDataUrl(file)
      if (compactDataUrl.length > 52000) {
        showToast({
          variant: 'warning',
          title: 'Image too large',
          description: 'Please choose a smaller profile photo.',
        })
        return
      }
      setProfilePhoto(compactDataUrl)
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Photo error',
        description: getApiErrorMessage(err, 'Could not process the selected image.'),
      })
    } finally {
      event.target.value = ''
    }
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (isSubmitting || !user) return

    const nameErr = validateFullName(fullname)
    if (nameErr) {
      setFullnameError(nameErr)
      return
    }

    setFullnameError(undefined)
    setFormError(null)
    setIsSubmitting(true)

    const trimmedName = fullname.trim()

    try {
      await profileService.editProfile({
        email: user.email,
        fullname: trimmedName,
        phone: phone.trim(),
        dob: dob.trim(),
        gender: gender.trim(),
        home_address: homeAddress.trim(),
        profile_photo: profilePhoto.trim(),
      })

      setSessionUser({
        ...user,
        fullname: trimmedName,
      })

      showToast({
        variant: 'success',
        title: 'Profile saved',
        description: 'Next, connect or verify your monitoring device.',
      })
      navigate('/connect-device', { replace: true })
    } catch (err) {
      setFormError(getApiErrorMessage(err, 'Failed to save your profile details.'))
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <AuthLayout>
      <Card padding="lg" className="shadow-(--shadow-sf-elevated)">
        <div className="mb-5">
          <div className="flex items-center justify-between gap-2">
            <Badge variant="info">STEP 1 OF 2 · PROFILE</Badge>
            <button
              type="button"
              onClick={() => navigate('/connect-device', { replace: true })}
              className="cursor-pointer text-xs font-semibold text-[#64748B] hover:text-[#1E293B]"
            >
              Skip for now
            </button>
          </div>
          <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-[#E2ECF6]">
            <div className="h-full w-1/2 rounded-full bg-[#2563EB]" />
          </div>

          <h1 className="mt-4 text-2xl font-bold tracking-tight text-[#1E293B]">
            Complete your profile
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Help caregivers identify you quickly during alerts and emergencies.
          </p>
        </div>

        {/* Profile Avatar Upload */}
        <div className="mb-5 flex items-center gap-4 rounded-2xl border border-[#E2ECF6] bg-[#F8FBFF] p-4">
          <Avatar
            name={fullname || user?.fullname || 'User'}
            src={profilePhoto || null}
            size="lg"
          />
          <div className="min-w-0 flex-1">
            <div className="text-xs font-bold text-[#1E293B]">Profile photo</div>
            <p className="text-[11px] text-[#64748B]">
              Synced with your Safe Fall profile in MySQL.
            </p>
            <div className="mt-2 flex flex-wrap gap-2">
              <input
                ref={fileInputRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={handlePhotoSelect}
              />
              <Button
                type="button"
                size="sm"
                variant="outline"
                disabled={isLoadingProfile || isSubmitting}
                onClick={() => fileInputRef.current?.click()}
                leftIcon={<Camera className="h-3.5 w-3.5" />}
              >
                Choose photo
              </Button>
              {profilePhoto && (
                <Button
                  type="button"
                  size="sm"
                  variant="ghost"
                  disabled={isSubmitting}
                  onClick={() => setProfilePhoto('')}
                >
                  Remove
                </Button>
              )}
            </div>
          </div>
        </div>

        {formError && (
          <AlertBanner
            variant="error"
            title="Could not save profile"
            message={formError}
            onDismiss={() => setFormError(null)}
            className="mb-4"
          />
        )}

        <form onSubmit={handleSubmit} className="space-y-3.5" noValidate>
          <Input
            label="Full name"
            placeholder="Jane Cooper"
            value={fullname}
            onChange={(e) => {
              setFullname(e.target.value)
              if (fullnameError) setFullnameError(undefined)
            }}
            error={fullnameError}
            leftIcon={<User className="h-4 w-4" />}
            disabled={isLoadingProfile || isSubmitting}
            required
          />

          <Input
            label="Phone number"
            type="tel"
            placeholder="+1 (555) 234-5678"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            leftIcon={<Phone className="h-4 w-4" />}
            disabled={isLoadingProfile || isSubmitting}
          />

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="Date of birth"
              type="date"
              value={dob}
              onChange={(e) => setDob(e.target.value)}
              leftIcon={<Calendar className="h-4 w-4" />}
              disabled={isLoadingProfile || isSubmitting}
            />

            <Select
              label="Gender"
              value={gender}
              onChange={(e) => setGender(e.target.value)}
              options={GENDER_OPTIONS}
              disabled={isLoadingProfile || isSubmitting}
            />
          </div>

          <Input
            label="Home address"
            placeholder="Street, city, apartment or care home unit"
            value={homeAddress}
            onChange={(e) => setHomeAddress(e.target.value)}
            leftIcon={<Home className="h-4 w-4" />}
            disabled={isLoadingProfile || isSubmitting}
          />

          <Button
            type="submit"
            size="lg"
            fullWidth
            isLoading={isSubmitting}
            disabled={isLoadingProfile}
            rightIcon={<ArrowRight className="h-4 w-4" />}
          >
            {isSubmitting ? 'Saving profile...' : 'Save & continue'}
          </Button>
        </form>
      </Card>
    </AuthLayout>
  )
}
