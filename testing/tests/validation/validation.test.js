const { expect } = require('chai');
const axios = require('axios');
const { config } = require('../../config/env');
const { createSuiteRecorder, runTrackedTest } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Input Validation & Boundary',
  platform: 'PHP REST API',
  category: 'Validation',
});

const api = axios.create({ baseURL: config.apiBaseUrl, timeout: 10000, validateStatus: () => true });

describe('Phase 10: Input Validation & Boundary Testing Suite (32 Unique Tests)', function () {
  this.timeout(25000);
  const patient = config.testUsers.patient;

  const cases = [
    ['VAL-001', 'Signup', 'Empty fullname rejected with HTTP 400', async () => {
      const r = await api.post('/auth/signup.php', { fullname: '', email: 'v1@safefall.test', password: 'Password#1' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-002', 'Signup', 'Null email rejected with HTTP 400', async () => {
      const r = await api.post('/auth/signup.php', { fullname: 'Test', email: null, password: 'Password#1' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-003', 'Signup', 'Whitespace-only fullname rejected with HTTP 400', async () => {
      const r = await api.post('/auth/signup.php', { fullname: '    ', email: 'v3@safefall.test', password: 'Password#1' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-004', 'Signup', 'Password length 5 (below min=6) rejected with HTTP 400', async () => {
      const r = await api.post('/auth/signup.php', { fullname: 'Test', email: 'v4@safefall.test', password: '12345' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-005', 'Signup', 'Password length 6 (exact min boundary) accepted', async () => {
      const r = await api.post('/auth/signup.php', { fullname: 'Min Pass', email: `v5_${Date.now()}@safefall.test`, phone: `+9198${String(Date.now()).slice(-8)}`, password: '123456' });
      expect(r.status).to.equal(200);
    }],
    ['VAL-006', 'Signup', 'Invalid email format (no @) rejected with HTTP 400', async () => {
      const r = await api.post('/auth/signup.php', { fullname: 'Test', email: 'invalid-email.com', password: 'Password#1' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-007', 'Signup', 'Leading & trailing spaces around email trimmed cleanly', async () => {
      const email = `v7_${Date.now()}@safefall.test`;
      const r = await api.post('/auth/signup.php', { fullname: '  Trimmed User  ', email: `  ${email}  `, phone: `+9198${String(Date.now()).slice(-8)}`, password: 'Password#1' });
      expect(r.status).to.equal(200);
      expect(r.data.user.email).to.equal(email);
    }],
    ['VAL-008', 'Signup', 'Unicode & Tamil characters accepted in fullname', async () => {
      const r = await api.post('/auth/signup.php', { fullname: 'தமிழ் பயனர் QA', email: `v8_${Date.now()}@safefall.test`, phone: `+9199${String(Date.now()).slice(-8)}`, password: 'Password#1' });
      expect(r.status).to.equal(200);
      expect(r.data.user.fullname).to.equal('தமிழ் பயனர் QA');
    }],
    ['VAL-009', 'Signup', 'Uppercase email login matches lowercase registered email', async () => {
      const r = await api.post('/auth/login.php', { email: patient.email.toUpperCase(), password: patient.password });
      expect(r.status).to.equal(200);
    }],
    ['VAL-010', 'Login', 'Empty identifier and password return HTTP 400', async () => {
      const r = await api.post('/auth/login.php', { identifier: '', password: '' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-011', 'Contacts', 'Empty contact_name rejected with HTTP 400', async () => {
      const r = await api.post('/sos/contacts_add.php', { email: patient.email, contact_name: '', phone_number: '9999999999' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-012', 'Contacts', 'Empty phone_number rejected with HTTP 400', async () => {
      const r = await api.post('/sos/contacts_add.php', { email: patient.email, contact_name: 'Valid Name', phone_number: '' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-013', 'Contacts', 'Tamil contact name stored accurately', async () => {
      const r = await api.post('/sos/contacts_add.php', { email: patient.email, contact_name: 'அம்மா தொடர்பு', phone_number: '9000012345' });
      expect(r.status).to.equal(200);
      await api.post('/sos/contacts_delete.php', { id: r.data.id, email: patient.email });
    }],
    ['VAL-014', 'Medications', 'Empty medication name rejected with HTTP 400', async () => {
      const r = await api.post('/medication/medication_save.php', { action: 'add', email: patient.email, name: '' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-015', 'Medications', 'Edit medication with id=0 rejected with HTTP 400', async () => {
      const r = await api.post('/medication/medication_save.php', { action: 'edit', id: 0, email: patient.email, name: 'Test' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-016', 'Medications', 'Edit medication with negative id=-5 rejected with HTTP 400', async () => {
      const r = await api.post('/medication/medication_save.php', { action: 'edit', id: -5, email: patient.email, name: 'Test' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-017', 'CCTV', 'Empty camera_name rejected on cameras_add.php', async () => {
      const r = await api.post('/cctv/cameras_add.php', { email: patient.email, camera_name: '', ip_address: '127.0.0.1' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-018', 'CCTV', 'Missing IP and RTSP URL rejected on test_connection.php', async () => {
      const r = await api.post('/cctv/test_connection.php', { email: patient.email, ip_address: '', rtsp_url: '' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-019', 'CCTV', 'Invalid port string defaults safely without SQL error', async () => {
      const r = await api.post('/cctv/cameras_add.php', { email: patient.email, camera_name: 'PortValCam', ip_address: '127.0.0.1', port: 'abc' });
      expect(r.status).to.equal(200);
      await api.post('/cctv/cameras_delete.php', { id: r.data.camera_id, email: patient.email });
    }],
    ['VAL-020', 'Safe Zone', 'Zero coordinates (0, 0) rejected on safe_zone_sync', async () => {
      const r = await api.post('/location/safe_zone_sync.php', { action: 'save', email: patient.email, latitude: 0, longitude: 0 });
      expect(r.status).to.equal(400);
    }],
    ['VAL-021', 'Safe Zone', 'Invalid event_type normalizes safely without crash', async () => {
      const r = await api.post('/location/safe_zone_sync.php', { action: 'log_event', email: patient.email, event_type: 'UNKNOWN_EVT', latitude: 13.08, longitude: 80.27 });
      expect(r.status).to.equal(200);
    }],
    ['VAL-022', 'Vitals', 'Decimal temperature (37.4 C) accepted by readings.php', async () => {
      const r = await api.post('/vitals/readings.php', { action: 'add', email: patient.email, temperature: 37.4, client_reading_id: `val-t-${Date.now()}` });
      expect(r.status).to.equal(200);
    }],
    ['VAL-023', 'Vitals', 'Zero-value vitals handled cleanly without division by zero', async () => {
      const r = await api.post('/vitals/readings.php', { action: 'add', email: patient.email, heart_rate: 0, spo2: 0, client_reading_id: `val-z-${Date.now()}` });
      expect([200, 400]).to.include(r.status);
    }],
    ['VAL-024', 'Fall History', 'Invalid date string filter returns JSON cleanly without SQL crash', async () => {
      const r = await api.get('/fall/fall_history.php', { params: { email: patient.email, start_date: 'not-a-date', end_date: '2099-12-31' } });
      expect(r.status).to.equal(200);
      expect(r.data).to.have.property('success');
    }],
    ['VAL-025', 'Fall Action', 'Unsupported action parameter returns HTTP 400', async () => {
      const r = await api.post('/fall/fall_action.php', { action: 'unsupported_op', email: patient.email });
      expect(r.status).to.equal(400);
    }],
    ['VAL-026', 'Medical QR', 'Malformed QR payload rejected with HTTP 400', async () => {
      const r = await api.post('/medical/scan_medical_qr.php', { caregiver_email: config.testUsers.caregiver.email, qr_payload: 'not-a-valid-qr' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-027', 'Evidence Upload', 'Missing file upload rejected with HTTP 400', async () => {
      const r = await api.post('/fall/upload_evidence.php', { email: patient.email, incident_id: 'INC-VAL-027' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-028', 'Evidence Upload', 'Unsupported executable/script file extension rejected on upload_evidence', async () => {
      const fd = new global.FormData();
      fd.append('email', patient.email);
      fd.append('incident_id', 'INC-VAL-028');
      fd.append('media_type', 'photo');
      fd.append('file', new Blob(['<?php echo 1; ?>'], { type: 'application/x-php' }), 'evil.php');
      const resp = await fetch(`${config.apiBaseUrl}/fall/upload_evidence.php`, { method: 'POST', body: fd });
      expect([400, 415]).to.include(resp.status);
    }],
    ['VAL-029', 'Profile', 'Maximum length string (>255 chars) in home_address handled without crash', async () => {
      const longAddr = 'A'.repeat(300);
      const r = await api.post('/profile/profile_edit.php', { email: patient.email, home_address: longAddr });
      expect([200, 400]).to.include(r.status);
    }],
    ['VAL-030', 'Forgot Password', 'Invalid email rejected on forgotpassword.php with HTTP 400', async () => {
      const r = await api.post('/auth/forgotpassword.php', { email: 'bad-email', password: 'NewPass#123' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-031', 'Care Link', 'Empty patient_identifier rejected on link_patient.php with HTTP 400', async () => {
      const r = await api.post('/care/link_patient.php', { action: 'link', email: config.testUsers.caregiver.email, patient_identifier: '' });
      expect(r.status).to.equal(400);
    }],
    ['VAL-032', 'Notifications', 'Invalid email rejected on notifications_list.php with HTTP 400', async () => {
      const r = await api.get('/notifications/notifications_list.php', { params: { email: 'not_an_email' } });
      expect(r.status).to.equal(400);
    }],
  ];

  for (const [id, mod, scenario, fn] of cases) {
    it(`${id}: ${scenario}`, runTrackedTest(recorder, {
      id, module: mod, scenario, expectedResult: scenario,
    }, async () => {
      await fn();
      return { actualResult: `${scenario} — verified` };
    }));
  }
});
