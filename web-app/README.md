# Safe Fall — Web Application

> Clinical Fall Detection, AI CCTV Monitoring, Medication Adherence & Connected Care Platform (React + TypeScript Companion to the Android App & PHP/MySQL Backend).

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Technology Stack](#2-technology-stack)
3. [System Architecture](#3-system-architecture)
4. [Folder Structure](#4-folder-structure)
5. [Android and Web Feature Comparison](#5-android-and-web-feature-comparison)
6. [API Integration Documentation](#6-api-integration-documentation)
7. [Database Integration Overview](#7-database-integration-overview)
8. [AI, SLM, and RAG Integration Details](#8-ai-slm-and-rag-integration-details)
9. [Installation and Execution Instructions](#9-installation-and-execution-instructions)
10. [Environment Variable Configuration](#10-environment-variable-configuration)
11. [Production Deployment Instructions](#11-production-deployment-instructions)
12. [Testing and Verification Report](#12-testing-and-verification-report)
13. [Known Limitations](#13-known-limitations)

---

## 1. Project Overview

**Safe Fall** is a connected-care and fall-detection platform designed for elderly or at-risk **Patients** and their **Caregivers**. Both the existing Android application (`com.example.simats`) and this React web application share the same PHP REST API (`fall_backend`) and MySQL database (`fall`), enabling users to sign in with the exact same account credentials and view synchronized data across mobile and desktop/mobile web browsers.

Key platform capabilities implemented in the web workspace include:
- Role-aware authentication (`PATIENT` and `CAREGIVER`), onboarding, profile setup, device registration, and password recovery.
- Real-time patient safety hero status, caregiver multi-card oversight, heart rate / SpO2 telemetry, and physical health metrics (`dashboard_vitals` and `users`).
- Live CCTV camera management (RTSP camera CRUD, connection verification, AI daemon health status, MJPEG/snapshot proxying, and browser webcam evidence capture).
- Complete fall incident lifecycle (`add`, `acknowledge`, `resolve`, `dismiss`, `edit`, `delete`), multipart photo/video evidence upload, and searchable incident tables.
- Emergency Care Circle contacts CRUD, 26-second SOS escalation countdown UI, SOS dispatch logging, and delivery audit history.
- Medication scheduling CRUD, per-date dose logging (`TAKEN`, `SKIPPED`, `MISSED`), reminder preferences, and filterable dose history.
- Live browser GPS coordinates map, home Safe Zone distance checks, CSV & printable care reports, risk readiness indicators, notification inbox, profile editor, and clinical design system tokens.

---

## 2. Technology Stack

### Web Application (`web-app/`)
| Layer | Technology | Version |
| :--- | :--- | :--- |
| UI Library | React & React DOM | `19.3.1` |
| Language | TypeScript | `~7.0.2` |
| Build Tool & Dev Proxy | Vite (`@vitejs/plugin-react`) | `^8.4.0` |
| Styling | Tailwind CSS (`@tailwindcss/vite`) | `^4.3.5` |
| Routing | React Router DOM (`BrowserRouter`) | `^7.18.7` |
| HTTP Client | Axios | `^1.22.0` |
| Icons | Lucide React | `^1.87.0` |
| Linter | Oxlint | `^1.94.0` |

### Existing Workspace Components (Preserved Untouched)
| Component | Location | Stack |
| :--- | :--- | :--- |
| **Android Mobile App** | `app/` | Kotlin `2.2.10`, Jetpack Compose Material 3 (`compileSdk 37`, `minSdk 24`), OkHttp `4.12.0`, DataStore `1.1.1`, CameraX `1.4.1`, ML Kit Pose (`18.0.0-beta5`) & Object Detection (`17.0.2`), Google Maps (`19.0.0`) & Location (`21.3.0`), OSMDroid (`6.1.20`), Media3 ExoPlayer (`1.5.1`), Firebase Cloud Messaging (`26.0.2`). |
| **PHP REST Backend** | `c:\xampp1\htdocs\fall_backend` | PHP (XAMPP Apache), `mysqli` prepared statements, JSON REST APIs, `cURL` (CCTV proxy & SMS/FCM providers). |
| **MySQL Database** | Database `fall` on `localhost` | MariaDB / MySQL (`InnoDB`, `utf8mb4`). |
| **Python CCTV AI Daemon** | `cctv_service/` | Python, OpenCV (`>=4.8.0`), Ultralytics YOLOv8n-Pose (`>=8.0.0`), PyTorch (`>=2.0.0`), Torchvision, PyMySQL, Requests, NumPy, Pillow (HTTP/MJPEG/HLS server on port `8080`). |

---

## 3. System Architecture

```mermaid
flowchart LR
    Web["React Web App<br/>(Vite / Browser :5173)"] -- "/api/*" --> Proxy["Vite Dev Proxy<br/>(or Reverse Proxy in Prod)"]
    Android["Android Compose App<br/>(OkHttp + CameraX + ML Kit)"] -- "HTTP / HTTPS" --> PHP
    Proxy -- "http://localhost/fall_backend/*" --> PHP["PHP REST Backend<br/>(XAMPP Apache)"]
    PHP -- "mysqli" --> DB[("MySQL Database<br/>schema: fall")]
    PHP -- "http://127.0.0.1:8080/*" --> PyAI["Python CCTV AI Service<br/>(YOLOv8n-Pose :8080)"]
    PyAI -- "RTSP / VideoWriter" --> RTSP["IP / RTSP Cameras<br/>(e.g. Tapo C200)"]
    PyAI -- "fall_action / upload_evidence / update_status" --> PHP
```

### Frontend Data Flow & Performance Architecture
- **Route Code Splitting:** All page modules in [AppRoutes.tsx](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/web-app/src/routes/AppRoutes.tsx) load lazily via `React.lazy()` and `<Suspense>` so initial boot loads only the core shell.
- **Shared TTL Cache & In-Flight Deduplication:** [useDashboardData.ts](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/web-app/src/hooks/useDashboardData.ts) deduplicates concurrent dashboard bundle fetches (`inFlightRequests`), caches user datasets for `25s` (`dashboardCache`), notifies [AppLayout.tsx](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/web-app/src/layouts/AppLayout.tsx) header badges via `subscribeDashboardUpdates`, and invalidates caches on writes (`clearDashboardCache`).
- **Same-Origin Dev Proxy & Media Resolution:** [vite.config.ts](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/web-app/vite.config.ts) proxies `/api/*` to Apache and `/cctv-service/*` to port `8080`. [mediaUrl.ts](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/web-app/src/utils/mediaUrl.ts) rewrites backend media URLs through `VITE_API_BASE_URL` and filters Android-local `file://` or `content://` URIs safely.

---

## 4. Folder Structure

### Root Workspace
```text
Fall/
├── app/                     # Existing Kotlin + Jetpack Compose Android application
├── cctv_service/            # Python RTSP ingestion & YOLOv8-pose monitoring service (:8080)
│   ├── models/              # yolov8n-pose.pt weights directory
│   ├── camera_stream_worker.py
│   ├── config.py
│   ├── hls_streamer.py
│   ├── main.py
│   ├── pose_detector.py
│   ├── requirements.txt
│   ├── start_service.bat
│   ├── temporal_tracker.py
│   └── test_camera.py
├── web-app/                 # React + TypeScript + Vite web application
└── yolov8n-pose.pt          # Root YOLO pose weights file
```

### `web-app/src/` Structure
```text
web-app/
├── public/
│   └── safe-fall-logo.jpg
├── .env / .env.example
├── index.html
├── package.json
├── vite.config.ts
└── src/
    ├── App.tsx
    ├── index.css
    ├── main.tsx
    ├── components/
    │   ├── BrandLogo.tsx
    │   ├── index.ts
    │   ├── dashboard/       # FallActivityChart, SafetyHeroCard, VitalsDialogs
    │   └── ui/              # AlertBanner, Avatar, Badge, Button, Card, DataTable, Dialog,
    │                        # EmptyState, Input, PageHeader, SafeFallLogo, Skeleton,
    │                        # Tabs, ToastViewport, ToggleSwitch
    ├── hooks/               # useAuth, useDashboardData, useDebounce, useToast
    ├── layouts/             # AppLayout, AuthLayout, MobileBottomNav, Sidebar, TopNavbar
    ├── pages/
    │   ├── account/         # DevicesPage, HelpSupportPage, NotificationsPage,
    │   │                    # ProfileEditPage, ProfilePage, SettingsPage
    │   ├── auth/            # ConnectDevicePage, ForgotPasswordPage, LoginPage,
    │   │                    # OnboardingPage, ProfileSetupPage, RegisterPage, SplashPage
    │   ├── carecircle/      # ContactsPage, LiveLocationPage, SafeZonePage
    │   ├── dashboard/       # CaregiverDashboardPage, PatientDashboardPage
    │   ├── health/          # CareReportsPage, DetectionAnalyticsPage, HealthSummaryPage,
    │   │                    # RiskPredictionPage, SafetyTipsPage, VitalSignsPage
    │   ├── incidents/       # EmergencyAlertPage, FallHistoryPage, SosConfirmationPage
    │   ├── medications/     # MedicationFormPage, MedicationHistoryPage, MedicationsPage
    │   ├── monitoring/      # AiAnalysisPage, CameraFormModal, DetectionResultPage,
    │   │                    # LiveMonitoringPage
    │   └── DesignSystemPage.tsx
    ├── routes/              # AppRoutes, ProtectedRoute, navigationConfig
    ├── services/            # apiClient, authService, cctvService, dashboardService,
    │                        # fallService, medicationService, notificationsService,
    │                        # profileService, sosService
    ├── store/               # AuthContext, ToastContext + context instances
    ├── types/               # api.types, backend.types, ui.types
    └── utils/               # authValidation, cn, env, formatters, mediaUrl
```

---

## 5. Android and Web Feature Comparison

Every Android `AppScreen` (`34` destinations in `MainActivity.kt`) has a corresponding route and module in the React web application (`37` configured routes including root `/` and `/design-system`).

| Feature / Module | Android Screen (`AppScreen`) | Web Route (`AppRoutes.tsx`) | Integration & Behavior Comparison |
| :--- | :--- | :--- | :--- |
| **Splash & Onboarding** | `SPLASH`, `ONBOARDING` | `/splash`, `/onboarding` | **Full parity.** Responsive clinical entry screens navigating to `/login`. |
| **Login & Sign Up** | `LOGIN`, `REGISTER` | `/login`, `/register` | **Full parity.** Uses `POST /auth/login.php` and `POST /auth/signup.php` with role selection (`PATIENT` / `CAREGIVER`). |
| **Forgot / Reset Password** | `RESET_PASSWORD` (local UI check only) | `/forgot-password` | **Web upgrades integration.** Android validates a 6-digit code locally without an API call; Web performs client 6-digit verification challenge followed by a real `POST /auth/forgotpassword.php` MySQL password update. |
| **Profile Setup & Edit** | `PROFILE_SETUP`, `EDIT_PROFILE` | `/profile-setup`, `/profile/edit` | **Full parity.** Syncs `fullname`, `phone`, `dob`, `gender`, `home_address`, and base64/resized `profile_photo` via `profile_edit.php`. |
| **Connect Device** | `CONNECT_DEVICE` | `/connect-device` | **Parity with API sync.** Registers browser ID or selected device categories to `/device/register_token.php`. Android list is local UI choices; Web persists entries in `user_devices`. |
| **Patient & Caregiver Dashboards** | `HOME_DASHBOARD`, `CAREGIVER_DASHBOARD` | `/dashboard`, `/caregiver` | **Full parity.** Role-based landing routes sharing MySQL telemetry (`dashboard_fetch.php`), active incident alerts, quick SOS trigger, medication adherence, and unread notification badges. |
| **Live CCTV Monitoring** | `LIVE_MONITORING` | `/monitoring` | **Adapted for browser constraints.** Both support full CCTV camera CRUD (`cameras_*`), RTSP connection testing, and MJPEG stream playback via Python daemon `:8080` / `stream.php`. Android runs continuous on-device ML Kit Pose/Object detection on CameraX frames; Web provides browser `getUserMedia` webcam preview with manual snapshot/incident logging (`fall_action.php` + `upload_evidence.php`) and relies on `cctv_service` for automated AI pose detection. |
| **AI Movement Analysis** | `AI_ANALYSIS` (`AnalysisRepository` static data) | `/ai-analysis` | **Web uses live backend telemetry.** Displays real Python daemon AI camera tracking states (`cctv/service_status.php`), real camera summaries, and captured incident media frames. |
| **Detection Result** | `DETECTION_RESULT` | `/detection-result` | **Full parity.** Inspects incident photo/video evidence, confidence/details, and `acknowledge` / `resolve` actions. |
| **Emergency SOS Alert** | `EMERGENCY_ALERT` | `/emergency-alert` | **Adapted for browser constraints.** Both include a 26-second escalation countdown, browser/device GPS lookup, safe cancellation (`resolve` + `dashboard_update.php`), and `send_sos.php` dispatch. Android also records continuous CameraX MP4 clips automatically during countdown. |
| **SOS Confirmation** | `SOS_CONFIRMATION` | `/sos-confirmation` | **Full parity.** Displays latest dispatch status (`NOT_CONFIGURED` / delivery counts), per-contact status from `sos_history.php`, and clickable `tel:` call links. |
| **Fall History & Evidence** | `FALL_HISTORY` | `/fall-history` | **Full parity.** Searchable, debounced, status-filtered table/cards with `add`, `edit`, `acknowledge`, `resolve`, `dismiss`, `delete`, media viewer dialog, and multipart `upload_evidence.php`. |
| **Emergency Contacts** | `EMERGENCY_CONTACTS` | `/contacts` | **Full parity.** Full CRUD (`contacts_fetch`, `contacts_add`, `contacts_update`, `contacts_delete`), primary contact badge, `tel:` quick dial, and SOS delivery history table. |
| **Safe Zone Monitoring** | `SAFE_ZONE_MONITORING` | `/safe-zone` | **Foreground browser scope.** Android runs a background `SafeZoneMonitoringService` (`FusedLocationProviderClient` every 10s) + native Google Maps; Web stores per-account center/radius in `localStorage` (matching Android `SafeZoneRepository` local persistence), evaluates distance via Haversine + browser Geolocation while open, and logs exit alerts to `notifications_action.php`. |
| **Live GPS Location** | `LIVE_LOCATION` | `/live-location` | **Browser Geolocation + OSM Embed.** Android uses OSMDroid + `FusedLocationProviderClient` + Android `Geocoder`; Web uses `navigator.geolocation`, embedded OpenStreetMap iframe, Google Maps link, coordinate copy, and Share Location via SOS. |
| **Medications & Dose Logs** | `MEDICATION_REMINDERS`, `ADD_MEDICATION`, `EDIT_MEDICATION`, `MEDICATION_HISTORY` | `/medications`, `/medications/new`, `/medications/:id/edit`, `/medications/history` | **Full CRUD parity (minus OS alarm clock).** Both share `medications`, `medication_schedules`, `medication_dose_history`, and `medication_reminder_prefs`. Android schedules native `AlarmManager` alarms; Web syncs reminder toggles in MySQL without background OS alarm triggers. |
| **Vital Signs & Health Metrics** | `VITAL_SIGNS` (`VitalsRepository` static) | `/vitals` | **Web uses real MySQL data.** Reads/updates heart rate, SpO2, and wearable name via `dashboard_fetch.php` / `dashboard_update.php`, and saves age/gender/height/weight via `profile_add.php`. |
| **Care Reports & Analytics** | `CARE_REPORTS`, `DETECTION_ANALYTICS` | `/reports`, `/analytics` | **Web computes real metrics.** Aggregates real MySQL fall incidents, dose adherence rates, room distribution charts, CSV download, and print-friendly layout (`@media print`). Android analytics repo uses static demo metrics. |
| **Health Summary & Care Notes** | `HEALTH_SUMMARY` (`HealthSummaryRepository` static) | `/health-summary`, `/care-notes` | **Real metrics + local notes.** Web renders consolidated patient metrics from MySQL plus per-user browser-stored Care Notes (`localStorage`). |
| **AI Risk Prediction** | `AI_RISK_PREDICTION` (`RiskPredictionRepository` static demo) | `/risk-prediction` | **Fact-based MySQL readiness signals.** Computes readiness factors directly from active falls, today's medication adherence, monitoring state, and emergency contacts count. |
| **Safety Tips & Checklist** | `SAFETY_TIPS` | `/safety-tips` | **Full parity.** Interactive home safety checklist persisted per user in `localStorage`. |
| **Notifications Inbox** | `NOTIFICATIONS` | `/notifications` | **Full parity.** List, filter (`ALL`, `UNREAD`, `EMERGENCY`, `INFO`), debounced search, `add`, `mark_read`, `mark_all_read`, `delete`, synced with header unread badge. (Browser does not register native FCM background push service workers). |
| **Connected Devices** | `DEVICE_CONNECTION` (hardcoded mock wearables) | `/devices` | **Real backend integration.** Registers devices to `user_devices` (`register_token.php`), updates `connected_device` (`dashboard_update.php`), and lists live `cctv_cameras`. (No browser BLE/Bluetooth pairing). |
| **Profile, Settings & Help** | `USER_PROFILE`, `SETTINGS_PREFERENCES`, `HELP_SUPPORT` | `/profile`, `/settings`, `/help` | **Full parity.** Profile summary, monitoring & reminder MySQL toggles, browser location prompt preference, FAQ search, and `mailto:` support draft. |

---

## 6. API Integration Documentation

All web requests flow through [apiClient.ts](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/web-app/src/services/apiClient.ts) (`baseURL = import.meta.env.VITE_API_BASE_URL || '/api'`, `timeout = 15000ms`), matching the PHP backend's `{ success: boolean, message: string, ... }` envelope. During development, Vite rewrites `/api/*` to `http://localhost/fall_backend/*`.

| Service Module | Method | Endpoint | Primary Request Params / Body | Response Payload Highlights |
| :--- | :--- | :--- | :--- | :--- |
| **Auth** (`authService`) | `POST` | `/auth/login.php` | `{ email, password }` | `user: { id, fullname, email, role }` |
| | `POST` | `/auth/signup.php` | `{ fullname, email, phone, password, role }` | `{ success, message }` |
| | `POST` | `/auth/forgotpassword.php` | `{ email, password }` | `{ success, message }` |
| | `POST` | `/auth/update_fcm_token.php` | `{ email, fcm_token }` | `{ success, message }` |
| | `POST` | `/device/register_token.php` | `{ email, device_id?, device_name?, device_type?, fcm_token? }` | `{ device_id, fcm_token }` |
| **Profile** (`profileService`) | `POST` | `/profile/profile_fetch.php` | `{ email }` | `profile: { id, fullname, email, phone, dob, gender, home_address, profile_photo }` |
| | `POST` | `/profile/profile_edit.php` | `{ email, fullname?, phone?, dob?, gender?, home_address?, profile_photo? }` | `{ success, message }` |
| | `POST` | `/profile/profile_add.php` | `{ email, age, gender, height, weight }` | `{ success, message }` |
| **Dashboard** (`dashboardService`) | `GET` | `/dashboard/dashboard_fetch.php` | `?email=` | `vitals: { safety_status, safety_headline, safety_subtext, monitoring_active, connected_device, heart_rate, blood_oxygen, ... }` |
| | `POST` | `/dashboard/dashboard_update.php` | `{ email, safety_status?, safety_headline?, safety_subtext?, monitoring_active?, connected_device?, heart_rate?, ... }` | `{ success, message }` |
| **CCTV & Streams** (`cctvService`) | `GET` | `/cctv/cameras_list.php` | `?email=` | `cameras: NormalizedCctvCamera[]` (with masked RTSP & derived proxy URLs) |
| | `POST` | `/cctv/cameras_add.php` | `{ email, camera_name, room_name, description?, ip_address?, port?, username?, password?, stream_path?, rtsp_url?, stream_type? }` | `camera`, `id` |
| | `POST` | `/cctv/cameras_update.php` | `{ id, email, ... }` | `{ success, message }` |
| | `POST` | `/cctv/cameras_delete.php` | `{ id, email }` | `{ success, message }` |
| | `POST` | `/cctv/test_connection.php` | `{ email, camera_id?, ip_address?, port?, username?, password?, stream_path?, rtsp_url? }` | `connection_status`, `tcp_reachable`, `rtsp_verified`, `working_rtsp_url_masked`, `preview_snapshot_base64` |
| | `GET` | `/cctv/service_status.php` | — | `service_online`, `status` (`ONLINE` / `OFFLINE`), `details` (HTTP `503` when port `8080` offline) |
| | `GET` | `/cctv/stream.php` | `?cam=<id>&type=mjpeg\|snapshot` or `&file=index.m3u8` | Proxies live MJPEG, JPEG snapshots, or HLS chunks from port `8080` |
| **Fall Incidents** (`fallService`) | `GET` | `/fall/fall_history.php` | `?email=` | `records: FallRecordDto[]` |
| | `POST` | `/fall/fall_action.php` | `{ action: 'add'\|'update_by_incident'\|'edit'\|'acknowledge'\|'resolve'\|'dismiss'\|'delete', email, ... }` | `id`, `incident_id`, lifecycle confirmation |
| | `POST` | `/fall/upload_evidence.php` | `multipart/form-data` (`email`, `incident_id`, `media_type`, `file`) | `relative_url`, `filename`, `media_type`, `size` (`jpg/jpeg/png/mp4/mov/webm`) |
| **SOS & Contacts** (`sosService`) | `GET` | `/sos/contacts_fetch.php` | `?email=` | `contacts: EmergencyContactDto[]` |
| | `POST` | `/sos/contacts_add.php` | `{ email, contact_name, country_code, phone_number, relationship, is_primary }` | `{ success, id }` |
| | `POST` | `/sos/contacts_update.php` | `{ id, email, ... }` | `{ success, message }` |
| | `POST` | `/sos/contacts_delete.php` | `{ id, email }` | `{ success, message }` |
| | `POST` | `/sos/send_sos.php` | `{ email, user_name?, message?, latitude?, longitude?, location_text? }` | `sos_alert_id`, `delivery_status`, `delivered_count`, `failed_count`, `total_contacts`, `deliveries[]` |
| | `GET` | `/sos/sos_history.php` | `?email=` | `records: SosHistoryRecordDto[]` |
| **Medications** (`medicationService`) | `GET` | `/medication/medication_list.php` | `?email=` | `medications[]`, `dose_logs[]`, `reminder_prefs` |
| | `POST` | `/medication/medication_save.php` | `{ action: 'add'\|'edit'\|'delete'\|'set_dose_status'\|'set_reminder_prefs', email, ... }` | `{ success, id?, status?, actual_taken_time? }` |
| | `GET` | `/medication/medication_history.php` | `?email=&start_date=&end_date=&status=` | `history: MedicationDoseLogDto[]` |
| **Notifications** (`notificationsService`) | `GET` | `/notifications/notifications_list.php` | `?email=` | `notifications: NotificationDto[]` |
| | `POST` | `/notifications/notifications_action.php` | `{ action: 'mark_read'\|'mark_all_read'\|'add'\|'delete', email, id?, ... }` | `{ success, id? }` |

---

## 7. Database Integration Overview

The platform uses the MySQL schema `fall` configured in [config.php](file:///c:/xampp1/htdocs/fall_backend/config/config.php) (`localhost`, user `root`, database `fall`, `utf8mb4`), defined across `c:\xampp1\htdocs\fall_backend\fall (1).sql`, `database/migration_phase1.sql`, and `database/migration_phase3_cctv.sql`.

| MySQL Table | Purpose & Key Columns | Consuming Endpoints |
| :--- | :--- | :--- |
| `users` | Account credentials (`password_hash`), role (`PATIENT`/`CAREGIVER`), profile info (`fullname`, `phone`, `dob`, `age`, `gender`, `home_address`, `profile_photo`, `height`, `weight`), `fcm_token`. | `auth/*`, `profile/*` |
| `dashboard_vitals` | Per-user safety hero banner (`safety_status`, `safety_headline`, `safety_subtext`), `monitoring_active`, `connected_device`, `heart_rate`, `blood_oxygen`. | `dashboard_fetch.php`, `dashboard_update.php` |
| `fall_records` | Fall incidents (`incident_id` indexed to prevent duplicates, `person_name`, `event_time`, `location`, `status`, `source_type`, `camera_id`, `photo_url`, `video_url`, `detection_result`, `gps_location`, `acknowledged_by`, `resolved_by`, `resolution_notes`). | `fall_history.php`, `fall_action.php`, `upload_evidence.php` |
| `cctv_cameras` | Registered RTSP cameras (`user_email`, `camera_name`, `room_name`, `description`, `rtsp_url`, `stream_type`, `hls_stream_url`, `connection_status`, `last_error`, `fps`, `resolution`, `ip_address`, `port`, `username`, `password`, `last_heartbeat`). | `cctv/cameras_*.php`, `test_connection.php`, `update_status.php` |
| `emergency_contacts` | Care circle responders (`user_email`, `contact_name`, `country_code`, `phone_number`, `relationship`, `is_primary`, `fcm_token`). | `sos/contacts_*.php`, `sos/send_sos.php` |
| `sos_alerts` & `sos_alert_deliveries` | Parent SOS dispatch audit log (`latitude`, `longitude`, `location_text`, `delivery_status`, counts) and per-contact delivery status rows. | `sos/send_sos.php`, `sos/sos_history.php` |
| `medications`, `medication_schedules`, `medication_dose_history`, `medication_reminder_prefs` | Active prescriptions, repeat schedules (`DAILY`, `SELECTED_DAYS`), immutable historical dose log snapshots (`dose_date`, `status`), and reminder toggle state. | `medication_list.php`, `medication_save.php`, `medication_history.php` |
| `notifications` | User alert & report timeline (`title`, `description`, `time_text`, `tag_text`, `tag_type`, `is_read`). | `notifications_list.php`, `notifications_action.php`, `send_sos.php` |
| `user_devices` | Registered client devices (`device_id`, `device_name`, `device_type`, `fcm_token`, `is_active`, `last_active`). | `device/register_token.php` |

### Browser-Local vs. MySQL Persistence Boundaries
Because the existing PHP backend has no tables for Safe Zone geofence rules, Home Safety checklists, or Care Notes (Android likewise stores Safe Zone configs locally in `SessionManager` Jetpack DataStore), the web app stores those three items per account in `localStorage` and explicitly indicates this scope in the UI:
- `safe_fall_session_v1` — Signed-in profile metadata (`id`, `fullname`, `email`, `role`, `expiresAtMs`; 24h client TTL, zero passwords stored).
- `safe_fall_web_device_id` — Persistent browser device identifier for `/device/register_token.php`.
- `safe_fall_safezone_v1_<email>` — Safe Zone center coordinates, radius, and toggle state.
- `safe_fall_care_notes_<email>` — Caregiver notes in Health Summary.
- `safe_fall_safety_checklist_<email>` — Checked Home Safety habits.
- `safe_fall_loc_pref_<email>` — Browser location prompt preference.

---

## 8. AI, SLM, and RAG Integration Details

**Verified Audit Finding (SLM / LLM / RAG):**
A workspace-wide scan across Android (`.kt`), Python (`.py`), PHP (`.php`), Web (`.ts`/`.tsx`), Gradle configs, and model assets confirmed that **no Small Language Model (SLM), Large Language Model (LLM), embedding model, vector database, or Retrieval-Augmented Generation (RAG) pipeline exists anywhere in this project.** Therefore, no synthetic chatbot or fake RAG endpoint was fabricated in the web application.

**Actual AI Computer-Vision Architecture in the Project:**
1. **Server / Desktop CCTV AI Pipeline (`cctv_service/` + `yolov8n-pose.pt`):**
   - Loads Ultralytics **YOLOv8n-Pose** (`yolov8n-pose.pt`, 17 COCO body keypoints; falls back to OpenCV contour geometry if Ultralytics is absent) in [pose_detector.py](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/cctv_service/pose_detector.py).
   - Evaluates torso inclination angle, bounding-box width/height aspect ratio (`> 1.08`), vertical downward descent velocity, and post-impact inactivity over a 25-frame temporal window in [temporal_tracker.py](file:///c:/Users/ADMIN/AndroidStudioProjects/Fall/cctv_service/temporal_tracker.py) using a 5-stage state machine (`NORMAL` → `FALL_SUSPECTED` → `FALL_IN_PROGRESS` → `FALL_CONFIRMED` → `RECOVERY`).
   - Streams annotated MJPEG/HLS/JPEG snapshots on port `8080` and automatically pushes confirmed fall incidents and MP4/JPEG evidence clips to the PHP backend (`fall_action.php` & `upload_evidence.php`), which both Android and Web immediately display on `/ai-analysis`, `/detection-result`, `/fall-history`, and `/monitoring`.
2. **Android On-Device Vision (`PoseMovementAnalyzer.kt`):**
   - Runs **Google ML Kit Pose Detection** + **ML Kit Object Detection** directly on Android `CameraX` frames using an equivalent 5-stage deterministic biomechanical state machine.
3. **Web App AI Integration (`/monitoring`, `/ai-analysis`, `/detection-result`, `/risk-prediction`):**
   - Consumes `/api/cctv/service_status.php` (polling every 5s when live CCTV streaming is active) to render live YOLOv8 daemon health and per-camera tracking status, displays annotated `/api/cctv/stream.php` MJPEG/snapshot streams, presents captured incident evidence frames, and computes factual safety-readiness insights from live MySQL records.

---

## 9. Installation and Execution Instructions

### Prerequisites
- **Node.js & npm** (tested with `node` + `npm` on Windows).
- **XAMPP** (Apache + MariaDB/MySQL) installed with `fall_backend` hosted at `http://localhost/fall_backend` and database `fall` imported (`fall (1).sql`, `migration_phase1.sql`, `migration_phase3_cctv.sql`).
- *(Optional for live RTSP pose AI)* **Python 3.10+** with packages from `cctv_service/requirements.txt`.

### Step 1: Start Backend Services
1. Launch **Apache** and **MySQL** in XAMPP Control Panel (`c:\xampp1\xampp-control.exe`).
2. Verify PHP backend reachability in a browser or terminal: `http://localhost/fall_backend/cctv/service_status.php`.

### Step 2: *(Optional)* Start Python CCTV AI Service (`:8080`)
```bash
cd cctv_service
pip install -r requirements.txt
python main.py
```

### Step 3: Install & Run the React Web App
```bash
cd web-app
cp .env.example .env
npm install
npm run dev
```
The development server runs at `http://localhost:5173` and automatically proxies `/api/*` → `http://localhost/fall_backend/*`.

### Useful Scripts (`web-app/package.json`)
| Command | Purpose |
| :--- | :--- |
| `npm run dev` | Starts Vite development server with API & CCTV proxy. |
| `npm run lint` | Runs `oxlint` static code checks across `src/`. |
| `npm run build` | Runs TypeScript project build (`tsc -b`) and Vite production bundle (`dist/`). |
| `npm run preview` | Serves the compiled `dist/` directory locally for bundle inspection. |

---

## 10. Environment Variable Configuration

Create `web-app/.env` from `web-app/.env.example`:

```env
VITE_APP_NAME=Safe Fall
VITE_API_BASE_URL=/api
VITE_BACKEND_TARGET=http://localhost/fall_backend
VITE_CCTV_SERVICE_TARGET=http://127.0.0.1:8080
```

| Variable | Default | Description |
| :--- | :--- | :--- |
| `VITE_APP_NAME` | `Safe Fall` | Application title/brand label exposed via `ENV.APP_NAME`. |
| `VITE_API_BASE_URL` | `/api` | Base URL used by Axios (`apiClient.ts`) and media URL rewrites (`mediaUrl.ts`). Set to `/api` when using Vite dev proxy or a production reverse proxy, or full backend origin (e.g. `https://example.com/fall_backend`) if hosted cross-origin with CORS. |
| `VITE_BACKEND_TARGET` | `http://localhost/fall_backend` | Vite dev server proxy target for `/api` (build/dev-time proxy only; not required by browser runtime). |
| `VITE_CCTV_SERVICE_TARGET` | `http://127.0.0.1:8080` | Vite dev server proxy target for `/cctv-service`. |

> **Security Note:** Database credentials (`config/config.php`) and optional SMS/FCM credentials (`config/sos_providers.php`: `TWILIO_*`, `FAST2SMS_API_KEY`, `FCM_*`) live strictly on the PHP backend—never place API keys or DB secrets into `VITE_*` variables.

---

## 11. Production Deployment Instructions

1. **Build the Optimized Static Bundle:**
   ```bash
   cd web-app
   npm ci
   npm run lint
   npm run build
   ```
   Output is emitted to `web-app/dist/` (`index.html` + CSS + lazy-loaded route chunks under `dist/assets/`).

2. **Web Server Hosting & Reverse Proxy (Recommended Same-Origin Setup):**
   Configure Nginx or Apache to serve `web-app/dist/` at `/` with **SPA history fallback** (`try_files $uri /index.html;`) and proxy `/api/` to Apache PHP (`fall_backend/`):
   ```nginx
   server {
       listen 443 ssl;
       server_name safefall.example.com;

       root /var/www/safe-fall-web/dist;
       index index.html;

       # SPA client-side routing fallback
       location / {
           try_files $uri $uri/ /index.html;
       }

       # Proxy PHP REST backend (no trailing /api prefix forwarded)
       location /api/ {
           proxy_pass http://127.0.0.1/fall_backend/;
           proxy_set_header Host $host;
           proxy_set_header X-Real-IP $remote_addr;
           proxy_buffering off; # Required for MJPEG /cctv/stream.php
       }
   }
   ```
   - **HTTPS Requirement:** Enable HTTPS in production so `navigator.geolocation` (`/safe-zone`, `/live-location`, `/emergency-alert`) and `navigator.mediaDevices.getUserMedia` (`/monitoring` Webcam mode) are permitted by browsers.
   - **Proxy Buffering:** Keep proxy buffering disabled on `/api/cctv/stream.php` so long-lived `multipart/x-mixed-replace` MJPEG streams flush frames in real time.

---

## 12. Testing and Verification Report

> Every result below reflects checks actually executed after all application fixes in `web-app/src/` and documentation creation in `web-app/`.

### A. Static Code Quality, TypeScript & Production Build
- **`npm run lint` (`oxlint`):** **Passed** — `0` warnings, `0` errors across `108` source files.
- **`npm run build` (`tsc -b && vite build`):** **Passed** — `2,366` modules transformed in `1.00s`; emitted clean split chunks (`dist/index.html` `0.60 kB`, main CSS `49.19 kB` / `9.35 kB` gzip, core JS `405.21 kB` / `127.97 kB` gzip, plus lazy per-route chunks from `1.80 kB` to `25.23 kB`).

### B. Automated Live Route & End-to-End Backend API Integration (`37/37` Passed)
Verified via live HTTP calls through the Vite dev server (`http://localhost:5173`) proxying `/api/*` to XAMPP Apache + MySQL (`fall`), using an isolated QA user and cleaning up created records via delete endpoints:
- **SPA Route Serving:** All `37` application routes returned `HTTP 200` with the Vite root shell (`<div id="root">`).
- **Authentication:** `signup.php` (`HTTP 200`), valid `login.php` (`HTTP 200`, `role=PATIENT`), invalid-password rejection (`success=false`, `"Invalid Password"`), `forgotpassword.php` (`HTTP 200`), and post-reset `login.php` passed.
- **Profile & Health Metrics:** `profile_add.php`, `profile_fetch.php`, and `profile_edit.php` passed (`HTTP 200`).
- **Dashboard & Devices:** `dashboard_update.php`, `dashboard_fetch.php` (`heart_rate=76` persisted), and `register_token.php` passed.
- **Contacts & SOS History:** Full contacts lifecycle (`contacts_add.php` → `contacts_fetch.php` → `contacts_update.php` → `contacts_delete.php`) and `sos_history.php` passed.
- **Fall Incidents:** Full lifecycle (`add` → `fall_history.php` → `acknowledge` → `resolve` → `delete` via `fall_action.php`) passed.
- **Medications & History:** Full CRUD + dose logging (`add` → `medication_list.php` → `edit` → `set_dose_status` → `medication_history.php` → `delete`) passed.
- **Notifications:** Full lifecycle (`add` → `notifications_list.php` → `mark_read` → `delete`) passed.
- **CCTV CRUD & AI Service Check:** `cameras_add.php` → `cameras_list.php` (confirmed password masking `rtsp_url_masked: rtsp://***:***@192.168.1.240:554/stream1`) → `cameras_update.php` → `cameras_delete.php` passed; `service_status.php` accurately reported `HTTP 503` (`service_online: false`) while the optional Python daemon on port `8080` was offline.

### C. What Was Not Verified Live Here
- **Interactive Headless Browser DOM/Visual Automation:** Chrome DevTools MCP is not installed in this environment, so live click/viewport DOM rendering inside a real Chromium browser was not executed automatically.
- **Live Port-8080 MJPEG/HLS Stream Playback & RTSP Hardware Probe:** Not executed because the external Python `cctv_service` process and a physical RTSP camera were offline during verification.
- **SMS / FCM Outbound Gateway Delivery (`send_sos.php`) & Multipart File Upload (`upload_evidence.php`):** Not triggered during automated E2E verification (`sos_providers.php` SMS gateways are optional unconfigured credentials; backend falls back to `NOT_CONFIGURED` database logging).

---

## 13. Known Limitations

1. **Email-Scoped Backend Session Model (Existing PHP Backend Constraint):** The existing `fall_backend` API authenticates on `/auth/login.php` without issuing JWTs or `HttpOnly` session cookies and scopes subsequent API endpoints by `email` (matching the Android app). The React app enforces a client-side `24`-hour session TTL (`safe_fall_session_v1`) but relies on the unmodified PHP backend contract.
2. **Offline AI Daemon Dependency for RTSP Video:** Web browsers cannot natively decode raw `rtsp://` streams; viewing live IP cameras on `/monitoring` requires running `cctv_service/main.py` on port `8080` so `/api/cctv/stream.php` can proxy MJPEG/snapshot frames.
3. **Browser Geolocation & Safe Zone Background Scope:** Unlike Android's `SafeZoneMonitoringService` foreground service, browsers only read Geolocation while a tab is active and permission is granted. Safe Zone boundary configs, Care Notes, and Safety Checklist items persist per account in `localStorage` because no backend tables exist for them.
4. **No Background OS Medication Alarms or BLE Wearable Pairing:** Web browsers cannot schedule wake-up `AlarmManager` alarms when closed or pair native BLE wearables directly via `BluetoothAdapter`.
5. **External SMS/FCM Dispatch Requires Server Secrets:** Triggering SOS writes real records to `sos_alerts`, `sos_alert_deliveries`, and `notifications`, while external SMS/push delivery requires setting `TWILIO_*`, `FAST2SMS_API_KEY`, or `FCM_*` in `fall_backend/config/sos_secrets.php` or Apache environment variables.
