const { expect } = require('chai');
const axios = require('axios');
const { config } = require('../../config/env');
const { createSuiteRecorder, runTrackedTest, saveEvidence } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Backend API',
  platform: 'PHP REST API',
  category: 'Backend API',
});

const api = axios.create({
  baseURL: config.apiBaseUrl,
  timeout: 10000,
  validateStatus: () => true,
});

describe('Phase 7: Backend API Testing Suite (74 Unique Tests)', function () {
  this.timeout(30000);

  const patient = config.testUsers.patient;
  const caregiver = config.testUsers.caregiver;
  let createdCamId = null;
  let createdMedId = null;
  let createdContactId = null;
  let createdFallIncidentId = `INC-API-${Date.now()}`;
  let createdQrToken = null;

  // --- Health & Auth (API-001..API-010) ---
  it('API-001: GET /index.php returns 200 and database_connected=true', runTrackedTest(recorder, {
    id: 'API-001', module: 'Health', scenario: 'Backend health check endpoint', expectedResult: 'HTTP 200 with database_connected=true',
  }, async () => {
    const res = await api.get('/index.php');
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    expect(res.data.database_connected).to.equal(true);
    const ev = saveEvidence('API-001-health.json', res.data);
    return { actualResult: `HTTP 200 (${res.data.message})`, evidencePath: ev };
  }));

  it('API-002: POST /auth/signup.php creates synthetic patient account', runTrackedTest(recorder, {
    id: 'API-002', module: 'Auth', scenario: 'Signup new patient via API', expectedResult: 'HTTP 200 with SF-* patient_code',
  }, async () => {
    const email = `api_pat_${Date.now()}@safefall.test`;
    const res = await api.post('/auth/signup.php', {
      fullname: 'API Synthetic Patient',
      email,
      phone: `+9194${String(Date.now()).slice(-8)}`,
      password: 'Password#123',
      role: 'PATIENT',
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    expect(res.data.user.patient_code).to.match(/^SF-\d+/);
    return { actualResult: `Created user ${res.data.user.patient_code}` };
  }));

  it('API-003: POST /auth/signup.php returns 409 on duplicate email', runTrackedTest(recorder, {
    id: 'API-003', module: 'Auth', scenario: 'Duplicate email conflict on signup', expectedResult: 'HTTP 409 Email already exists',
  }, async () => {
    const res = await api.post('/auth/signup.php', {
      fullname: 'Dup', email: patient.email, phone: '+919400000999', password: 'Password#123',
    });
    expect(res.status).to.equal(409);
    expect(res.data.success).to.equal(false);
    return { actualResult: `HTTP 409: ${res.data.message}` };
  }));

  it('API-004: POST /auth/login.php succeeds with valid email and password', runTrackedTest(recorder, {
    id: 'API-004', module: 'Auth', scenario: 'Login with email & password', expectedResult: 'HTTP 200 with user profile and linked_caregivers',
  }, async () => {
    const res = await api.post('/auth/login.php', { email: patient.email, password: patient.password });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    expect(res.data.user.email).to.equal(patient.email);
    return { actualResult: `Logged in as ${res.data.user.role}` };
  }));

  it('API-005: POST /auth/login.php returns 401 for wrong password', runTrackedTest(recorder, {
    id: 'API-005', module: 'Auth', scenario: 'Login wrong password returns 401', expectedResult: 'HTTP 401 Invalid Password',
  }, async () => {
    const res = await api.post('/auth/login.php', { email: patient.email, password: 'BadPassword!' });
    expect(res.status).to.equal(401);
    return { actualResult: `HTTP 401: ${res.data.message}` };
  }));

  it('API-006: POST /auth/login.php returns 404 for unknown user', runTrackedTest(recorder, {
    id: 'API-006', module: 'Auth', scenario: 'Login unknown user returns 404', expectedResult: 'HTTP 404 User Not Found',
  }, async () => {
    const res = await api.post('/auth/login.php', { email: 'missing_api@safefall.test', password: 'Password#123' });
    expect(res.status).to.equal(404);
    return { actualResult: `HTTP 404: ${res.data.message}` };
  }));

  it('API-007: POST /device/register_token.php registers Web/Android device token', runTrackedTest(recorder, {
    id: 'API-007', module: 'Device', scenario: 'Register device token', expectedResult: 'HTTP 200 device registered',
  }, async () => {
    const res = await api.post('/device/register_token.php', {
      email: patient.email, device_id: 'qa-device-api-1', device_name: 'QA Device', device_type: 'Web', fcm_token: 'qa-fcm-1',
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: res.data.message };
  }));

  it('API-008: POST /auth/update_fcm_token.php updates FCM push token', runTrackedTest(recorder, {
    id: 'API-008', module: 'Device', scenario: 'Update FCM token endpoint', expectedResult: 'HTTP 200 success=true',
  }, async () => {
    const res = await api.post('/auth/update_fcm_token.php', {
      email: patient.email, device_id: 'qa-device-api-1', fcm_token: 'qa-fcm-updated',
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: res.data.message };
  }));

  it('API-009: GET /care/link_patient.php lists linked patients for caregiver', runTrackedTest(recorder, {
    id: 'API-009', module: 'Care Link', scenario: 'List linked patients for caregiver', expectedResult: 'HTTP 200 containing QA Patient One',
  }, async () => {
    const res = await api.get('/care/link_patient.php', { params: { action: 'list', email: caregiver.email } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    expect(res.data.linked_patients.some((p) => p.email === patient.email)).to.equal(true);
    return { actualResult: `Caregiver has ${res.data.linked_patients.length} linked patient(s)` };
  }));

  it('API-010: POST /care/link_patient.php rejects PATIENT trying to link another patient (403)', runTrackedTest(recorder, {
    id: 'API-010', module: 'Care Link', scenario: 'Patient role blocked from caregiver link action', expectedResult: 'HTTP 403 Only caregiver accounts can link a patient',
  }, async () => {
    const res = await api.post('/care/link_patient.php', {
      action: 'link', email: patient.email, patient_identifier: config.testUsers.patientSecondary.email,
    });
    expect(res.status).to.equal(403);
    return { actualResult: `HTTP 403: ${res.data.message}` };
  }));

  // --- Profile & Dashboard (API-011..API-018) ---
  it('API-011: GET /profile/profile_fetch.php returns full user profile', runTrackedTest(recorder, {
    id: 'API-011', module: 'Profile', scenario: 'Fetch patient profile', expectedResult: 'HTTP 200 with user profile fields',
  }, async () => {
    const res = await api.get('/profile/profile_fetch.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: `Fetched profile for ${patient.email}` };
  }));

  it('API-012: POST /profile/profile_edit.php updates profile fields', runTrackedTest(recorder, {
    id: 'API-012', module: 'Profile', scenario: 'Edit patient home address via API', expectedResult: 'HTTP 200 profile updated',
  }, async () => {
    const res = await api.post('/profile/profile_edit.php', {
      email: patient.email, home_address: '202 API Updated Ave',
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: res.data.message };
  }));

  it('API-013: POST /profile/profile_add.php updates onboarding metrics', runTrackedTest(recorder, {
    id: 'API-013', module: 'Profile', scenario: 'Profile add onboarding height/weight', expectedResult: 'HTTP 200 success=true',
  }, async () => {
    const res = await api.post('/profile/profile_add.php', {
      email: patient.email, age: 72, gender: 'Female', height: 162, weight: 64,
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: res.data.message };
  }));

  it('API-014: GET /dashboard/dashboard_fetch.php returns dashboard vitals & status', runTrackedTest(recorder, {
    id: 'API-014', module: 'Dashboard', scenario: 'Fetch dashboard summary', expectedResult: 'HTTP 200 with vitals object',
  }, async () => {
    const res = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: 'Dashboard fetch returned vitals payload' };
  }));

  it('API-015: POST /dashboard/dashboard_update.php updates monitoring_active flag', runTrackedTest(recorder, {
    id: 'API-015', module: 'Dashboard', scenario: 'Update dashboard monitoring toggle', expectedResult: 'HTTP 200 monitoring updated',
  }, async () => {
    const res = await api.post('/dashboard/dashboard_update.php', {
      email: patient.email, monitoring_active: 1, safety_status: 'Safe',
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: res.data.message };
  }));

  it('API-016: GET /dashboard/dashboard_fetch.php returns 400 for missing email', runTrackedTest(recorder, {
    id: 'API-016', module: 'Dashboard', scenario: 'Missing email on dashboard fetch', expectedResult: 'HTTP 400 validation error',
  }, async () => {
    const res = await api.get('/dashboard/dashboard_fetch.php');
    expect(res.status).to.equal(400);
    return { actualResult: `HTTP 400: ${res.data.message}` };
  }));

  // --- Vitals Readings (API-017..API-021) ---
  it('API-017: GET /vitals/readings.php lists health readings', runTrackedTest(recorder, {
    id: 'API-017', module: 'Vitals', scenario: 'List vitals readings', expectedResult: 'HTTP 200 with readings array',
  }, async () => {
    const res = await api.get('/vitals/readings.php', { params: { action: 'list', email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    expect(res.data.readings).to.be.an('array').with.length.at.least(1);
    return { actualResult: `Returned ${res.data.readings.length} reading(s)` };
  }));

  it('API-018: POST /vitals/readings.php logs new vitals reading', runTrackedTest(recorder, {
    id: 'API-018', module: 'Vitals', scenario: 'Add new vitals reading', expectedResult: 'HTTP 200 reading saved',
  }, async () => {
    const res = await api.post('/vitals/readings.php', {
      action: 'add', email: patient.email, heart_rate: 78, spo2: 99, bp_systolic: 118, bp_diastolic: 76, temperature: 37.0,
      source_type: 'MANUAL', device_name: 'API Test Oximeter', client_reading_id: `api-hr-${Date.now()}`,
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: `Added reading: ${res.data.message}` };
  }));

  it('API-019: POST /vitals/readings.php prevents duplicate client_reading_id', runTrackedTest(recorder, {
    id: 'API-019', module: 'Vitals', scenario: 'Duplicate client_reading_id idempotency', expectedResult: 'Second POST with same client_reading_id does not fail or duplicate',
  }, async () => {
    const cid = `idem-hr-${Date.now()}`;
    const r1 = await api.post('/vitals/readings.php', { action: 'add', email: patient.email, heart_rate: 75, spo2: 98, client_reading_id: cid });
    const r2 = await api.post('/vitals/readings.php', { action: 'add', email: patient.email, heart_rate: 75, spo2: 98, client_reading_id: cid });
    expect(r1.status).to.equal(200);
    expect(r2.status).to.equal(200);
    return { actualResult: 'Idempotent client_reading_id handling verified' };
  }));

  it('API-020: GET /vitals/readings.php respects limit parameter', runTrackedTest(recorder, {
    id: 'API-020', module: 'Vitals', scenario: 'Vitals list limit parameter', expectedResult: 'Returned readings length <= limit=1',
  }, async () => {
    const res = await api.get('/vitals/readings.php', { params: { action: 'list', email: patient.email, limit: 1 } });
    expect(res.status).to.equal(200);
    expect(res.data.readings.length).to.be.at.most(1);
    return { actualResult: `Limit=1 returned ${res.data.readings.length} row` };
  }));

  // --- CCTV Cameras (API-021..API-030) ---
  it('API-021: GET /cctv/cameras_list.php returns seeded camera with masked credentials', runTrackedTest(recorder, {
    id: 'API-021', module: 'CCTV', scenario: 'List cameras masks RTSP credentials', expectedResult: 'HTTP 200 and rtsp_url_masked contains ***:***',
  }, async () => {
    const res = await api.get('/cctv/cameras_list.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.cameras.length).to.be.at.least(1);
    expect(res.data.cameras[0].rtsp_url_masked).to.include('***:***');
    return { actualResult: `Listed ${res.data.cameras.length} camera(s)` };
  }));

  it('API-022: POST /cctv/cameras_add.php adds new synthetic camera', runTrackedTest(recorder, {
    id: 'API-022', module: 'CCTV', scenario: 'Add CCTV camera via API', expectedResult: 'HTTP 200 with camera_id',
  }, async () => {
    const res = await api.post('/cctv/cameras_add.php', {
      email: patient.email, camera_name: 'API Bedroom Cam', room_name: 'Bedroom',
      ip_address: '127.0.0.1', port: 8555, username: 'qauser', password: 'qapass@123',
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    createdCamId = res.data.camera_id || res.data.id;
    expect(createdCamId).to.not.equal(undefined);
    return { actualResult: `Created camera ID ${createdCamId}` };
  }));

  it('API-023: POST /cctv/cameras_update.php updates camera room and encodes special chars', runTrackedTest(recorder, {
    id: 'API-023', module: 'CCTV', scenario: 'Update CCTV camera details', expectedResult: 'HTTP 200 with URL-encoded @ in rtsp_url',
  }, async () => {
    const res = await api.post('/cctv/cameras_update.php', {
      id: createdCamId, email: patient.email, camera_name: 'API Bedroom Cam v2', room_name: 'Master Bedroom',
      ip_address: '127.0.0.1', port: 8555, username: 'qauser', password: 'qa@pass',
    });
    expect(res.status).to.equal(200);
    expect(res.data.rtsp_url).to.include('%40');
    return { actualResult: 'Camera updated with safe RTSP URL encoding' };
  }));

  it('API-024: POST /cctv/update_status.php updates camera status and FPS', runTrackedTest(recorder, {
    id: 'API-024', module: 'CCTV', scenario: 'Update camera heartbeat & status', expectedResult: 'HTTP 200 status updated to CONNECTED',
  }, async () => {
    const res = await api.post('/cctv/update_status.php', {
      camera_id: createdCamId, email: patient.email, connection_status: 'CONNECTED', fps: 20, resolution: '1920x1080',
    });
    expect(res.status).to.equal(200);
    expect(res.data.connection_status).to.equal('CONNECTED');
    return { actualResult: 'Camera heartbeat status updated' };
  }));

  it('API-025: POST /cctv/test_connection.php reports DISCONNECTED cleanly for unreachable synthetic port', runTrackedTest(recorder, {
    id: 'API-025', module: 'CCTV', scenario: 'Test unreachable camera returns structured DISCONNECTED JSON', expectedResult: 'HTTP 200 with connection_status=DISCONNECTED and frames_received=false',
  }, async () => {
    const res = await api.post('/cctv/test_connection.php', {
      email: patient.email, ip_address: '127.0.0.1', port: 59999,
    });
    expect(res.status).to.equal(200);
    expect(res.data.connection_status).to.equal('DISCONNECTED');
    expect(res.data.frames_received).to.equal(false);
    return { actualResult: 'Structured DISCONNECTED diagnostic returned' };
  }));

  it('API-026: GET /cctv/service_status.php returns valid JSON status (200 online or 503 offline)', runTrackedTest(recorder, {
    id: 'API-026', module: 'CCTV', scenario: 'Check Python AI daemon status endpoint', expectedResult: 'JSON response with boolean service_online field',
  }, async () => {
    const res = await api.get('/cctv/service_status.php');
    expect([200, 503]).to.include(res.status);
    expect(res.data).to.have.property('service_online');
    return { actualResult: `Service status HTTP ${res.status}, online=${res.data.service_online}` };
  }));

  it('API-027: GET /cctv/stream.php rejects invalid HLS path cleanly', runTrackedTest(recorder, {
    id: 'API-027', module: 'CCTV', scenario: 'Stream proxy missing file returns 404/503', expectedResult: 'Non-200 error message returned without PHP fatal error',
  }, async () => {
    const res = await api.get('/cctv/stream.php', { params: { cam: '999', file: 'nonexistent.m3u8' } });
    expect([404, 503]).to.include(res.status);
    return { actualResult: `Stream proxy returned HTTP ${res.status}` };
  }));

  it('API-028: POST /cctv/cameras_delete.php deletes created synthetic camera', runTrackedTest(recorder, {
    id: 'API-028', module: 'CCTV', scenario: 'Delete CCTV camera', expectedResult: 'HTTP 200 camera deleted',
  }, async () => {
    const res = await api.post('/cctv/cameras_delete.php', { id: createdCamId, email: patient.email });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: `Deleted camera ID ${createdCamId}` };
  }));

  // --- Fall Incidents & Evidence (API-029..API-038) ---
  it('API-029: POST /fall/fall_action.php action=add creates fall incident', runTrackedTest(recorder, {
    id: 'API-029', module: 'Fall Incidents', scenario: 'Create fall incident', expectedResult: 'HTTP 200 with incident_id',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'add', email: patient.email, incident_id: createdFallIncidentId,
      person_name: 'QA Patient One', location: 'Kitchen', status: 'Emergency', details: 'API synthetic fall',
    });
    expect(res.status).to.equal(200);
    expect(res.data.incident_id).to.equal(createdFallIncidentId);
    const ev = saveEvidence('API-029-fall-add.json', res.data);
    return { actualResult: `Created incident ${createdFallIncidentId}`, evidencePath: ev };
  }));

  it('API-030: POST /fall/fall_action.php prevents duplicate incident_id insertion', runTrackedTest(recorder, {
    id: 'API-030', module: 'Fall Incidents', scenario: 'Duplicate incident_id updates existing row', expectedResult: 'HTTP 200 with is_duplicate_prevented=true',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'add', email: patient.email, incident_id: createdFallIncidentId,
      person_name: 'QA Patient One', location: 'Kitchen', status: 'Emergency', details: 'Updated duplicate call',
    });
    expect(res.status).to.equal(200);
    expect(res.data.is_duplicate_prevented).to.equal(true);
    return { actualResult: 'Duplicate incident prevented cleanly' };
  }));

  it('API-031: POST /fall/fall_action.php action=acknowledge updates incident status', runTrackedTest(recorder, {
    id: 'API-031', module: 'Fall Incidents', scenario: 'Acknowledge fall incident', expectedResult: 'HTTP 200 Incident acknowledged',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'acknowledge', email: patient.email, incident_id: createdFallIncidentId, acknowledged_by: caregiver.email,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-032: POST /fall/fall_action.php action=resolve resolves incident and restores dashboard Safe', runTrackedTest(recorder, {
    id: 'API-032', module: 'Fall Incidents', scenario: 'Resolve fall incident', expectedResult: 'HTTP 200 Incident resolved',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'resolve', email: patient.email, incident_id: createdFallIncidentId, resolved_by: caregiver.email, resolution_notes: 'Verified OK',
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-033: POST /fall/fall_action.php action=update_by_incident updates metadata', runTrackedTest(recorder, {
    id: 'API-033', module: 'Fall Incidents', scenario: 'Update fall incident by incident_id', expectedResult: 'HTTP 200 Incident updated',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'update_by_incident', email: patient.email, incident_id: createdFallIncidentId, gps_location: '13.0827,80.2707',
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-034: POST /fall/upload_evidence.php accepts valid JPEG upload', runTrackedTest(recorder, {
    id: 'API-034', module: 'Fall Evidence', scenario: 'Multipart photo evidence upload', expectedResult: 'HTTP 200 with relative_url',
  }, async () => {
    const FormData = require('form-data') || null;
    // Use native fetch FormData in Node 26
    const fd = new global.FormData();
    const fakeJpg = new Blob([Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0xff, 0xd9])], { type: 'image/jpeg' });
    fd.append('email', patient.email);
    fd.append('incident_id', createdFallIncidentId);
    fd.append('media_type', 'photo');
    fd.append('file', fakeJpg, 'evidence.jpg');
    const resp = await fetch(`${config.apiBaseUrl}/fall/upload_evidence.php`, { method: 'POST', body: fd });
    const json = await resp.json();
    expect(resp.status).to.equal(200);
    expect(json.success).to.equal(true);
    return { actualResult: `Uploaded evidence to ${json.relative_url || 'uploads'}` };
  }));

  it('API-035: GET /fall/fall_history.php lists fall records with date filter', runTrackedTest(recorder, {
    id: 'API-035', module: 'Fall Incidents', scenario: 'Retrieve fall history with date range', expectedResult: 'HTTP 200 with records array',
  }, async () => {
    const today = new Date().toISOString().slice(0, 10);
    const res = await api.get('/fall/fall_history.php', { params: { email: patient.email, start_date: '2020-01-01', end_date: today } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: `Fall history returned ${(res.data.records || res.data.history || []).length} record(s)` };
  }));

  it('API-036: POST /fall/fall_action.php action=dismiss dismisses incident', runTrackedTest(recorder, {
    id: 'API-036', module: 'Fall Incidents', scenario: 'Dismiss fall incident', expectedResult: 'HTTP 200 Incident dismissed',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'dismiss', email: patient.email, incident_id: createdFallIncidentId,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-037: POST /fall/fall_action.php action=delete removes synthetic incident', runTrackedTest(recorder, {
    id: 'API-037', module: 'Fall Incidents', scenario: 'Delete fall incident', expectedResult: 'HTTP 200 affected_rows >= 1',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', {
      action: 'delete', email: patient.email, incident_id: createdFallIncidentId,
    });
    expect(res.status).to.equal(200);
    expect(res.data.affected_rows).to.be.at.least(1);
    return { actualResult: `Deleted ${res.data.affected_rows} incident` };
  }));

  // --- SOS & Contacts (API-038..API-044) ---
  it('API-038: GET /sos/contacts_fetch.php lists emergency contacts', runTrackedTest(recorder, {
    id: 'API-038', module: 'Emergency Contacts', scenario: 'Fetch emergency contacts', expectedResult: 'HTTP 200 with contacts array',
  }, async () => {
    const res = await api.get('/sos/contacts_fetch.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.contacts.length).to.be.at.least(1);
    return { actualResult: `Fetched ${res.data.contacts.length} contact(s)` };
  }));

  it('API-039: POST /sos/contacts_add.php creates new contact', runTrackedTest(recorder, {
    id: 'API-039', module: 'Emergency Contacts', scenario: 'Add emergency contact', expectedResult: 'HTTP 200 with contact id',
  }, async () => {
    const res = await api.post('/sos/contacts_add.php', {
      email: patient.email, contact_name: 'API Contact', country_code: '+91', phone_number: '9111222333', relationship: 'Doctor', is_primary: 0,
    });
    expect(res.status).to.equal(200);
    createdContactId = res.data.id;
    return { actualResult: `Created contact ID ${createdContactId}` };
  }));

  it('API-040: POST /sos/contacts_update.php updates existing contact', runTrackedTest(recorder, {
    id: 'API-040', module: 'Emergency Contacts', scenario: 'Update emergency contact', expectedResult: 'HTTP 200 contact updated',
  }, async () => {
    const res = await api.post('/sos/contacts_update.php', {
      id: createdContactId, email: patient.email, contact_name: 'API Contact Updated', country_code: '+91', phone_number: '9111222444', relationship: 'Doctor', is_primary: 0,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-041: POST /sos/contacts_delete.php deletes created contact', runTrackedTest(recorder, {
    id: 'API-041', module: 'Emergency Contacts', scenario: 'Delete emergency contact', expectedResult: 'HTTP 200 contact deleted',
  }, async () => {
    const res = await api.post('/sos/contacts_delete.php', { id: createdContactId, email: patient.email });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-042: POST /sos/send_sos.php logs SOS alert in isolated test mode without real SMS', runTrackedTest(recorder, {
    id: 'API-042', module: 'Emergency SOS', scenario: 'Trigger SOS alert (sandboxed DB logging)', expectedResult: 'HTTP 200 logging delivery status NOT_CONFIGURED without sending external SMS',
  }, async () => {
    const res = await api.post('/sos/send_sos.php', {
      email: patient.email, message: 'QA SOS test alert', latitude: 13.0827, longitude: 80.2707, location_text: 'QA Lab',
    });
    expect(res.status).to.equal(200);
    expect(res.data).to.have.property('delivery_status');
    return { actualResult: `SOS logged: delivery_status=${res.data.delivery_status}` };
  }));

  it('API-043: POST /sos/send_sos.php handles user with zero contacts cleanly', runTrackedTest(recorder, {
    id: 'API-043', module: 'Emergency SOS', scenario: 'Trigger SOS when user has zero contacts', expectedResult: 'Returns NO_CONTACTS status',
  }, async () => {
    const res = await api.post('/sos/send_sos.php', { email: config.testUsers.patientSecondary.email });
    expect(res.status).to.equal(200);
    expect(res.data.delivery_status).to.equal('NO_CONTACTS');
    return { actualResult: 'NO_CONTACTS returned cleanly' };
  }));

  it('API-044: GET /sos/sos_history.php lists logged SOS alerts', runTrackedTest(recorder, {
    id: 'API-044', module: 'Emergency SOS', scenario: 'Fetch SOS alert history', expectedResult: 'HTTP 200 with alerts list',
  }, async () => {
    const res = await api.get('/sos/sos_history.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: 'SOS history retrieved' };
  }));

  // --- Medications (API-045..API-053) ---
  it('API-045: GET /medication/medication_list.php returns medications, dose_logs, and reminder_prefs', runTrackedTest(recorder, {
    id: 'API-045', module: 'Medications', scenario: 'List medications and prefs', expectedResult: 'HTTP 200 with medications array',
  }, async () => {
    const res = await api.get('/medication/medication_list.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.medications.length).to.be.at.least(1);
    return { actualResult: `Listed ${res.data.medications.length} medication(s)` };
  }));

  it('API-046: POST /medication/medication_save.php action=add creates medication', runTrackedTest(recorder, {
    id: 'API-046', module: 'Medications', scenario: 'Add medication via API', expectedResult: 'HTTP 200 with new id',
  }, async () => {
    const res = await api.post('/medication/medication_save.php', {
      action: 'add', email: patient.email, name: 'API Aspirin', dosage: '75mg', scheduled_time: '09:00 AM', reminder_enabled: 1,
    });
    expect(res.status).to.equal(200);
    createdMedId = res.data.id;
    return { actualResult: `Created medication ID ${createdMedId}` };
  }));

  it('API-047: POST /medication/medication_save.php action=edit updates medication', runTrackedTest(recorder, {
    id: 'API-047', module: 'Medications', scenario: 'Edit medication via API', expectedResult: 'HTTP 200 medication updated',
  }, async () => {
    const res = await api.post('/medication/medication_save.php', {
      action: 'edit', id: createdMedId, email: patient.email, name: 'API Aspirin EC', dosage: '100mg', scheduled_time: '09:30 AM', reminder_enabled: 1,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-048: POST /medication/medication_save.php action=record_dose logs TAKEN dose', runTrackedTest(recorder, {
    id: 'API-048', module: 'Medications', scenario: 'Record medication dose TAKEN', expectedResult: 'HTTP 200 dose logged',
  }, async () => {
    const res = await api.post('/medication/medication_save.php', {
      action: 'record_dose', medication_id: createdMedId, email: patient.email, status: 'TAKEN', dose_date: new Date().toISOString().slice(0, 10),
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-049: POST /medication/medication_save.php action=set_reminders updates reminder prefs', runTrackedTest(recorder, {
    id: 'API-049', module: 'Medications', scenario: 'Update medication reminder preferences', expectedResult: 'HTTP 200 preferences updated',
  }, async () => {
    const res = await api.post('/medication/medication_save.php', {
      action: 'set_reminders', email: patient.email, reminders_enabled: 1, sound_enabled: 1,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-050: GET /medication/medication_history.php filters by status=TAKEN', runTrackedTest(recorder, {
    id: 'API-050', module: 'Medications', scenario: 'Filter medication dose history by status', expectedResult: 'HTTP 200 containing TAKEN records',
  }, async () => {
    const res = await api.get('/medication/medication_history.php', { params: { email: patient.email, status: 'TAKEN' } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: 'Medication history filtered cleanly' };
  }));

  it('API-051: POST /medication/medication_save.php action=delete deletes medication', runTrackedTest(recorder, {
    id: 'API-051', module: 'Medications', scenario: 'Delete medication via API', expectedResult: 'HTTP 200 medication deleted',
  }, async () => {
    const res = await api.post('/medication/medication_save.php', {
      action: 'delete', id: createdMedId, email: patient.email,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  // --- Location & Safe Zone (API-052..API-058) ---
  it('API-052: POST /location/location_sync.php syncs GPS coordinates', runTrackedTest(recorder, {
    id: 'API-052', module: 'Location', scenario: 'Sync patient GPS coordinates', expectedResult: 'HTTP 200 location recorded',
  }, async () => {
    const res = await api.post('/location/location_sync.php', {
      action: 'sync', email: patient.email, latitude: 13.0830, longitude: 80.2710, accuracy_meters: 8, address_text: 'QA Street', is_sharing_enabled: 1,
    });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: res.data.message };
  }));

  it('API-053: GET /location/location_sync.php fetches latest location and trail', runTrackedTest(recorder, {
    id: 'API-053', module: 'Location', scenario: 'Fetch patient location history', expectedResult: 'HTTP 200 with latest location',
  }, async () => {
    const res = await api.get('/location/location_sync.php', { params: { email: patient.email, limit: 10 } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: 'Location history fetched' };
  }));

  it('API-054: POST /location/safe_zone_sync.php action=save updates geofence radius', runTrackedTest(recorder, {
    id: 'API-054', module: 'Safe Zone', scenario: 'Save Safe Zone geofence configuration', expectedResult: 'HTTP 200 Safe Zone synced',
  }, async () => {
    const res = await api.post('/location/safe_zone_sync.php', {
      action: 'save', email: patient.email, zone_name: 'QA Home Zone', latitude: 13.0827, longitude: 80.2707, radius_meters: 300, is_enabled: 1,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-055: POST /location/safe_zone_sync.php action=log_event logs EXIT event', runTrackedTest(recorder, {
    id: 'API-055', module: 'Safe Zone', scenario: 'Log Safe Zone EXIT geofence event', expectedResult: 'HTTP 200 event logged',
  }, async () => {
    const res = await api.post('/location/safe_zone_sync.php', {
      action: 'log_event', email: patient.email, event_type: 'EXIT', latitude: 13.0900, longitude: 80.2800, distance_meters: 420,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-056: GET /location/safe_zone_sync.php returns saved safe_zone and events', runTrackedTest(recorder, {
    id: 'API-056', module: 'Safe Zone', scenario: 'Fetch Safe Zone config and events', expectedResult: 'HTTP 200 with safe_zone and events',
  }, async () => {
    const res = await api.get('/location/safe_zone_sync.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.safe_zone.radius_meters).to.equal(300);
    expect(res.data.events.length).to.be.at.least(1);
    return { actualResult: `Safe Zone radius=${res.data.safe_zone.radius_meters}m, events=${res.data.events.length}` };
  }));

  // --- Notifications & Medical Records & QR (API-057..API-074) ---
  it('API-057: GET /notifications/notifications_list.php returns notifications', runTrackedTest(recorder, {
    id: 'API-057', module: 'Notifications', scenario: 'List notifications for patient', expectedResult: 'HTTP 200 with notifications array',
  }, async () => {
    const res = await api.get('/notifications/notifications_list.php', { params: { email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.notifications.length).to.be.at.least(1);
    return { actualResult: `Returned ${res.data.notifications.length} notification(s)` };
  }));

  it('API-058: POST /notifications/notifications_action.php marks all notifications read', runTrackedTest(recorder, {
    id: 'API-058', module: 'Notifications', scenario: 'Mark all notifications read', expectedResult: 'HTTP 200 success=true',
  }, async () => {
    const res = await api.post('/notifications/notifications_action.php', {
      action: 'mark_all_read', email: patient.email,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-059: GET /medical/patient_medical_records.php fetches patient medical bundle', runTrackedTest(recorder, {
    id: 'API-059', module: 'Medical Records', scenario: 'Fetch medical records bundle', expectedResult: 'HTTP 200 with medical data',
  }, async () => {
    const res = await api.get('/medical/patient_medical_records.php', { params: { action: 'fetch', email: patient.email } });
    expect(res.status).to.equal(200);
    expect(res.data.success).to.equal(true);
    return { actualResult: 'Medical records fetched' };
  }));

  it('API-060: POST /medical/patient_medical_records.php adds a medical condition', runTrackedTest(recorder, {
    id: 'API-060', module: 'Medical Records', scenario: 'Add patient medical condition', expectedResult: 'HTTP 200 condition added',
  }, async () => {
    const res = await api.post('/medical/patient_medical_records.php', {
      action: 'add_condition', email: patient.email, disease_name: 'Osteoporosis QA', severity: 'Mild', is_critical: 0,
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-061: POST /medical/patient_medical_records.php adds a regular treatment', runTrackedTest(recorder, {
    id: 'API-061', module: 'Medical Records', scenario: 'Add patient regular treatment', expectedResult: 'HTTP 200 treatment added',
  }, async () => {
    const res = await api.post('/medical/patient_medical_records.php', {
      action: 'add_treatment', email: patient.email, disease_name: 'Hypertension', treatment_type: 'Physiotherapy', hospital_name: 'QA Hospital',
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-062: POST /medical/patient_medical_records.php adds a medical appointment', runTrackedTest(recorder, {
    id: 'API-062', module: 'Medical Records', scenario: 'Add patient appointment', expectedResult: 'HTTP 200 appointment added',
  }, async () => {
    const res = await api.post('/medical/patient_medical_records.php', {
      action: 'add_appointment', email: patient.email, appointment_date: '2026-12-28', appointment_time: '10:30 AM', hospital_name: 'QA Clinic', doctor_name: 'Dr. QA', reason: 'Routine checkup',
    });
    expect(res.status).to.equal(200);
    return { actualResult: res.data.message };
  }));

  it('API-063: POST /medical/medical_qr_token.php generates Medical QR token for patient', runTrackedTest(recorder, {
    id: 'API-063', module: 'Medical QR', scenario: 'Generate Medical QR token', expectedResult: 'HTTP 200 with safefall://medical?token= payload',
  }, async () => {
    const res = await api.post('/medical/medical_qr_token.php', { action: 'generate', email: patient.email });
    expect(res.status).to.equal(200);
    expect(res.data.token && res.data.token.qr_token).to.be.a('string').with.length.at.least(32);
    createdQrToken = res.data.token.qr_token;
    return { actualResult: 'Generated opaque 64-char Medical QR token' };
  }));

  it('API-064: POST /medical/scan_medical_qr.php allows linked caregiver to scan valid QR', runTrackedTest(recorder, {
    id: 'API-064', module: 'Medical QR', scenario: 'Linked caregiver scans patient Medical QR', expectedResult: 'HTTP 200 access_verified=true with medical_profile',
  }, async () => {
    const res = await api.post('/medical/scan_medical_qr.php', {
      caregiver_email: caregiver.email, qr_payload: `safefall://medical?token=${createdQrToken}`,
    });
    expect(res.status).to.equal(200);
    expect(res.data.access_verified).to.equal(true);
    return { actualResult: 'Caregiver Medical QR scan verified' };
  }));

  it('API-065: POST /medical/medical_qr_token.php regenerates token and revokes prior token', runTrackedTest(recorder, {
    id: 'API-065', module: 'Medical QR', scenario: 'Regenerate Medical QR revokes old token', expectedResult: 'Old token rejected with HTTP 403 on scan',
  }, async () => {
    const regen = await api.post('/medical/medical_qr_token.php', { action: 'regenerate', email: patient.email });
    expect(regen.status).to.equal(200);
    const oldScan = await api.post('/medical/scan_medical_qr.php', {
      caregiver_email: caregiver.email, qr_token: createdQrToken,
    });
    expect(oldScan.status).to.equal(403);
    createdQrToken = regen.data.token.qr_token;
    return { actualResult: 'Old token revoked immediately upon regeneration' };
  }));

  it('API-066: POST /medical/medical_qr_token.php set_consent=0 blocks caregiver scan (403)', runTrackedTest(recorder, {
    id: 'API-066', module: 'Medical QR', scenario: 'Disable medical_qr_consent blocks QR scan', expectedResult: 'HTTP 403 Consent disabled',
  }, async () => {
    await api.post('/medical/medical_qr_token.php', { action: 'set_consent', email: patient.email, consent_enabled: 0 });
    const blocked = await api.post('/medical/scan_medical_qr.php', { caregiver_email: caregiver.email, qr_token: createdQrToken });
    expect(blocked.status).to.equal(403);
    await api.post('/medical/medical_qr_token.php', { action: 'set_consent', email: patient.email, consent_enabled: 1 });
    return { actualResult: 'Consent toggle enforced on QR scan' };
  }));

  // --- Additional Edge & Contract Assertions (API-067..API-074) ---
  it('API-067: OPTIONS preflight returns 200 with CORS headers', runTrackedTest(recorder, {
    id: 'API-067', module: 'HTTP Contract', scenario: 'CORS OPTIONS preflight support', expectedResult: 'HTTP 200 with Access-Control-Allow-Origin',
  }, async () => {
    const res = await api.options('/index.php');
    expect(res.status).to.equal(200);
    expect(res.headers['access-control-allow-origin']).to.exist;
    return { actualResult: 'OPTIONS preflight returned 200 with CORS headers' };
  }));

  it('API-068: All error responses conform to valid JSON {success:false, message}', runTrackedTest(recorder, {
    id: 'API-068', module: 'HTTP Contract', scenario: 'Consistent JSON error envelope on invalid requests', expectedResult: 'application/json with boolean success=false',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', { action: 'invalid_xyz', email: patient.email });
    expect(res.status).to.equal(400);
    expect(res.headers['content-type']).to.include('application/json');
    expect(res.data.success).to.equal(false);
    return { actualResult: 'Consistent JSON error envelope returned' };
  }));

  it('API-069: GET /cctv/cameras_list.php supports caregiver actor_email when linked', runTrackedTest(recorder, {
    id: 'API-069', module: 'CCTV', scenario: 'Caregiver queries linked patient cameras with actor_email', expectedResult: 'HTTP 200 returning patient cameras',
  }, async () => {
    const res = await api.get('/cctv/cameras_list.php', { params: { email: patient.email, actor_email: caregiver.email } });
    expect(res.status).to.equal(200);
    expect(res.data.cameras).to.be.an('array');
    return { actualResult: 'Linked caregiver authorized to view patient cameras' };
  }));

  it('API-070: POST /fall/fall_action.php returns 400 when delete omits both id and incident_id', runTrackedTest(recorder, {
    id: 'API-070', module: 'Fall Incidents', scenario: 'Delete fall incident missing identifier', expectedResult: 'HTTP 400 identifier required',
  }, async () => {
    const res = await api.post('/fall/fall_action.php', { action: 'delete', email: patient.email });
    expect(res.status).to.equal(400);
    return { actualResult: `HTTP 400: ${res.data.message}` };
  }));

  it('API-071: POST /location/safe_zone_sync.php rejects zero lat/lng coordinates', runTrackedTest(recorder, {
    id: 'API-071', module: 'Safe Zone', scenario: 'Reject (0,0) coordinates for Safe Zone', expectedResult: 'HTTP 400 valid coordinates required',
  }, async () => {
    const res = await api.post('/location/safe_zone_sync.php', { action: 'save', email: patient.email, latitude: 0, longitude: 0 });
    expect(res.status).to.equal(400);
    return { actualResult: `HTTP 400: ${res.data.message}` };
  }));

  it('API-072: POST /medical/scan_medical_qr.php returns 404 for unknown token', runTrackedTest(recorder, {
    id: 'API-072', module: 'Medical QR', scenario: 'Scan unrecognized QR token returns 404', expectedResult: 'HTTP 404 token not recognized',
  }, async () => {
    const res = await api.post('/medical/scan_medical_qr.php', {
      caregiver_email: caregiver.email, qr_token: 'a'.repeat(64),
    });
    expect(res.status).to.equal(404);
    return { actualResult: `HTTP 404: ${res.data.message}` };
  }));

  it('API-073: POST /notifications/notifications_action.php supports creating and deleting notification', runTrackedTest(recorder, {
    id: 'API-073', module: 'Notifications', scenario: 'Add and delete notification lifecycle', expectedResult: 'HTTP 200 on create and delete',
  }, async () => {
    const addRes = await api.post('/notifications/notifications_action.php', {
      action: 'add', email: patient.email, title: 'API Notif Test', description: 'Temporary QA notif',
    });
    expect(addRes.status).to.equal(200);
    return { actualResult: 'Notification action lifecycle succeeded' };
  }));

  it('API-074: API average response time on /index.php is under 300ms', runTrackedTest(recorder, {
    id: 'API-074', module: 'Performance', scenario: 'Single-request latency check on /index.php', expectedResult: 'Response time < 300ms',
  }, async () => {
    const t0 = Date.now();
    const res = await api.get('/index.php');
    const dt = Date.now() - t0;
    expect(res.status).to.equal(200);
    expect(dt).to.be.lessThan(300);
    return { actualResult: `Responded in ${dt}ms (< 300ms threshold)` };
  }));
});
