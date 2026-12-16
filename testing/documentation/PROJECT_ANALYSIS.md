# PROJECT ANALYSIS — Safe Fall Monitoring Platform

## 1. Executive Summary
**Safe Fall** is a multi-platform real-time fall detection, eldercare safety monitoring, and caregiver coordination system. It connects:
- **Android Application** (`app/`, Kotlin + Jetpack Compose, package `com.example.simats`)
- **Web Application** (`web-app/`, React 19 + TypeScript + Vite 8 + Tailwind CSS v4)
- **Backend API** (`C:\xampp1\htdocs\fall_backend\`, PHP 8.1 + MySQLi)
- **Database** (MySQL `fall` schema with 25 tables; isolated test clone `fall_test`)
- **CCTV AI Monitoring Service** (`cctv_service/`, Python 3.11 + OpenCV + Ultralytics YOLOv8 Pose + Temporal Fall Tracker + HTTP MJPEG/HLS Streaming Server on port `8080`)

## 2. Identified Workspace Folders & Configurations
| Component | Location | Primary Tech | Entry Point / Build |
|---|---|---|---|
| Android App | `app/` | Kotlin, Jetpack Compose, Material 3, Media3, ML Kit Pose/Barcode, Osmdroid, OkHttp, DataStore, Firebase Messaging | `com.example.simats.MainActivity`, Gradle (`compileSdk 37`, `minSdk 24`, `targetSdk 37`, Java 11) |
| Web App | `web-app/` | React 19.3.1, Vite 8.4.0, TypeScript 7, Tailwind CSS 4.3.5, React Router DOM 7.18.7, Axios 1.22.0, Lucide React | `web-app/src/main.tsx`, `npm run build` / `npm run dev` (port `5173`) |
| Backend API | `C:\xampp1\htdocs\fall_backend\` | PHP 8.1.6, MySQLi (`utf8mb4`), JSON REST endpoints | `index.php`, served via XAMPP Apache (`:80`) or isolated `php -S 127.0.0.1:8090` |
| Database | MySQL (`127.0.0.1:3306`) | InnoDB MySQL/MariaDB (`utf8mb4`) | Production schema: `fall`; Isolated test schema: `fall_test` (25 tables) |
| CCTV AI Service | `cctv_service/` | Python 3.11, OpenCV, `yolov8n-pose.pt`, `TemporalTracker`, `ThreadingHTTPServer` | `cctv_service/main.py` (`0.0.0.0:8080`) |
| Git Repository | Root `.git/` | Remote `origin`: `https://github.com/saisrimahalakshmi04/fall-detection-analysis.git` (branch `main`) | No pre-existing `.github/workflows` |

## 3. User Roles & Authentication Mechanisms
- **Roles**: `PATIENT` and `CAREGIVER` (normalized in `auth_helper.php`).
- **Authentication**:
  - `POST /auth/signup.php`: Password hashed via `password_hash($passwordRaw, PASSWORD_DEFAULT)` (`bcrypt`). Generates patient code `SF-<1000 + id>`. Caregivers may optionally link a patient at signup.
  - `POST /auth/login.php`: Accepts email, phone, or `SF-*` code + password + optional `expected_role` enforcement (`403` on role mismatch). Supports `password_verify` (with legacy plaintext `hash_equals` fallback). Returns user object plus `linked_patients` / `linked_caregivers`.
  - `POST /auth/forgotpassword.php`: Resets password by email directly (flagged in Security Assessment for missing OTP/token verification).
  - **Session Persistence**: Client-side (`localStorage` in web `AuthContext.tsx`, `SessionManager` DataStore/SharedPreferences in Android). Backend uses `email` + optional `actor_email` with `require_patient_access()` for caregiver-patient authorization checks (`403` for unlinked caregiver or cross-patient access).

## 4. AI, Pose Estimation & Risk Features
- **Real-Time CCTV AI (`cctv_service/`)**: `PoseDetector` runs `yolov8n-pose.pt` (17 COCO keypoints), classifying posture (`Person standing`, `Person sitting`, `Person kneeling`, `Person falling`, `Safe fall`), hand gestures, and feeding `TemporalTracker` across a 25-frame window (`FALL_DESCENT_VELOCITY_THRESHOLD = 0.035`, `HORIZONTAL_ASPECT_RATIO_THRESHOLD = 1.08`, `BODY_INCLINATION_ANGLE_THRESHOLD = 50.0`). Confirmed falls save pre/post-roll MP4 + JPEG evidence and POST to `/fall/upload_evidence.php` and `/fall/fall_action.php`.
- **On-Device Android AI**: Google ML Kit Pose Detection (`com.google.mlkit:pose-detection:18.0.0-beta5`), Object Detection, and Barcode/QR Scanning for Medical QR.
- **Web AI Telemetry & Risk**: `AiAnalysisPage.tsx` queries `/cctv/service_status.php` + `/fall/fall_history.php`; `RiskPredictionPage.tsx` derives deterministic readiness signals from live MySQL datasets. (No external LLM/RAG endpoints exist in this codebase.)

## 5. Cross-Platform Data Flow
`Android / Web Client` -> HTTP JSON (`BackendConfig.kt` / `apiClient.ts`) -> `PHP REST API` (`get_request_data()` + `require_patient_access()`) -> `MySQL (fall / fall_test)` <-> `cctv_service` (polls `cameras_list.php`, posts heartbeats to `update_status.php`, uploads evidence & fall incidents, serves MJPEG/snapshots on `:8080`).
