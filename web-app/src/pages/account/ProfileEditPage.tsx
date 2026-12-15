import { ArrowLeft, Calendar, Camera, Home, Phone, Save, User } from 'lucide-react'
import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertBanner,
  Avatar,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  Input,
  PageHeader,
  Select,
} from '../../components'
import { clearDashboardCache, fetchDashboardOutcome, useAuth, useToast } from '../../hooks'
import { profileService } from '../../services'
import { getApiErrorMessage, validateFullName } from '../../utils'

const GENDER_OPTIONS = [
  { value: '', label: 'Select gender (optional)' },
  { value: 'Female', label: 'Female' },
  { value: 'Male', label: 'Male' },
  { value: 'Other', label: 'Other / Prefer not to say' },
]

function resizeAvatarToDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.onload = () => {
      try {
        const maxSide = 192
        const scale = Math.min(1, maxSide / Math.max(img.width, img.height))
        const width = Math.max(1, Math.round(img.width * scale))
        const height = Math.max(1, Math.round(img.height * scale))
        const canvas = document.createElement('canvas')
        canvas.width = width
        canvas.height = height
        const ctx = canvas.getContext('2d')
        if (!ctx) {
          reject(new Error('Canvas context unavailable'))
          return
        }
        ctx.drawImage(img, 0, 0, width, height)
        resolve(canvas.toDataURL('image/jpeg', 0.75))
      } finally {
        URL.revokeObjectURL(url)
      }
    }
    img.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('Unable to load image file'))
    }
    img.src = url
  })
}

export function ProfileEditPage() {
  const navigate = useNavigate()
  const { user, setSessionUser } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const fileRef = useRef<HTMLInputElement | null>(null)
  const [fullname, setFullname] = useState(user?.fullname ?? '')
  const [phone, setPhone] = useState('')
  const [dob, setDob] = useState('')
  const [gender, setGender] = useState('')
  const [homeAddress, setHomeAddress] = useState('')
  const [profilePhoto, setProfilePhoto] = useState('')
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!email) return
    let cancelled = false
    const timer = window.setTimeout(() => {
      void profileService
        .fetchProfile(email)
        .then((p) => {
          if (cancelled || !p) return
          if (p.fullname) setFullname(p.fullname)
          if (p.phone) setPhone(p.phone)
          if (p.dob) setDob(p.dob)
          if (p.gender) setGender(p.gender)
          if (p.home_address) setHomeAddress(p.home_address)
          if (p.resolvedPhotoUrl) setProfilePhoto(p.resolvedPhotoUrl)
          else if (p.profile_photo) setProfilePhoto(p.profile_photo)
        })
        .catch(() => {
          // Allow editing cleanly even if fetch returns null/error
        })
        .finally(() => {
          if (!cancelled) setIsLoading(false)
        })
    }, 0)

    return () => {
      cancelled = true
      window.clearTimeout(timer)
    }
  }, [email])

  const handlePhotoSelect = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    if (!file.type.startsWith('image/')) {
      showToast({
        variant: 'warning',
        title: 'Unsupported file',
        description: 'Select a PNG, JPG, or WebP image file.',
      })
      return
    }
    try {
      const compact = await resizeAvatarToDataUrl(file)
      setProfilePhoto(compact)
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Image error',
        description: getApiErrorMessage(err, 'Could not process image.'),
      })
    }
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!user || isSaving) return
    const nameErr = validateFullName(fullname)
    if (nameErr) {
      setError(nameErr)
      return
    }

    setError(null)
    setIsSaving(true)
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
      clearDashboardCache(user.email)
      void fetchDashboardOutcome(user.email, { force: true })

      showToast({
        variant: 'success',
        title: 'Profile updated',
        description: 'Changes saved to MySQL.',
      })
      navigate('/profile', { replace: true })
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to save profile changes.'))
    } finally {
      setIsSaving(false)
    }
  }

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <PageHeader
        eyebrow="Account Editor"
        title="Edit Profile"
        actions={
          <Link to="/profile">
            <Button variant="outline" leftIcon={<ArrowLeft className="h-4 w-4" />}>
              Back to Profile
            </Button>
          </Link>
        }
      />

      <Card padding="lg">
        <CardHeader
          eyebrow="Personal Details"
          title="Update Account Profile"
          subtitle="Synced via /api/profile/profile_edit.php"
        />

        <div className="mt-5 flex items-center gap-4 rounded-2xl border border-[#E2ECF6] bg-[#F8FBFF] p-4">
          <Avatar name={fullname || 'User'} src={profilePhoto || null} size="lg" />
          <div className="space-y-1.5">
            <div className="text-xs font-bold text-[#1E293B]">Profile avatar</div>
            <div className="flex flex-wrap gap-2">
              <input
                ref={fileRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={handlePhotoSelect}
              />
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => fileRef.current?.click()}
                leftIcon={<Camera className="h-3.5 w-3.5" />}
              >
                Upload Photo
              </Button>
              {profilePhoto && (
                <Button
                  type="button"
                  size="sm"
                  variant="ghost"
                  onClick={() => setProfilePhoto('')}
                >
                  Remove
                </Button>
              )}
            </div>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          {error && <AlertBanner variant="error" message={error} />}

          <Input
            label="Full name"
            value={fullname}
            onChange={(e) => setFullname(e.target.value)}
            leftIcon={<User className="h-4 w-4" />}
            disabled={isSaving}
            required
          />

          <Input
            label="Phone number"
            type="tel"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            leftIcon={<Phone className="h-4 w-4" />}
            disabled={isSaving}
          />

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="Date of birth"
              type="date"
              value={dob}
              onChange={(e) => setDob(e.target.value)}
              leftIcon={<Calendar className="h-4 w-4" />}
              disabled={isSaving}
            />
            <Select
              label="Gender"
              value={gender}
              onChange={(e) => setGender(e.target.value)}
              options={GENDER_OPTIONS}
              disabled={isSaving}
            />
          </div>

          <Input
            label="Home address"
            value={homeAddress}
            onChange={(e) => setHomeAddress(e.target.value)}
            leftIcon={<Home className="h-4 w-4" />}
            disabled={isSaving}
          />

          <div className="flex justify-end gap-2 pt-2">
            <Link to="/profile">
              <Button type="button" variant="outline" disabled={isSaving}>
                Cancel
              </Button>
            </Link>
            <Button type="submit" isLoading={isSaving} leftIcon={<Save className="h-4 w-4" />}>
              Save Changes
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}

