# ARCHITECTURE ANALYSIS — Safe Fall System

## 1. High-Level System Architecture
```text
+-----------------------+       +-------------------------+
|  Android Mobile App   |       |   React Web Portal      |
|  Kotlin + Compose     |       |   Vite + React 19 + TS  |
|  (com.example.simats) |       |   (web-app/:5173/5174)  |
+-----------+-----------+       +------------+------------+
            |                                |
            | HTTP/JSON (OkHttp)             | HTTP/JSON (Axios + Vite /api proxy)
            +---------------+----------------+
                            |
                            v
              +-------------+-------------+
              |   PHP 8.1 REST Backend    |
              |   (fall_backend / :8090)  |
              +-------------+-------------+
                            |
             +--------------+--------------+
             |                             |
             v                             v
+------------+------------+   +------------+------------+
|  MySQL Database         |   |  Python CCTV AI Daemon  |
|  (fall / fall_test)     |   |  YOLOv8-Pose + MJPEG    |
|  25 InnoDB Tables       |   |  (:8080 /status /mjpeg) |
+-------------------------+   +-------------------------+
```

## 2. Backend Layer (`fall_backend`)
- **Shared Bootstrap (`config/db_helper.php`)**: Output buffering, custom JSON error/exception/shutdown handlers, CORS headers, `get_request_data()` merging `$_GET`, `$_POST`, and JSON body, `json_response()`, `is_valid_email()`.
- **Authorization & Notification Helper (`config/auth_helper.php`)**: Role normalization (`PATIENT`/`CAREGIVER`), `fetch_user_by_identifier()`, `require_patient_access()`, `insert_and_push_notification()`, `notify_linked_caregivers()`.
- **Provider Config (`config/sos_providers.php`)**: Optional Twilio/FCM HTTP dispatch helpers (gracefully logs `NOT_CONFIGURED` when external keys are absent).

## 3. Web Frontend Architecture (`web-app/src/`)
- **Routing (`routes/AppRoutes.tsx`)**: Lazy-loaded routes guarded by `PublicOnlyRoute` (`/splash`, `/onboarding`, `/login`, `/register`, `/forgot-password`) and `ProtectedRoute` (`/dashboard`, `/caregiver`, `/monitoring`, `/ai-analysis`, `/detection-result`, `/emergency-alert`, `/sos-confirmation`, `/fall-history`, `/safe-zone`, `/live-location`, `/medications`, `/reports`, `/analytics`, `/vitals`, `/health-summary`, `/risk-prediction`, `/safety-tips`, `/contacts`, `/notifications`, `/devices`, `/profile`, `/profile/edit`, `/settings`, `/help`).
- **State (`store/AuthContext.tsx`, `ToastContext.tsx`)**: LocalStorage-backed user session (`safefall_auth_user`) and toast notifications.
- **Service Layer (`services/`)**: `apiClient.ts` (Axios with `/api` base URL and `ngrok-skip-browser-warning` header), plus domain services for auth, dashboard, cctv, fall, medication, sos, profile, notifications.

## 4. Android Architecture (`app/src/main/java/com/example/simats/`)
- **Single-Activity Compose Navigation (`MainActivity.kt`)**: State-driven `AppScreen` enum (40+ screens) with ViewModels and Repositories (`data/repository/`).
- **Networking (`BackendConfig.kt`)**: Parallel probe discovery across `customBaseUrl`, `10.0.2.2` (emulator), `localhost`, `127.0.0.1`, `NGROK_URL`, and `LAN_HOST_URL`.
- **Background Services**: `SafeZoneMonitoringService` (foreground location service), `AppFirebaseMessagingService` (FCM), `MedicationReminderReceiver` (AlarmManager).

## 5. Isolated QA Testing Architecture (`testing/`)
- **Database Isolation**: Schema-only clone `fall_test` in MySQL; safety assertion in `testing/config/env.js` aborts if `TEST_DB_NAME` is `fall` or `API_BASE_URL` points to production/ngrok.
- **Backend Isolation**: Cloned PHP runtime in `testing/.isolated-backend/` served on `127.0.0.1:8090` with `config.php` pointing strictly to `fall_test`.
- **Web Isolation**: Vite dev server spawned on `127.0.0.1:5174` with `VITE_BACKEND_TARGET=http://127.0.0.1:8090`.
