import { ArrowRight, ShieldCheck } from 'lucide-react'
import { useRef } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Badge, Button, Card, SafeFallLogo } from '../../components'
import { AuthLayout } from '../../layouts'

export function SplashPage() {
  const navigate = useNavigate()
  const hasNavigatedRef = useRef(false)

  const handleGetStarted = () => {
    if (hasNavigatedRef.current) return
    hasNavigatedRef.current = true
    navigate('/onboarding')
  }

  return (
    <AuthLayout>
      <Card padding="lg" className="text-center shadow-(--shadow-sf-elevated)">
        <div className="mx-auto flex flex-col items-center">
          <div className="mb-5">
            <SafeFallLogo size="xl" />
          </div>

          <Badge variant="teal" dot>
            FALL DETECTION
          </Badge>

          <h1 className="mt-4 text-2xl font-bold tracking-tight text-[#1E293B] sm:text-[26px]">
            Fall Detection Analysis
          </h1>
          <p className="mt-2 max-w-sm text-sm leading-relaxed text-[#475569]">
            A little more confidence. A lot more peace of mind.
          </p>

          <div className="mt-5 inline-flex items-center gap-2 rounded-full border border-[#D6E4F0] bg-[#EBF3FE]/70 px-3.5 py-1.5 text-xs font-semibold text-[#0F766E]">
            <ShieldCheck className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
            <span>Thoughtful care. Connected safety.</span>
          </div>

          <div className="mt-7 w-full space-y-3">
            <Button
              type="button"
              size="lg"
              fullWidth
              onClick={handleGetStarted}
              rightIcon={<ArrowRight className="h-4 w-4" />}
            >
              Get started
            </Button>

            <p className="text-xs text-[#64748B]">
              Already have an account?{' '}
              <Link to="/login" className="font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
                Sign in
              </Link>
            </p>
          </div>
        </div>

        <div className="mt-6 border-t border-[#E2ECF6] pt-4 text-center text-[11px] font-medium text-[#64748B]">
          Designed for patients. Connected to caregivers.
        </div>
      </Card>
    </AuthLayout>
  )
}

