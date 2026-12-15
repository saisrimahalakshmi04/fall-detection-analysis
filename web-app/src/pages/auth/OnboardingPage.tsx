import {
  Activity,
  ArrowLeft,
  ArrowRight,
  BrainCircuit,
  ShieldCheck,
  Users,
} from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Badge, Button, Card } from '../../components'
import { AuthLayout } from '../../layouts'
import { cn } from '../../utils'

interface OnboardingSlide {
  categoryLabel: string
  title: string
  description: string
  badgeTitle: string
  badgeSubtitle: string
  icon: typeof ShieldCheck
  accentBg: string
  accentText: string
}

const ONBOARDING_SLIDES: OnboardingSlide[] = [
  {
    categoryLabel: 'CONNECTED CARE / 01',
    title: 'Independent living. Connected care.',
    description:
      'Stay close to the moments that matter with gentle, continuous monitoring at home.',
    badgeTitle: 'Your day, quietly protected',
    badgeSubtitle: '24/7 monitoring · Privacy first',
    icon: ShieldCheck,
    accentBg: 'bg-[#EBF3FE]',
    accentText: 'text-[#2563EB]',
  },
  {
    categoryLabel: 'CONNECTED CARE / 02',
    title: 'Intelligence that looks out for you.',
    description:
      'AI helps identify unusual movement and possible falls, so you can check in sooner.',
    badgeTitle: 'Movement insights, made clear',
    badgeSubtitle: 'AI-assisted detection · Human reassurance',
    icon: BrainCircuit,
    accentBg: 'bg-[#CCFBF1]',
    accentText: 'text-[#0F766E]',
  },
  {
    categoryLabel: 'CONNECTED CARE / 03',
    title: 'Never face a worrying moment alone.',
    description:
      'Bring family into your circle of care, with timely alerts and a clear plan when help is needed.',
    badgeTitle: 'Your circle is always close',
    badgeSubtitle: 'Caregiver alerts · Location sharing',
    icon: Users,
    accentBg: 'bg-[#DCFCE7]',
    accentText: 'text-[#15803D]',
  },
]

export function OnboardingPage() {
  const navigate = useNavigate()
  const [stepIndex, setStepIndex] = useState(0)

  const current = ONBOARDING_SLIDES[stepIndex]
  const Icon = current.icon
  const isFirst = stepIndex === 0
  const isLast = stepIndex === ONBOARDING_SLIDES.length - 1

  const handleNext = () => {
    if (isLast) {
      navigate('/login')
      return
    }
    setStepIndex((prev) => Math.min(prev + 1, ONBOARDING_SLIDES.length - 1))
  }

  return (
    <AuthLayout>
      <Card padding="lg" className="shadow-(--shadow-sf-elevated)">
        {/* Top Row: Step Pill + Skip */}
        <div className="flex items-center justify-between gap-2">
          <Badge variant="teal">{current.categoryLabel}</Badge>
          <Link
            to="/login"
            className="text-xs font-semibold text-[#64748B] transition-colors hover:text-[#1E293B]"
          >
            Skip to sign in
          </Link>
        </div>

        {/* Visual Hero Frame */}
        <div className="mt-5 flex flex-col items-center rounded-2xl border border-[#E2ECF6] bg-[#F8FBFF] px-5 py-7 text-center">
          <div
            className={cn(
              'flex h-16 w-16 items-center justify-center rounded-2xl shadow-xs',
              current.accentBg,
              current.accentText,
            )}
          >
            <Icon className="h-8 w-8" aria-hidden="true" />
          </div>

          <h1 className="mt-5 text-xl leading-snug font-bold tracking-tight text-[#1E293B] sm:text-2xl">
            {current.title}
          </h1>
          <p className="mt-2.5 text-sm leading-relaxed text-[#475569]">{current.description}</p>
        </div>

        {/* Feature Highlight Pill */}
        <div className="mt-4 flex items-center gap-3 rounded-xl border border-[#E2ECF6] bg-white px-4 py-3">
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-[#EBF3FE] text-[#2563EB]">
            <Activity className="h-4 w-4" aria-hidden="true" />
          </div>
          <div className="min-w-0">
            <div className="text-xs font-bold text-[#1E293B]">{current.badgeTitle}</div>
            <div className="text-[11px] text-[#64748B]">{current.badgeSubtitle}</div>
          </div>
        </div>

        {/* Progress Indicators */}
        <div className="mt-5 flex items-center justify-center gap-2" aria-label="Onboarding steps">
          {ONBOARDING_SLIDES.map((slide, index) => {
            const active = index === stepIndex
            return (
              <button
                key={slide.categoryLabel}
                type="button"
                onClick={() => setStepIndex(index)}
                aria-label={`Go to step ${index + 1}`}
                aria-current={active ? 'step' : undefined}
                className={cn(
                  'h-2 cursor-pointer rounded-full transition-all duration-200',
                  active ? 'w-7 bg-[#2563EB]' : 'w-2 bg-[#CBD5E1] hover:bg-[#94A3B8]',
                )}
              />
            )
          })}
        </div>

        {/* Navigation Controls */}
        <div className="mt-6 flex items-center gap-3">
          {!isFirst && (
            <Button
              type="button"
              variant="outline"
              size="lg"
              onClick={() => setStepIndex((prev) => Math.max(0, prev - 1))}
              leftIcon={<ArrowLeft className="h-4 w-4" />}
            >
              Back
            </Button>
          )}
          <Button
            type="button"
            size="lg"
            fullWidth
            onClick={handleNext}
            rightIcon={<ArrowRight className="h-4 w-4" />}
          >
            {isLast ? 'Continue to sign in' : 'Next'}
          </Button>
        </div>
      </Card>
    </AuthLayout>
  )
}

