# REQUIREMENTS TRACEABILITY MATRIX — Safe Fall

| Req ID | Business / Technical Requirement | Test Case ID Range | Platform(s) |
|---|---|---|---|
| REQ-AUTH-01 | User registration (Patient & Caregiver), password hashing, patient code generation | `WEB-009`..`WEB-014`, `AND-008`..`AND-014`, `API-001`..`API-008`, `AUTH-001`..`AUTH-006` | Web, Android, API, DB |
| REQ-AUTH-02 | Role-aware login (email, phone, `SF-*`), invalid credential rejection, session persistence | `WEB-005`..`WEB-008`, `AND-015`..`AND-020`, `AUTH-007`..`AUTH-014` | Web, Android, API |
| REQ-AUTH-03 | Password reset & Caregiver-Patient access scoping (`require_patient_access`) | `WEB-015`..`WEB-017`, `AUTH-015`..`AUTH-024`, `SEC-001`..`SEC-008` | Web, API, Security |
| REQ-DASH-01 | Patient & Caregiver dashboards, safety status banner, monitoring toggle, role views | `WEB-018`..`WEB-026`, `AND-021`..`AND-030`, `API-009`..`API-015`, `INT-001`..`INT-006` | Web, Android, API |
| REQ-CCTV-01 | Camera CRUD, dual-stream RTSP URL composition, status/heartbeat updates | `WEB-027`..`WEB-035`, `AND-031`..`AND-038`, `API-016`..`API-024`, `AI-001`..`AI-006` | Web, Android, API, AI |
| REQ-FALL-01 | Fall incident lifecycle (record, duplicate prevention, acknowledge, resolve, dismiss, delete) | `WEB-036`..`WEB-044`, `AND-039`..`AND-046`, `API-025`..`API-035`, `INT-007`..`INT-014` | Web, Android, API, DB |
| REQ-SOS-01 | Emergency contacts CRUD, primary flag exclusivity, SOS alert & delivery logging | `WEB-045`..`WEB-052`, `AND-047`..`AND-054`, `API-036`..`API-044`, `INT-015`..`INT-020` | Web, Android, API, DB |
| REQ-MED-01 | Medication schedule CRUD, daily dose tracking (TAKEN/MISSED), reminder prefs | `WEB-053`..`WEB-062`, `AND-055`..`AND-062`, `API-045`..`API-054`, `INT-021`..`INT-025` | Web, Android, API, DB |
| REQ-HLTH-01 | Health vitals readings, medical records (conditions, treatments, appointments), Medical QR | `WEB-063`..`WEB-070`, `AND-063`..`AND-072`, `API-055`..`API-066`, `INT-026`..`INT-029` | Web, Android, API, DB |
| REQ-LOC-01 | GPS location sync, sharing state, Safe Zone geofence config & enter/exit events | `WEB-071`..`WEB-076`, `AND-073`..`AND-078`, `API-067`..`API-072`, `INT-030`..`INT-032` | Web, Android, API |
| REQ-VAL-01 | Client & server input validation, boundary limits, Unicode/Tamil text, duplicate handling | `VAL-001`..`VAL-032` | Web, API |
| REQ-NFR-01 | Defensive security, bounded performance, responsive/accessibility (`axe-core`), recovery, AI | `SEC-001`..`SEC-027`, `PERF-001`..`PERF-016`, `ACC-001`..`ACC-018`, `REL-001`..`REL-012`, `AI-001`..`AI-014` | All |
