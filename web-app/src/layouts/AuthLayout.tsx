import { Activity, ShieldCheck, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { BrandLogo, SafeFallLogo } from '../components'

export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-screen bg-[#F3F8FD] lg:grid lg:grid-cols-12">
      {/* Desktop Left Clinical Overview Panel */}
      <aside className="hidden flex-col justify-between bg-[#0F2548] p-10 text-white lg:col-span-5 lg:flex xl:col-span-4">
        <div>
          <div className="inline-flex items-center gap-3">
            <SafeFallLogo size="md" elevated={false} />
            <div>
              <div className="text-lg font-bold tracking-tight text-white">Safe Fall</div>
              <div className="text-xs font-medium text-[#5EEAD4]">
                Clinical Fall Detection &amp; Care
              </div>
            </div>
          </div>

          <h2 className="mt-10 text-3xl leading-tight font-bold tracking-tight text-white">
            Thoughtful care. Connected safety.
          </h2>
          <p className="mt-3 text-sm leading-relaxed text-slate-300">
            Real-time CCTV AI pose monitoring, wearable vitals tracking, medication adherence, and
            caregiver SOS coordination in one unified workspace.
          </p>

          <div className="mt-8 space-y-4">
            {[
              {
                icon: ShieldCheck,
                title: 'AI Fall & Posture Detection',
                desc: 'Multi-camera YOLOv8 monitoring with instant photo and video evidence capture.',
              },
              {
                icon: Users,
                title: 'Role-Aware Care Circle',
                desc: 'Dedicated patient & caregiver controls synced directly with PHP & MySQL.',
              },
              {
                icon: Activity,
                title: 'Medication & Safe Zones',
                desc: 'Daily dosage tracking, geofence alerts, and printable health care reports.',
              },
            ].map((feature) => {
              const Icon = feature.icon
              return (
                <div key={feature.title} className="flex items-start gap-3">
                  <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#173A6E] text-[#5EEAD4]">
                    <Icon className="h-4 w-4" />
                  </div>
                  <div>
                    <div className="text-sm font-semibold text-white">{feature.title}</div>
                    <div className="text-xs leading-relaxed text-slate-300">{feature.desc}</div>
                  </div>
                </div>
              )
            })}
          </div>
        </div>

        <p className="text-xs text-slate-400">
          Designed for patients. Connected to caregivers.
        </p>
      </aside>

      {/* Main Centered Content Area */}
      <div className="flex min-h-screen flex-col items-center justify-center px-4 py-8 sm:px-6 lg:col-span-7 xl:col-span-8">
        <div className="mb-6 lg:hidden">
          <BrandLogo showSubtitle />
        </div>
        <main className="w-full max-w-md">{children}</main>
      </div>
    </div>
  )
}
