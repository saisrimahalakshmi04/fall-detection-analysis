# DEFENSIVE SECURITY ASSESSMENT REPORT — Safe Fall

Generated: 2026-12-16T04:29:26.717Z

## Summary
- Total defensive checks executed: 27
- Confirmed findings: 7
- Potential findings: 2

## Confirmed Findings
### FIND-SEC-001 (High) — Backend Database Config
- **File**: `fall_backend/config/config.php`
- **Description**: Database connection uses default XAMPP root account with empty password.
- **Evidence**: `Lines 7-8: $user = "root"; $password = "";`
- **Impact**: Excessive DB privileges if backend host is exposed beyond localhost.
- **Remediation**: Create a least-privilege MySQL user restricted to fall schema and load credentials via environment variables.
- **Status**: OPEN

### FIND-SEC-002 (Medium) — CCTV AI Service
- **File**: `cctv_service/config.py`
- **Description**: SERVICE_SECRET_KEY defaults to predictable literal "fall_cctv_ai_service_key" if env var is unset.
- **Evidence**: `Line 15: SERVICE_SECRET_KEY = os.getenv("SERVICE_SECRET_KEY", "fall_cctv_ai_service_key")`
- **Impact**: Allows forged X-Service-Key header if port 8080/backend is reachable on LAN.
- **Remediation**: Require SERVICE_SECRET_KEY from environment/secret store with no hardcoded default.
- **Status**: OPEN

### FIND-SEC-004 (High) — Password Reset
- **File**: `fall_backend/auth/forgotpassword.php`
- **Description**: Password reset endpoint updates password directly by email without OTP, email token, or session proof.
- **Evidence**: `forgotpassword.php lines 8-35 accept email + new password directly.`
- **Impact**: Any caller knowing a user email could reset that account password.
- **Remediation**: Require a short-lived signed OTP or email reset token before updating password.
- **Status**: OPEN

### FIND-SEC-005 (High) — Authorization Middleware
- **File**: `sos/contacts_add.php, sos/contacts_update.php, sos/contacts_delete.php, profile/profile_add.php`
- **Description**: Client-supplied email endpoints lack bearer/JWT token authentication and some endpoints omit require_patient_access().
- **Evidence**: `Missing require_patient_access in: sos/contacts_add.php, sos/contacts_update.php, sos/contacts_delete.php, profile/profile_add.php; no JWT/session cookie validation in auth_helper.php.`
- **Impact**: Requests rely on client-provided email/actor_email rather than server-verified session token.
- **Remediation**: Issue signed HMAC/JWT or PHP session tokens on login and verify on every protected endpoint.
- **Status**: OPEN

### FIND-SEC-006 (Medium) — CORS Policy
- **File**: `fall_backend/config/db_helper.php`
- **Description**: Backend sets wildcard Access-Control-Allow-Origin: * on all API responses.
- **Evidence**: `Line 21: header("Access-Control-Allow-Origin: *");`
- **Impact**: Permits any third-party browser origin to read API responses.
- **Remediation**: Restrict Access-Control-Allow-Origin to explicit trusted web origins.
- **Status**: OPEN

### FIND-SEC-007 (Low) — HTTP Security Headers
- **File**: `fall_backend/config/db_helper.php`
- **Description**: Missing defensive HTTP headers: x-content-type-options, x-frame-options, content-security-policy.
- **Evidence**: `Observed response headers lacked: x-content-type-options, x-frame-options, content-security-policy`
- **Impact**: Reduced browser defense-in-depth against MIME sniffing or clickjacking.
- **Remediation**: Emit X-Content-Type-Options: nosniff, X-Frame-Options: DENY, and CSP headers.
- **Status**: OPEN

### FIND-SEC-008 (Medium) — Webroot Hygiene
- **File**: `fall (1).sql, test_results.xml`
- **Description**: Database dump / test files present inside webroot: fall (1).sql, test_results.xml.
- **Evidence**: `Files in C:\xampp1\htdocs\fall_backend: fall (1).sql, test_results.xml`
- **Impact**: If Apache serves static files directly, schema/test data may be downloadable.
- **Remediation**: Move .sql backups and test XML outside htdocs or block access via .htaccess.
- **Status**: OPEN

## Potential Findings
### FIND-SEC-003 (Low) — Auth Login
- **File**: `fall_backend/auth/login.php`
- **Description**: login.php retains hash_equals($storedPass, $password) fallback alongside password_verify().
- **Evidence**: `Line 24: password_verify($password, $storedPass) || hash_equals($storedPass, $password)`
- **Impact**: If any legacy plaintext password rows exist, they authenticate without hashing.
- **Remediation**: Migrate legacy rows to bcrypt and remove plaintext fallback.
- **Status**: OPEN

### FIND-SEC-009 (Low) — Android Manifest
- **File**: `app/src/main/AndroidManifest.xml`
- **Description**: android:allowBackup="true" enabled; cleartextTrafficPermitted present for local LAN development.
- **Evidence**: `AndroidManifest.xml line 39: android:allowBackup="true"`
- **Impact**: Backup extraction possible on debug/adb-unlocked devices; cleartext HTTP intended for local XAMPP only.
- **Remediation**: Set android:allowBackup="false" and restrict cleartext traffic to debug build variant.
- **Status**: OPEN
