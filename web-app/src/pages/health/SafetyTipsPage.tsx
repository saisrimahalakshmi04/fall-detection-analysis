import { CheckCircle2, Compass, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Badge, Button, Card, CardHeader, PageHeader } from '../../components'
import { useAuth } from '../../hooks'
import { cn } from '../../utils'

interface ChecklistItem {
  id: string
  title: string
  room: string
}

const HOME_CHECKLIST: ChecklistItem[] = [
  { id: 'lights', title: 'Install night lights along bedroom-to-bathroom path', room: 'Hallway' },
  { id: 'rugs', title: 'Secure or remove loose area rugs and floor cords', room: 'Living Room' },
  { id: 'grab-bars', title: 'Verify non-slip mat & grab bars in shower', room: 'Bathroom' },
  { id: 'footwear', title: 'Keep non-slip supportive footwear beside the bed', room: 'Bedroom' },
  { id: 'phone-sos', title: 'Confirm emergency contacts are up to date in Safe Fall', room: 'Care Circle' },
]

const HABITS = [
  {
    title: 'Light the way',
    description: 'Keep hallways, stairs, and nighttime walkways clearly illuminated before walking.',
  },
  {
    title: 'Choose steady footwear',
    description: 'Wear well-fitting shoes with non-skid soles indoors instead of loose socks or slippers.',
  },
  {
    title: 'Rise slowly, take your time',
    description: 'Pause for a few seconds at the edge of the bed or chair before standing upright.',
  },
]

function loadCheckedIds(key: string): string[] {
  try {
    const raw = window.localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as string[]) : []
  } catch {
    return []
  }
}

export function SafetyTipsPage() {
  const { user } = useAuth()
  const storageKey = `safe_fall_safety_checklist_${user?.email?.trim() || 'user'}`
  const [checkedIds, setCheckedIds] = useState<string[]>(() => loadCheckedIds(storageKey))

  const toggleItem = (id: string) => {
    const next = checkedIds.includes(id)
      ? checkedIds.filter((item) => item !== id)
      : [...checkedIds, id]
    setCheckedIds(next)
    try {
      window.localStorage.setItem(storageKey, JSON.stringify(next))
    } catch {
      // Ignore storage error
    }
  }

  const progressPct = Math.round((checkedIds.length / HOME_CHECKLIST.length) * 100)

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Preventive Care"
        title="Home Safety Guide & Checklist"
        description="Practical fall-prevention habits and an interactive room-by-room safety checklist."
        actions={
          <>
            <Link to="/contacts">
              <Button variant="outline">Check Emergency Contacts</Button>
            </Link>
            <Link to="/safe-zone">
              <Button variant="primary" leftIcon={<ShieldCheck className="h-4 w-4" />}>
                Safe Zone Setup
              </Button>
            </Link>
          </>
        }
      />

      {/* Checklist Progress Card */}
      <Card padding="lg" className="border-[#D6E4F0] bg-[#EBF3FE]/50">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-[#2563EB] text-white">
              <Compass className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-[#1E293B]">
                Home Safety Progress · {checkedIds.length} of {HOME_CHECKLIST.length}
              </h2>
              <p className="text-xs text-[#475569]">
                Your checklist completion is saved automatically in this browser.
              </p>
            </div>
          </div>
          <Badge variant={progressPct === 100 ? 'safe' : 'info'}>{progressPct}% Complete</Badge>
        </div>

        <div className="mt-4 h-2.5 w-full overflow-hidden rounded-full bg-white">
          <div
            className="h-full rounded-full bg-[#0D9488] transition-all duration-300"
            style={{ width: `${progressPct}%` }}
          />
        </div>
      </Card>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Interactive Checklist */}
        <Card padding="md" className="lg:col-span-7">
          <CardHeader
            eyebrow="Room-by-Room"
            title="Your Home Safety Checklist"
            subtitle="Click an item to mark it completed"
          />

          <div className="mt-4 space-y-2.5">
            {HOME_CHECKLIST.map((item) => {
              const checked = checkedIds.includes(item.id)
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => toggleItem(item.id)}
                  className={cn(
                    'flex w-full cursor-pointer items-center justify-between gap-3 rounded-xl border px-4 py-3 text-left transition-all',
                    checked
                      ? 'border-[#BBF7D0] bg-[#F0FDF4]'
                      : 'border-[#E2ECF6] bg-white hover:border-[#CBD5E1] hover:bg-[#F8FBFF]',
                  )}
                >
                  <div className="flex items-center gap-3">
                    <CheckCircle2
                      className={cn(
                        'h-5 w-5 shrink-0',
                        checked ? 'text-[#16A34A]' : 'text-[#CBD5E1]',
                      )}
                    />
                    <span
                      className={cn(
                        'text-sm font-medium',
                        checked ? 'text-[#166534] line-through' : 'text-[#1E293B]',
                      )}
                    >
                      {item.title}
                    </span>
                  </div>
                  <Badge variant={checked ? 'safe' : 'neutral'}>{item.room}</Badge>
                </button>
              )
            })}
          </div>
        </Card>

        {/* Daily Habits Guide */}
        <Card padding="md" className="lg:col-span-5">
          <CardHeader
            eyebrow="Daily Habits"
            title="Steadier, Every Day"
            subtitle="Simple mobility habits that reduce fall risk"
          />
          <div className="mt-4 space-y-3">
            {HABITS.map((habit) => (
              <div
                key={habit.title}
                className="rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-4"
              >
                <div className="text-sm font-bold text-[#1E293B]">{habit.title}</div>
                <p className="mt-1 text-xs leading-relaxed text-[#64748B]">{habit.description}</p>
              </div>
            ))}
          </div>
        </Card>
      </div>
    </div>
  )
}

