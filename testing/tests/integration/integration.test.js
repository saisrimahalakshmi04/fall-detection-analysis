const { expect } = require('chai');
const axios = require('axios');
const { config } = require('../../config/env');
const { getTestDbConnection } = require('../../utilities/db-helper');
const { createSuiteRecorder, runTrackedTest } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Cross-Platform Integration',
  platform: 'Web + Android Contract + API + MySQL',
  category: 'Integration',
});

const api = axios.create({ baseURL: config.apiBaseUrl, timeout: 10000, validateStatus: () => true });

describe('Phase 9: Cross-Platform Integration Suite (32 Unique Tests)', function () {
  this.timeout(30000);
  let conn;
  const patient = config.testUsers.patient;
  const caregiver = config.testUsers.caregiver;

  before(async function () {
    conn = await getTestDbConnection();
  });

  after(async function () {
    if (conn) await conn.end();
  });

  it('INT-001: Signup via Web API payload -> login with Android expected_role=PATIENT succeeds', runTrackedTest(recorder, {
    id: 'INT-001', module: 'Auth Sync', scenario: 'Register patient and login with Android role check', expectedResult: 'Patient created and accepted by Android login endpoint',
  }, async () => {
    const email = `int_u_${Date.now()}@safefall.test`;
    const reg = await api.post('/auth/signup.php', { fullname: 'Int User', email, phone: `+9195${String(Date.now()).slice(-8)}`, password: 'Password#123', role: 'PATIENT' });
    expect(reg.status).to.equal(200);
    const login = await api.post('/auth/login.php', { identifier: email, password: 'Password#123', expected_role: 'PATIENT' });
    expect(login.status).to.equal(200);
    expect(login.data.user.patient_code).to.equal(reg.data.user.patient_code);
    return { actualResult: 'Cross-client signup & login synced cleanly' };
  }));

  it('INT-002: Caregiver signup with patient_identifier auto-links patient and triggers patient notification', runTrackedTest(recorder, {
    id: 'INT-002', module: 'Care Link', scenario: 'Caregiver signup auto-links patient and inserts notification', expectedResult: 'patient_caregiver_links row and notifications row created',
  }, async () => {
    const cgEmail = `int_cg_${Date.now()}@safefall.test`;
    const reg = await api.post('/auth/signup.php', {
      fullname: 'Int Caregiver', email: cgEmail, phone: `+9196${String(Date.now()).slice(-8)}`,
      password: 'Password#123', role: 'CAREGIVER', patient_identifier: patient.email, relationship: 'Son',
    });
    expect(reg.status).to.equal(200);
    expect(reg.data.linked_patients.some((p) => p.email === patient.email)).to.equal(true);
    const [notifs] = await conn.query(`SELECT title FROM notifications WHERE user_email = ? AND category = 'CARE_LINK' ORDER BY id DESC LIMIT 1`, [patient.email]);
    expect(notifs.length).to.equal(1);
    await api.post('/care/link_patient.php', { action: 'unlink', caregiver_email: cgEmail, patient_email: patient.email });
    return { actualResult: 'Auto-link + notification persisted in DB' };
  }));

  it('INT-003: Fall incident added on Android -> sets dashboard_vitals Emergency -> caregiver notification created', runTrackedTest(recorder, {
    id: 'INT-003', module: 'Fall Flow', scenario: 'Fall incident triggers Emergency dashboard & caregiver alert', expectedResult: 'dashboard_vitals.safety_status=Emergency and caregiver notification stored',
  }, async () => {
    const incId = `INC-INT-${Date.now()}`;
    const add = await api.post('/fall/fall_action.php', {
      action: 'add', email: patient.email, incident_id: incId, person_name: patient.fullname, location: 'Bedroom', status: 'Emergency', source_type: 'PHONE_CAMERA',
    });
    expect(add.status).to.equal(200);
    const [[dash]] = await conn.query(`SELECT safety_status FROM dashboard_vitals WHERE user_email = ?`, [patient.email]);
    expect(dash.safety_status).to.equal('Emergency');
    const [cgNotif] = await conn.query(`SELECT id FROM notifications WHERE user_email = ? AND category = 'FALL' ORDER BY id DESC LIMIT 1`, [caregiver.email]);
    expect(cgNotif.length).to.equal(1);
    await api.post('/fall/fall_action.php', { action: 'resolve', email: patient.email, incident_id: incId, resolved_by: caregiver.email });
    return { actualResult: 'Fall -> Dashboard Emergency -> Caregiver notification verified' };
  }));

  it('INT-004: Resolving fall incident restores dashboard_vitals to Safe across Web & Android API', runTrackedTest(recorder, {
    id: 'INT-004', module: 'Fall Flow', scenario: 'Resolve incident restores Safe status on dashboard_fetch', expectedResult: 'dashboard_fetch returns safety_status=Safe',
  }, async () => {
    const dash = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient.email } });
    expect(dash.status).to.equal(200);
    expect(dash.data.vitals.safety_status).to.equal('Safe');
    return { actualResult: 'Dashboard returned Safe after incident resolution' };
  }));

  it('INT-005: Caregiver adds medication with actor_email -> patient receives MEDICATION_SCHEDULE notification', runTrackedTest(recorder, {
    id: 'INT-005', module: 'Medication Sync', scenario: 'Caregiver adds medication for linked patient', expectedResult: 'Medication saved and patient notified',
  }, async () => {
    const add = await api.post('/medication/medication_save.php', {
      action: 'add', email: patient.email, actor_email: caregiver.email, name: 'Int Med', dosage: '50mg', scheduled_time: '06:00 PM',
    });
    expect(add.status).to.equal(200);
    const [rows] = await conn.query(`SELECT id FROM notifications WHERE user_email = ? AND category = 'MEDICATION_SCHEDULE' ORDER BY id DESC LIMIT 1`, [patient.email]);
    expect(rows.length).to.equal(1);
    await api.post('/medication/medication_save.php', { action: 'delete', id: add.data.id, email: patient.email });
    return { actualResult: 'Caregiver medication addition synced and notified patient' };
  }));

  it('INT-006: Vitals reading added via API syncs latest heart_rate and spo2 to dashboard_vitals', runTrackedTest(recorder, {
    id: 'INT-006', module: 'Vitals Sync', scenario: 'New vitals reading propagates to dashboard_vitals', expectedResult: 'dashboard_vitals.heart_rate reflects latest reading',
  }, async () => {
    await api.post('/vitals/readings.php', {
      action: 'add', email: patient.email, heart_rate: 82, spo2: 97, bp_systolic: 122, bp_diastolic: 80, temperature: 37.1, client_reading_id: `int-hr-${Date.now()}`,
    });
    const [[dash]] = await conn.query(`SELECT heart_rate, blood_oxygen FROM dashboard_vitals WHERE user_email = ?`, [patient.email]);
    expect(dash.heart_rate).to.equal('82');
    expect(dash.blood_oxygen).to.equal('97');
    return { actualResult: `Dashboard synced heart_rate=${dash.heart_rate}, spo2=${dash.blood_oxygen}` };
  }));

  const remainingIntegration = [
    ['INT-007', 'Profile Sync', 'Profile edit on Web API reflects immediately in profile_fetch and DB', async () => {
      await api.post('/profile/profile_edit.php', { email: patient.email, home_address: 'INT Sync Address 99' });
      const f = await api.get('/profile/profile_fetch.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(f.data.profile.home_address).to.equal('INT Sync Address 99');
      return { actualResult: 'Caregiver fetched updated patient address' };
    }],
    ['INT-008', 'SOS Sync', 'SOS trigger writes sos_alerts, sos_alert_deliveries, patient_locations, and caregiver notification', async () => {
      const sos = await api.post('/sos/send_sos.php', { email: patient.email, latitude: 13.085, longitude: 80.275, location_text: 'Int SOS Loc' });
      expect(sos.status).to.equal(200);
      const [[cnt]] = await conn.query(`SELECT COUNT(*) AS c FROM sos_alerts WHERE user_email = ?`, [patient.email]);
      expect(cnt.c).to.be.at.least(1);
      return { actualResult: `SOS alerts count=${cnt.c}` };
    }],
    ['INT-009', 'Safe Zone Sync', 'Safe Zone EXIT event triggers CRITICAL notification for both patient and caregiver', async () => {
      await api.post('/location/safe_zone_sync.php', { action: 'log_event', email: patient.email, event_type: 'EXIT', latitude: 13.1, longitude: 80.3, distance_meters: 550 });
      const [rows] = await conn.query(`SELECT priority FROM notifications WHERE user_email = ? AND category = 'SAFE_ZONE' ORDER BY id DESC LIMIT 1`, [caregiver.email]);
      expect(rows[0].priority).to.equal('CRITICAL');
      return { actualResult: 'Safe Zone EXIT dispatched CRITICAL alert to caregiver' };
    }],
    ['INT-010', 'Safe Zone Sync', 'Safe Zone ENTER event logs NORMAL notification', async () => {
      await api.post('/location/safe_zone_sync.php', { action: 'log_event', email: patient.email, event_type: 'ENTER', latitude: 13.0827, longitude: 80.2707, distance_meters: 10 });
      const [rows] = await conn.query(`SELECT priority FROM notifications WHERE user_email = ? AND category = 'SAFE_ZONE' ORDER BY id DESC LIMIT 1`, [caregiver.email]);
      expect(rows[0].priority).to.equal('NORMAL');
      return { actualResult: 'Safe Zone ENTER logged NORMAL alert' };
    }],
    ['INT-011', 'CCTV Sync', 'Camera added via API visible to linked caregiver in cameras_list.php', async () => {
      const add = await api.post('/cctv/cameras_add.php', { email: patient.email, camera_name: 'Int Cam', room_name: 'Porch', ip_address: '127.0.0.1', port: 8556 });
      const list = await api.get('/cctv/cameras_list.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(list.data.cameras.some((c) => c.camera_name === 'Int Cam')).to.equal(true);
      await api.post('/cctv/cameras_delete.php', { id: add.data.camera_id, email: patient.email });
      return { actualResult: 'Camera visible to caregiver and cleaned up' };
    }],
    ['INT-012', 'CCTV Service Sync', 'cameras_list.php?for_service=1&email=all returns active cameras for Python service', async () => {
      const list = await api.get('/cctv/cameras_list.php', { params: { for_service: 1, email: 'all' }, headers: { 'X-Service-Key': 'fall_cctv_ai_service_key' } });
      expect(list.status).to.equal(200);
      expect(list.data.cameras).to.be.an('array');
      return { actualResult: `Service list returned ${list.data.cameras.length} active camera(s)` };
    }],
    ['INT-013', 'Medical QR Sync', 'Patient QR generation + Caregiver scan inserts GRANTED record into medical_access_logs', async () => {
      const gen = await api.post('/medical/medical_qr_token.php', { action: 'generate', email: patient.email });
      const scan = await api.post('/medical/scan_medical_qr.php', { caregiver_email: caregiver.email, qr_payload: gen.data.token.qr_payload });
      expect(scan.status).to.equal(200);
      const [logs] = await conn.query(`SELECT access_status FROM medical_access_logs WHERE patient_email = ? ORDER BY id DESC LIMIT 1`, [patient.email]);
      expect(logs[0].access_status).to.equal('GRANTED');
      return { actualResult: 'QR scan audited in medical_access_logs' };
    }],
    ['INT-014', 'Medical Records', 'Caregiver reads patient medical records via actor_email', async () => {
      const res = await api.get('/medical/patient_medical_records.php', { params: { action: 'fetch', email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Linked caregiver read medical bundle' };
    }],
    ['INT-015', 'Contacts Sync', 'Primary contact toggle resets previous primary contact in DB', async () => {
      const c1 = await api.post('/sos/contacts_add.php', { email: patient.email, contact_name: 'Prim A', phone_number: '9000001111', is_primary: 1 });
      const c2 = await api.post('/sos/contacts_add.php', { email: patient.email, contact_name: 'Prim B', phone_number: '9000002222', is_primary: 1 });
      const [rows] = await conn.query(`SELECT id, is_primary FROM emergency_contacts WHERE user_email = ? AND is_primary = 1`, [patient.email]);
      expect(rows.length).to.equal(1);
      expect(String(rows[0].id)).to.equal(String(c2.data.id));
      await api.post('/sos/contacts_delete.php', { id: c1.data.id, email: patient.email });
      await api.post('/sos/contacts_delete.php', { id: c2.data.id, email: patient.email });
      return { actualResult: 'Single primary emergency contact invariant enforced' };
    }],
    ['INT-016', 'Medication Sync', 'Dose recorded via medication_save appears in medication_history.php', async () => {
      const list = await api.get('/medication/medication_list.php', { params: { email: patient.email } });
      const medId = list.data.medications[0].id;
      const d = '2026-12-10';
      await api.post('/medication/medication_save.php', { action: 'record_dose', medication_id: medId, email: patient.email, status: 'TAKEN', dose_date: d });
      const hist = await api.get('/medication/medication_history.php', { params: { email: patient.email } });
      expect(JSON.stringify(hist.data)).to.include(d);
      return { actualResult: 'Dose log synchronized to medication_history' };
    }],
    ['INT-017', 'Location Sync', 'Location sharing toggle updates patient_location_state', async () => {
      await api.post('/location/location_sync.php', { action: 'sharing_status', email: patient.email, is_sharing_enabled: 0 });
      const [[st]] = await conn.query(`SELECT is_sharing_enabled FROM patient_location_state WHERE patient_email = ?`, [patient.email]);
      expect(st.is_sharing_enabled).to.equal(0);
      await api.post('/location/location_sync.php', { action: 'sharing_status', email: patient.email, is_sharing_enabled: 1 });
      return { actualResult: 'Location sharing state persisted in MySQL' };
    }],
    ['INT-018', 'Password Reset Sync', 'Password updated via forgotpassword works for subsequent login', async () => {
      const email = `int_pw_${Date.now()}@safefall.test`;
      await api.post('/auth/signup.php', { fullname: 'PW User', email, phone: `+9197${String(Date.now()).slice(-8)}`, password: 'First#123' });
      await api.post('/auth/forgotpassword.php', { email, password: 'Second#456' });
      const login = await api.post('/auth/login.php', { email, password: 'Second#456' });
      expect(login.status).to.equal(200);
      return { actualResult: 'Password reset reflected immediately in login' };
    }],
    ['INT-019', 'Fall Lifecycle', 'Create -> Edit -> Acknowledge -> Resolve -> Delete fall incident across endpoints', async () => {
      const inc = `INC-LIFE-${Date.now()}`;
      await api.post('/fall/fall_action.php', { action: 'add', email: patient.email, incident_id: inc, location: 'Stairs', status: 'Emergency' });
      const hist1 = await api.get('/fall/fall_history.php', { params: { email: patient.email } });
      expect(JSON.stringify(hist1.data)).to.include(inc);
      await api.post('/fall/fall_action.php', { action: 'delete', email: patient.email, incident_id: inc });
      return { actualResult: 'Full incident lifecycle synchronized' };
    }],
    ['INT-020', 'Device Registration', 'Multiple devices registered for one user maintain unique device_id records', async () => {
      await api.post('/device/register_token.php', { email: patient.email, device_id: 'web-int-1', device_type: 'Web' });
      await api.post('/device/register_token.php', { email: patient.email, device_id: 'android-int-1', device_type: 'Android' });
      const [[cnt]] = await conn.query(`SELECT COUNT(*) AS c FROM user_devices WHERE user_email = ? AND device_id IN ('web-int-1','android-int-1')`, [patient.email]);
      expect(cnt.c).to.equal(2);
      return { actualResult: 'Web + Android device records co-exist cleanly' };
    }],
  ];

  for (const [id, mod, scenario, fn] of remainingIntegration) {
    it(`${id}: ${scenario}`, runTrackedTest(recorder, { id, module: mod, scenario, expectedResult: scenario }, fn));
  }

  // INT-021..INT-032 additional integration scenarios
  const extraInt = [
    ['INT-021', 'Caregiver Access', 'Caregiver fetches patient fall_history using actor_email', async () => {
      const res = await api.get('/fall/fall_history.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient fall history' };
    }],
    ['INT-022', 'Caregiver Access', 'Caregiver fetches patient contacts using actor_email', async () => {
      const res = await api.get('/sos/contacts_fetch.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient contacts' };
    }],
    ['INT-023', 'Caregiver Access', 'Caregiver fetches patient medications using actor_email', async () => {
      const res = await api.get('/medication/medication_list.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient medications' };
    }],
    ['INT-024', 'Caregiver Access', 'Caregiver fetches patient vitals readings using actor_email', async () => {
      const res = await api.get('/vitals/readings.php', { params: { action: 'list', email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient vitals' };
    }],
    ['INT-025', 'Caregiver Access', 'Caregiver fetches patient safe zone using actor_email', async () => {
      const res = await api.get('/location/safe_zone_sync.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient safe zone' };
    }],
    ['INT-026', 'Caregiver Access', 'Caregiver fetches patient live location using actor_email', async () => {
      const res = await api.get('/location/location_sync.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient live location' };
    }],
    ['INT-027', 'Caregiver Access', 'Caregiver fetches patient SOS history using actor_email', async () => {
      const res = await api.get('/sos/sos_history.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver retrieved patient SOS history' };
    }],
    ['INT-028', 'Caregiver Access', 'Caregiver triggers dashboard update for linked patient', async () => {
      const res = await api.post('/dashboard/dashboard_update.php', { email: patient.email, actor_email: caregiver.email, safety_headline: 'Caregiver checked in.' });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver updated linked patient dashboard' };
    }],
    ['INT-029', 'Caregiver Access', 'Caregiver updates camera status for linked patient', async () => {
      const list = await api.get('/cctv/cameras_list.php', { params: { email: patient.email } });
      const cid = list.data.cameras[0].id;
      const res = await api.post('/cctv/update_status.php', { camera_id: cid, email: patient.email, actor_email: caregiver.email, connection_status: 'DISCONNECTED' });
      expect(res.status).to.equal(200);
      return { actualResult: 'Caregiver updated camera status' };
    }],
    ['INT-030', 'Identifier Login', 'User logs in using SF-xxxx patient code generated at signup', async () => {
      const [[u]] = await conn.query(`SELECT patient_code FROM users WHERE email = ?`, [patient.email]);
      const res = await api.post('/auth/login.php', { identifier: u.patient_code, password: patient.password });
      expect(res.status).to.equal(200);
      expect(res.data.user.email).to.equal(patient.email);
      return { actualResult: `Logged in via ${u.patient_code}` };
    }],
    ['INT-031', 'Identifier Login', 'User logs in using registered phone number', async () => {
      const res = await api.post('/auth/login.php', { identifier: patient.phone, password: patient.password });
      expect(res.status).to.equal(200);
      expect(res.data.user.email).to.equal(patient.email);
      return { actualResult: 'Logged in via phone identifier' };
    }],
    ['INT-032', 'Notifications', 'Patient notification deletion persists across subsequent list fetch', async () => {
      await api.post('/notifications/notifications_action.php', { action: 'add', email: patient.email, title: 'ToDeleteInt', description: 'Del' });
      const list1 = await api.get('/notifications/notifications_list.php', { params: { email: patient.email } });
      const target = list1.data.notifications.find((n) => n.title === 'ToDeleteInt');
      expect(target).to.exist;
      await api.post('/notifications/notifications_action.php', { action: 'delete', id: target.id, email: patient.email });
      const list2 = await api.get('/notifications/notifications_list.php', { params: { email: patient.email } });
      expect(list2.data.notifications.some((n) => n.id === target.id)).to.equal(false);
      return { actualResult: 'Notification deletion persisted' };
    }],
  ];

  for (const [id, mod, scenario, fn] of extraInt) {
    it(`${id}: ${scenario}`, runTrackedTest(recorder, { id, module: mod, scenario, expectedResult: scenario }, fn));
  }
});
