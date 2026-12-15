import {
  Activity,
  BarChart3,
  Bell,
  Camera,
  Clock,
  Compass,
  Cpu,
  FileText,
  HeartHandshake,
  HeartPulse,
  HelpCircle,
  Home,
  LayoutGrid,
  MapPin,
  Palette,
  Pill,
  Settings,
  Shield,
  ShieldAlert,
  TrendingUp,
  User,
  Users,
} from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import type { UserRole } from '../types'

export type NavSectionKey = 'overview' | 'monitoring' | 'care' | 'account'

export interface AppNavItem {
  path: string
  label: string
  section: NavSectionKey
  icon: LucideIcon
  roles: UserRole[]
  badge?: string
}

export const NAV_SECTION_LABELS: Record<NavSectionKey, string> = {
  overview: 'Care Overview',
  monitoring: 'Safety & Monitoring',
  care: 'Health, Medication & Reports',
  account: 'Care Circle & Settings',
}

export const APP_NAV_ITEMS: AppNavItem[] = [
  {
    path: '/dashboard',
    label: 'Home Dashboard',
    section: 'overview',
    icon: Home,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/caregiver',
    label: 'Caregiver Hub',
    section: 'overview',
    icon: HeartHandshake,
    roles: ['CAREGIVER', 'PATIENT'],
    badge: 'Role',
  },
  {
    path: '/monitoring',
    label: 'Live CCTV & AI',
    section: 'monitoring',
    icon: Camera,
    roles: ['PATIENT', 'CAREGIVER'],
    badge: 'Live',
  },
  {
    path: '/fall-history',
    label: 'Fall History',
    section: 'monitoring',
    icon: Clock,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/safe-zone',
    label: 'Safe Zone Map',
    section: 'monitoring',
    icon: Shield,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/live-location',
    label: 'Live Location',
    section: 'monitoring',
    icon: MapPin,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/emergency-alert',
    label: 'Emergency SOS',
    section: 'monitoring',
    icon: ShieldAlert,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/medications',
    label: 'Medications',
    section: 'care',
    icon: Pill,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/reports',
    label: 'Care Reports',
    section: 'care',
    icon: FileText,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/analytics',
    label: 'Detection Analytics',
    section: 'care',
    icon: BarChart3,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/vitals',
    label: 'Vital Signs',
    section: 'care',
    icon: HeartPulse,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/health-summary',
    label: 'Health Summary',
    section: 'care',
    icon: Activity,
    roles: ['CAREGIVER', 'PATIENT'],
  },
  {
    path: '/risk-prediction',
    label: 'Risk Insights',
    section: 'care',
    icon: TrendingUp,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/safety-tips',
    label: 'Safety Guide',
    section: 'care',
    icon: Compass,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/contacts',
    label: 'Emergency Contacts',
    section: 'account',
    icon: Users,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/notifications',
    label: 'Notifications',
    section: 'account',
    icon: Bell,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/devices',
    label: 'Connected Devices',
    section: 'account',
    icon: Cpu,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/profile',
    label: 'User Profile',
    section: 'account',
    icon: User,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/settings',
    label: 'Settings',
    section: 'account',
    icon: Settings,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/help',
    label: 'Help & Support',
    section: 'account',
    icon: HelpCircle,
    roles: ['PATIENT', 'CAREGIVER'],
  },
  {
    path: '/design-system',
    label: 'Design System',
    section: 'account',
    icon: Palette,
    roles: ['PATIENT', 'CAREGIVER'],
  },
]

export const MOBILE_BOTTOM_NAV_ITEMS = [
  { path: '/dashboard', label: 'Home', icon: Home },
  { path: '/fall-history', label: 'History', icon: Clock },
  { path: '/reports', label: 'Reports', icon: BarChart3 },
  { path: '/notifications', label: 'Alerts', icon: Bell },
  { path: '/profile', label: 'Profile', icon: LayoutGrid },
]

export function getRouteTitle(pathname: string): { title: string; eyebrow: string } {
  const match = APP_NAV_ITEMS.find((item) => pathname === item.path)
  if (match) {
    return { title: match.label, eyebrow: NAV_SECTION_LABELS[match.section] }
  }
  if (pathname.startsWith('/medications')) {
    return { title: 'Medications', eyebrow: 'Health, Medication & Reports' }
  }
  if (pathname.startsWith('/profile')) {
    return { title: 'User Profile', eyebrow: 'Care Circle & Settings' }
  }
  if (pathname === '/ai-analysis') {
    return { title: 'AI Movement Analysis', eyebrow: 'Safety & Monitoring' }
  }
  if (pathname === '/detection-result') {
    return { title: 'Detection Result', eyebrow: 'Safety & Monitoring' }
  }
  if (pathname === '/sos-confirmation') {
    return { title: 'SOS Delivery Status', eyebrow: 'Safety & Monitoring' }
  }
  return { title: 'Safe Fall', eyebrow: 'Clinical Monitoring' }
}

