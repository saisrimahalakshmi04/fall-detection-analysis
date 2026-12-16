# DATABASE INVENTORY — Safe Fall MySQL Schema (`fall` / `fall_test`)

Schema cloned cleanly from `fall` into isolated test database `fall_test` (25 InnoDB tables, `utf8mb4`).

| # | Table Name | Primary Key | Unique / Key Constraints | Primary Purpose |
|---|---|---|---|---|
| 1 | `users` | `id` | `UNIQUE(email)`, `UNIQUE(patient_code)` | Patient & Caregiver accounts, demographics, role, medical summary, QR consent |
| 2 | `users1` | `id` | `UNIQUE(email)` | Legacy backup/auxiliary user table |
| 3 | `user_devices` | `id` | `UNIQUE(user_email, device_id)` | Registered Web/Android devices & FCM tokens |
| 4 | `patient_caregiver_links` | `id` | `UNIQUE(patient_email, caregiver_email)` | Active Caregiver <-> Patient authorization mapping |
| 5 | `dashboard_vitals` | `id` | `UNIQUE(user_email)` | Current safety status headline, monitoring flag, latest vitals snapshot |
| 6 | `health_readings` | `id` | `idx_hr_patient_time`, `idx_hr_client_id` | Time-series HR, SpO2, BP systolic/diastolic, temperature readings |
| 7 | `cctv_cameras` | `id` | `idx_cctv_user` | Registered RTSP cameras, credentials, connection status, FPS, resolution |
| 8 | `fall_records` | `id` | `idx_incident_id` | Detected fall incidents, evidence photo/video URLs, ack/resolve audit fields |
| 9 | `emergency_contacts` | `id` | `idx_ec_user_email` | Patient emergency contacts, primary flag, location sharing toggle |
| 10 | `sos_alerts` | `id` | `idx_sos_user_created` | Triggered SOS events, GPS coordinates, delivery summary |
| 11 | `sos_alert_deliveries` | `id` | `idx_sad_alert_id` | Per-contact SOS delivery status records |
| 12 | `medications` | `id` | `PRIMARY(id)` | Active medication prescriptions, dosage, schedule, reminder flag |
| 13 | `medication_schedules` | `id` | `UNIQUE(medication_id)` | Normalized schedule frequency and selected days |
| 14 | `medication_dose_history` | `id` | `UNIQUE(user_email, medication_id, dose_date)` | Daily TAKEN / MISSED / PENDING dose logs |
| 15 | `medication_reminder_prefs` | `user_email` | `PRIMARY(user_email)` | Global medication reminder & sound toggles |
| 16 | `notifications` | `id` | `PRIMARY(id)` | In-app alerts (FALL, SOS, SAFE_ZONE, MEDICATION_SCHEDULE, CARE_LINK) |
| 17 | `patient_locations` | `id` | `idx_pl_email_time` | Historical GPS coordinate trail & reverse-geocoded address components |
| 18 | `patient_location_state` | `patient_email` | `PRIMARY(patient_email)` | Live location sharing toggle & last heartbeat epoch |
| 19 | `safe_zones` | `id` | `UNIQUE(patient_email)` | Geofence center coordinates, radius (meters), enabled flag |
| 20 | `safe_zone_events` | `id` | `idx_sze_email_time` | Safe Zone ENTER / EXIT geofence crossing logs |
| 21 | `patient_medical_conditions` | `id` | `idx_pmc_email` | Chronic illnesses, severity, critical flag |
| 22 | `patient_regular_treatments` | `id` | `idx_prt_email` | Ongoing clinical treatments & hospital/doctor info |
| 23 | `patient_appointments` | `id` | `idx_pa_email` | Upcoming/past medical appointments |
| 24 | `medical_qr_tokens` | `id` | `UNIQUE(token_hash)` | SHA-256 hashed Medical QR tokens, revocation, 30-day expiry |
| 25 | `medical_access_logs` | `id` | `idx_mal_patient`, `idx_mal_caregiver` | Audit log of granted/denied Caregiver Medical QR scans |

## Key Logical Relationships
- `users.email` links across `dashboard_vitals`, `cctv_cameras`, `fall_records`, `medications`, `emergency_contacts`, `notifications`, `patient_locations`, `safe_zones`, and `medical_qr_tokens`.
- `patient_caregiver_links` (`patient_email`, `caregiver_email`, `status='ACTIVE'`) governs `require_patient_access()` and `scan_medical_qr.php` authorization.
- `sos_alert_deliveries.sos_alert_id` references `sos_alerts.id`; `medication_dose_history.medication_id` and `medication_schedules.medication_id` reference `medications.id` (enforced at application level; InnoDB FK audit tested in Phase 8).
