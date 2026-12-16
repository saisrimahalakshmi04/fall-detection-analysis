# API INVENTORY — Safe Fall Backend (`fall_backend`)

All endpoints accept JSON, `application/x-www-form-urlencoded`, or query parameters via `get_request_data()` and emit `{ success: boolean, message: string, ... }`.

| Endpoint | Method(s) | Auth Check (`require_patient_access`) | Required Params | Optional Params | Expected Status Codes | Feature |
|---|---|---|---|---|---|---|
| `/index.php` | GET | None | — | — | 200, 503 | Service & DB health |
| `/auth/signup.php` | POST | None | `fullname`, `email`, `password` | `phone`, `role`, `patient_identifier`, `relationship` | 200, 400, 404, 409, 500 | Registration |
| `/auth/login.php` | POST | Role check (`expected_role`) | `identifier` or `email` or `phone`, `password` | `expected_role` | 200, 400, 401, 403, 404 | Authentication |
| `/auth/forgotpassword.php` | POST | None | `email`, `password` | — | 200, 400, 404, 500 | Password reset |
| `/auth/update_fcm_token.php` | POST | None | `email` | `fcm_token`/`token`, `device_id`, `device_name`, `device_type` | 200, 400 | Push token update |
| `/device/register_token.php` | POST | None | `email`, `device_id` | `device_name`, `device_type`, `fcm_token` | 200, 400 | Device registration |
| `/care/link_patient.php` | GET/POST | Role `CAREGIVER` for `link` | `email`, `action` (`list`/`link`/`unlink`) | `patient_identifier`, `patient_email`, `patient_code`, `relationship` | 200, 400, 403, 404 | Caregiver-Patient link |
| `/profile/profile_add.php` | POST | None | `email` | `age`, `gender`, `height`, `weight` | 200, 400, 404 | Initial profile setup |
| `/profile/profile_fetch.php` | GET/POST | Yes | `email` | `actor_email` | 200, 400, 403, 404 | Fetch user profile |
| `/profile/profile_edit.php` | POST | Yes | `email` | `actor_email`, `fullname`, `phone`, `dob`, `age`, `gender`, `home_address`, `profile_photo`, `medical_qr_consent` | 200, 400, 403, 500 | Edit user profile |
| `/dashboard/dashboard_fetch.php` | GET/POST | Yes | `email` | `actor_email` | 200, 400, 403 | Dashboard summary |
| `/dashboard/dashboard_update.php` | POST | Yes | `email` | `actor_email`, `safety_status`, `safety_headline`, `safety_subtext`, `monitoring_active`, `connected_device`, `heart_rate`, `blood_oxygen`, `bp_systolic`, `bp_diastolic`, `temperature` | 200, 400, 403 | Update dashboard |
| `/vitals/readings.php` | GET/POST | Yes | `email` | `actor_email`, `action` (`list`/`add`/`delete`), `heart_rate`, `spo2`, `bp_systolic`, `bp_diastolic`, `temperature`, `client_reading_id`, `id` | 200, 400, 403 | Vitals readings CRUD |
| `/cctv/cameras_list.php` | GET/POST | Yes (bypassed if `for_service` + service key) | `email` (unless service) | `actor_email`, `for_service` | 200, 400, 403 | List cameras |
| `/cctv/cameras_add.php` | POST | Yes | `email`, `camera_name` | `actor_email`, `room_name`, `rtsp_url`, `ip_address`, `port`, `username`, `password`, `stream_path` | 200, 400, 403, 500 | Add CCTV camera |
| `/cctv/cameras_update.php` | POST | Yes | `id`, `email`, `camera_name` | `actor_email`, `room_name`, `ip_address`, `port`, `rtsp_url`, `is_active`, `hls_stream_url` | 200, 400, 403, 404 | Update CCTV camera |
| `/cctv/cameras_delete.php` | POST | Yes | `id`, `email` | `actor_email` | 200, 400, 403 | Delete CCTV camera |
| `/cctv/test_connection.php` | POST | Yes (unless `check_service`) | `email`, `ip_address` or `rtsp_url` or `camera_id` | `action`, `check_service`, `actor_email` | 200, 400, 403, 404 | Test camera/service |
| `/cctv/update_status.php` | POST | Yes (if `email` given) | `id`/`camera_id` | `email`, `connection_status`, `last_error`, `hls_stream_url`, `fps`, `resolution` | 200, 400, 403 | Camera heartbeat |
| `/cctv/service_status.php` | GET | None | — | — | 200, 503 | Python AI daemon status |
| `/cctv/stream.php` | GET | None | — | `cam`, `camera_id`, `type` (`mjpeg`/`snapshot`), `file` | 200, 400, 404, 503 | Live stream proxy |
| `/fall/fall_action.php` | POST | Yes | `email`, `action` | `actor_email`, `incident_id`, `id`, `location`, `status`, `details`, `source_type` | 200, 400, 403, 500 | Fall incident lifecycle |
| `/fall/fall_history.php` | GET/POST | Yes | `email` | `actor_email`, `start_date`, `end_date` | 200, 400, 403 | Fall history |
| `/fall/upload_evidence.php` | POST | None | `email`, `incident_id`, `file` | `media_type` (`photo`/`video`) | 200, 400, 500 | Upload incident media |
| `/sos/contacts_fetch.php` | GET/POST | Yes | `email` | `actor_email` | 200, 400, 403 | List contacts |
| `/sos/contacts_add.php` | POST | None | `email`, `contact_name`, `phone_number` | `country_code`, `relationship`, `is_primary`, `share_location` | 200, 400, 500 | Add emergency contact |
| `/sos/contacts_update.php` | POST | None | `id`, `email`, `contact_name`, `phone_number` | `country_code`, `relationship`, `is_primary`, `share_location` | 200, 400, 500 | Update contact |
| `/sos/contacts_delete.php` | POST | None | `id`, `email` | — | 200, 400, 500 | Delete contact |
| `/sos/send_sos.php` | POST | Yes | `email` | `actor_email`, `user_name`, `message`, `latitude`, `longitude`, `location_text` | 200, 400, 403 | Trigger SOS alert |
| `/sos/sos_history.php` | GET/POST | Yes | `email` | `actor_email` | 200, 400, 403 | SOS history |
| `/location/location_sync.php` | GET/POST | Yes | `email` | `actor_email`, `action`, `latitude`, `longitude`, `is_sharing_enabled`, `limit` | 200, 400, 403 | GPS location sync |
| `/location/safe_zone_sync.php` | GET/POST | Yes | `email` | `actor_email`, `action`, `latitude`, `longitude`, `radius_meters`, `event_type` | 200, 400, 403 | Safe zone geofence |
| `/medication/medication_list.php` | GET/POST | Yes | `email` | `actor_email` | 200, 400, 403 | List medications |
| `/medication/medication_save.php` | POST | Yes | `email`, `action` | `actor_email`, `id`, `name`, `dosage`, `status`, `dose_date` | 200, 400, 403, 500 | Medication & dose CRUD |
| `/medication/medication_history.php` | GET/POST | Yes | `email` | `actor_email`, `start_date`, `end_date`, `status` | 200, 400, 403 | Dose history |
| `/notifications/notifications_list.php` | GET/POST | Yes | `email` | `actor_email` | 200, 400, 403 | List notifications |
| `/notifications/notifications_action.php` | POST | Yes | `email`, `action` | `actor_email`, `id`, `title`, `description`, `priority` | 200, 400, 403 | Mark read / delete / clear |
| `/medical/patient_medical_records.php` | GET/POST | Yes | `email`, `action` | `actor_email`, `disease_name`, `treatment_type`, `appointment_date`, `blood_group` | 200, 400, 403 | Medical records CRUD |
| `/medical/medical_qr_token.php` | GET/POST | Patient-only | `email`, `action` | `actor_email`, `consent_enabled` | 200, 400, 403, 404 | Medical QR token lifecycle |
| `/medical/scan_medical_qr.php` | POST | Caregiver-only + Active Link | `caregiver_email`, `qr_payload`/`qr_token` | `actor_email` | 200, 400, 401, 403, 404, 410 | Scan Medical QR |
