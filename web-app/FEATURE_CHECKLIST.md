# Safe Fall Web Application — Feature Checklist

Tracked against the Android application and existing PHP/MySQL backend (`c:\xampp1\htdocs\fall_backend`).

## Completed Foundations & Core Pages
- [x] **Project Setup & Configuration**: React 19 + Vite + TypeScript + Tailwind CSS v4 + Axios proxy (`/api` → `http://localhost/fall_backend`)
- [x] **Design System & Layouts**: Clinical theme tokens, `SafeFallLogo`, reusable UI library (`Button`, `Card`, `StatCard`, `DataTable`, `Dialog`, `ConfirmDialog`, `Input`, `PasswordInput`, `Select`, `Textarea`, `Badge`, `Tabs`, `Skeleton`, `EmptyState`, `AlertBanner`, `ToastViewport`), `AppLayout`, `AuthLayout`, `Sidebar`, `TopNavbar`, `MobileBottomNav`
- [x] **Authentication & Onboarding Module**:
  - [x] Splash Screen (`/splash`) with manual "Get started" button only (no auto timer)
  - [x] Onboarding Carousel (`/onboarding`)
  - [x] Role-aware Sign In (`/login` → `auth/login.php`, session persistence & expiry handling)
  - [x] Registration (`/register` → `auth/signup.php`, Patient / Caregiver roles)
  - [x] Account Recovery / Password Reset (`/forgot-password` → `auth/forgotpassword.php`)
  - [x] Post-signup Profile Setup (`/profile-setup` → `profile/profile_edit.php`) & Device Connection (`/connect-device` → `device/register_token.php`)
  - [x] Protected Routes, role-based navigation, and Logout
- [x] **Role Dashboards**:
  - [x] Patient Home Dashboard (`/dashboard`) — live vitals edit, safety status toggle, medications quick-take, SOS dispatch, fall analytics chart & history table, notifications feed
  - [x] Caregiver Dashboard (`/caregiver`) — urgent alert triage queue, acknowledge/resolve/dismiss actions, live camera/AI telemetry, adherence & notifications

## Feature Modules (In Progress)
- [x] **Module 1: Live CCTV Monitoring, AI Movement Analysis & Detection Result** (`/monitoring`, `/ai-analysis`, `/detection-result`) — RTSP camera CRUD (`cameras_list/add/update/delete`), connection testing (`test_connection.php`), Python AI service status (`service_status.php`), MJPEG/Snapshot proxy (`stream.php`), WebRTC webcam snapshot upload, AI analysis summary, detection review & incident actions (`fall_action.php`)
- [x] **Module 2: Fall History, Evidence Upload & Emergency SOS Response** (`/fall-history`, `/emergency-alert`, `/sos-confirmation`) — searchable/filterable fall timeline, incident add/edit/delete/acknowledge/resolve/dismiss (`fall_action.php`), photo/video evidence upload (`upload_evidence.php`) & player/lightbox, 26s SOS countdown, `send_sos.php` dispatch, `sos_history.php` log & click-to-call responders
- [x] **Module 3: Emergency Contacts, Live GPS Location & Safe Zone Geofencing** (`/contacts`, `/live-location`, `/safe-zone`) — Emergency Contacts full CRUD (`contacts_fetch/add/update/delete.php`), Primary responder priority, click-to-call, Live Browser GPS (`navigator.geolocation`), interactive OpenStreetMap embed, Google Maps links, SOS location share, and browser Safe Zone Haversine geofencing with `notifications_action.php` alert logging (with browser scope noted for background geofencing)
- [x] **Module 4: Medication Reminders, Schedule CRUD & Dose History** (`/medications`, `/medications/new`, `/medications/:id/edit`, `/medications/history`) — 7-day date strip, adherence tracker, global reminder toggle (`save_prefs`), Taken/Skip logging (`set_dose_status`), full Add/Edit/Archive CRUD (`medication_save.php`), and date/status filtered Dose History (`medication_history.php`)
- [x] **Module 5: Health Reports, Analytics, Vital Signs, Summary, Risk & Safety** (`/reports`, `/analytics`, `/vitals`, `/health-summary`, `/care-notes`, `/risk-prediction`, `/safety-tips`) — printable & CSV-exportable Care Reports, Fall Analytics by date/room/source, Vitals editor + baseline health metrics (`profile_add.php`), Patient Health Summary & local Care Notes, real-data Risk & Readiness Insights, and interactive Home Safety Checklist
- [x] **Module 6: Notifications, Connected Devices, Profile, Settings & Help** (`/notifications`, `/devices`, `/profile`, `/profile/edit`, `/settings`, `/help`) — Notifications filter/search + mark-read/mark-all-read/add/delete (`notifications_action.php`), Connected Devices registration (`register_token.php`) & CCTV overview, Profile view & Edit with avatar resize (`profile_fetch/edit.php`), synced Settings (`dashboard_update.php`, `medication_save.php`) & Sign Out confirmation, and searchable FAQ + Support mailto helper

## Browser Limitations vs Android Native Features
- **RTSP Direct Playback**: Browsers cannot decode raw `rtsp://` streams directly; Safe Fall web uses the PHP/Python MJPEG proxy (`/api/cctv/stream.php?type=mjpeg`), requiring the local Python AI CCTV service on port 8080.
- **Background OS Geofencing & On-Device ML Kit Pose**: Safe Zone monitoring and Web Webcam snapshot capture operate actively while the browser tab is open; background OS geofencing when the app is closed and Android ML Kit skeletal inference remain native Android capabilities.
