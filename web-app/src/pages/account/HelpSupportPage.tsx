import { ChevronDown, ChevronUp, HelpCircle, Mail, PhoneCall, Search, Send } from 'lucide-react'
import { useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { AlertBanner, Button, Card, CardHeader, Input, PageHeader, Textarea } from '../../components'
import { useAuth, useDebounce, useToast } from '../../hooks'

interface FaqEntry {
  id: string
  question: string
  answer: string
  category: string
}

const FAQ_ITEMS: FaqEntry[] = [
  {
    id: '1',
    category: 'Detection',
    question: 'How does Safe Fall AI CCTV detection work?',
    answer:
      'Safe Fall monitors registered RTSP CCTV streams through the local Python YOLOv8 pose service on port 8080 and captures photo/video evidence into fall_records whenever a fall event is detected.',
  },
  {
    id: '2',
    category: 'Cameras',
    question: 'Why does the browser require the MJPEG proxy instead of raw RTSP?',
    answer:
      'Desktop and mobile web browsers cannot play raw rtsp:// streams natively. Ensure the Python CCTV monitoring service is running on port 8080 so /api/cctv/stream.php proxies live MJPEG frames cleanly.',
  },
  {
    id: '3',
    category: 'Emergency',
    question: 'Who receives SOS emergency alerts?',
    answer:
      'Every saved responder in your Emergency Contacts list receives the SOS alert audit entry created by /api/sos/send_sos.php. Keep at least one primary contact configured.',
  },
  {
    id: '4',
    category: 'Medications',
    question: 'Do medication dose logs sync across Android and Web?',
    answer:
      'Yes. Both the Android application and this web workspace read and write directly to the shared PHP backend and MySQL medication_dose_history and medications tables.',
  },
  {
    id: '5',
    category: 'Location',
    question: 'How does Safe Zone monitoring behave in a web browser?',
    answer:
      'While the Safe Fall web app is open, Safe Zone calculates live distance from your home center using browser Geolocation. Continuous background OS geofencing when the app is closed requires the Android mobile app.',
  },
]

export function HelpSupportPage() {
  const { user } = useAuth()
  const { showToast } = useToast()

  const [searchQuery, setSearchQuery] = useState('')
  const debouncedSearch = useDebounce(searchQuery, 200)
  const [expandedId, setExpandedId] = useState<string>('1')
  const [subject, setSubject] = useState('')
  const [message, setMessage] = useState('')

  const filteredFaqs = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase()
    if (!q) return FAQ_ITEMS
    return FAQ_ITEMS.filter(
      (item) =>
        item.question.toLowerCase().includes(q) ||
        item.answer.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q),
    )
  }, [debouncedSearch])

  const handleSupportSubmit = (e: FormEvent) => {
    e.preventDefault()
    if (!subject.trim() || !message.trim()) return

    const mailto = `mailto:support@falldetection.example?subject=${encodeURIComponent(`[Safe Fall] ${subject.trim()}`)}&body=${encodeURIComponent(`Account: ${user?.email || 'Guest'}\n\n${message.trim()}`)}`
    window.open(mailto, '_blank', 'noopener,noreferrer')
    showToast({
      variant: 'success',
      title: 'Email draft opened',
      description: 'Your default mail client was opened with your support inquiry.',
    })
    setSubject('')
    setMessage('')
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Guidance & Assistance"
        title="Help & Support"
        description="Searchable guidance, camera troubleshooting, and caregiver support resources."
        actions={
          <Link to="/contacts">
            <Button variant="outline" leftIcon={<PhoneCall className="h-4 w-4 text-[#DC2626]" />}>
              Emergency Contacts
            </Button>
          </Link>
        }
      />

      <AlertBanner
        variant="warning"
        title="Emergency Medical Disclaimer"
        message="Safe Fall support is not a medical or emergency dispatch center. If someone is injured or in immediate danger, call your local emergency number immediately."
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* FAQ Search & Accordion */}
        <Card padding="md" className="lg:col-span-7">
          <CardHeader
            eyebrow="Knowledge Base"
            title="Frequently Asked Questions"
            action={<HelpCircle className="h-5 w-5 text-[#2563EB]" />}
          />

          <div className="mt-4">
            <Input
              placeholder="Search questions (CCTV, SOS, medications, safe zone...)"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              leftIcon={<Search className="h-4 w-4" />}
            />
          </div>

          <div className="mt-4 space-y-2.5">
            {filteredFaqs.map((faq) => {
              const open = expandedId === faq.id
              return (
                <div
                  key={faq.id}
                  className="overflow-hidden rounded-xl border border-[#E2ECF6] bg-white"
                >
                  <button
                    type="button"
                    onClick={() => setExpandedId(open ? '' : faq.id)}
                    className="flex w-full cursor-pointer items-center justify-between gap-3 px-4 py-3 text-left transition-colors hover:bg-[#F8FBFF]"
                  >
                    <div>
                      <span className="block text-[10px] font-bold tracking-wider text-[#0F766E] uppercase">
                        {faq.category}
                      </span>
                      <span className="text-sm font-bold text-[#1E293B]">{faq.question}</span>
                    </div>
                    {open ? (
                      <ChevronUp className="h-4 w-4 shrink-0 text-[#64748B]" />
                    ) : (
                      <ChevronDown className="h-4 w-4 shrink-0 text-[#64748B]" />
                    )}
                  </button>
                  {open && (
                    <div className="border-t border-[#E2ECF6] bg-[#F8FBFF] px-4 py-3 text-xs leading-relaxed text-[#475569]">
                      {faq.answer}
                    </div>
                  )}
                </div>
              )
            })}
          </div>
        </Card>

        {/* Contact Support Card */}
        <Card padding="md" className="lg:col-span-5">
          <CardHeader
            eyebrow="Contact Team"
            title="Message Support"
            subtitle="Opens your configured email client with account context"
            action={<Mail className="h-5 w-5 text-[#0F766E]" />}
          />

          <form onSubmit={handleSupportSubmit} className="mt-4 space-y-4">
            <Input
              label="Topic / Subject"
              placeholder="Camera connection question"
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              required
            />
            <Textarea
              label="How can we help?"
              rows={4}
              placeholder="Describe your question or issue"
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              required
            />
            <Button type="submit" fullWidth leftIcon={<Send className="h-4 w-4" />}>
              Compose Support Email
            </Button>
          </form>
        </Card>
      </div>
    </div>
  )
}

