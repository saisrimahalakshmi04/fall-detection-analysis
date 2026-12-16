const { expect } = require('chai');
const axios = require('axios');
const { config } = require('../../config/env');
const { getTestDbConnection } = require('../../utilities/db-helper');
const { createSuiteRecorder, runTrackedTest } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Authentication & Authorization',
  platform: 'PHP REST API + MySQL',
  category: 'Authentication',
});

const api = axios.create({ baseURL: config.apiBaseUrl, timeout: 10000, validateStatus: () => true });

describe('Phase 11: Authentication & Authorization Testing Suite (24 Unique Tests)', function () {
  this.timeout(25000);

  const patient = config.testUsers.patient;
  const patient2 = config.testUsers.patientSecondary;
  const caregiver = config.testUsers.caregiver;
  const unlinkedCg = config.testUsers.unlinkedCaregiver;

  const cases = [
    ['AUTH-001', 'Login', 'Valid patient credentials succeed with PATIENT role', async () => {
      const r = await api.post('/auth/login.php', { email: patient.email, password: patient.password, expected_role: 'PATIENT' });
      expect(r.status).to.equal(200);
      expect(r.data.user.role).to.equal('PATIENT');
    }],
    ['AUTH-002', 'Login', 'Valid caregiver credentials succeed with CAREGIVER role', async () => {
      const r = await api.post('/auth/login.php', { email: caregiver.email, password: caregiver.password, expected_role: 'CAREGIVER' });
      expect(r.status).to.equal(200);
      expect(r.data.user.role).to.equal('CAREGIVER');
    }],
    ['AUTH-003', 'Role Enforcement', 'Caregiver logging into Patient screen blocked with HTTP 403', async () => {
      const r = await api.post('/auth/login.php', { email: caregiver.email, password: caregiver.password, expected_role: 'PATIENT' });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-004', 'Role Enforcement', 'Patient logging into Caregiver screen blocked with HTTP 403', async () => {
      const r = await api.post('/auth/login.php', { email: patient.email, password: patient.password, expected_role: 'CAREGIVER' });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-005', 'Credentials', 'Invalid password returns HTTP 401 without leaking stored hash', async () => {
      const r = await api.post('/auth/login.php', { email: patient.email, password: 'WrongPassword!' });
      expect(r.status).to.equal(401);
      expect(JSON.stringify(r.data)).to.not.include('$2y$');
    }],
    ['AUTH-006', 'Credentials', 'Empty credentials return HTTP 400', async () => {
      const r = await api.post('/auth/login.php', { email: '', password: '' });
      expect(r.status).to.equal(400);
    }],
    ['AUTH-007', 'Password Hashing', 'Passwords stored in users table use bcrypt ($2y$)', async () => {
      const conn = await getTestDbConnection();
      const [[row]] = await conn.query('SELECT password FROM users WHERE email = ?', [patient.email]);
      await conn.end();
      expect(row.password.startsWith('$2y$')).to.equal(true);
    }],
    ['AUTH-008', 'Registration', 'Role defaults to PATIENT when omitted or unknown', async () => {
      const email = `auth_def_${Date.now()}@safefall.test`;
      const r = await api.post('/auth/signup.php', { fullname: 'Def Role', email, phone: `+9191${String(Date.now()).slice(-8)}`, password: 'Password#1', role: 'SUPERADMIN' });
      expect(r.status).to.equal(200);
      expect(r.data.user.role).to.equal('PATIENT');
    }],
    ['AUTH-009', 'Authorization', 'Patient accessing another patient dashboard via actor_email returns HTTP 403', async () => {
      const r = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient2.email, actor_email: patient.email } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-010', 'Authorization', 'Unlinked caregiver accessing patient dashboard returns HTTP 403', async () => {
      const r = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient.email, actor_email: unlinkedCg.email } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-011', 'Authorization', 'Linked caregiver accessing patient dashboard returns HTTP 200', async () => {
      const r = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient.email, actor_email: caregiver.email } });
      expect(r.status).to.equal(200);
    }],
    ['AUTH-012', 'Authorization', 'Unlinked caregiver accessing patient fall_history returns HTTP 403', async () => {
      const r = await api.get('/fall/fall_history.php', { params: { email: patient.email, actor_email: unlinkedCg.email } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-013', 'Authorization', 'Unlinked caregiver accessing patient medications returns HTTP 403', async () => {
      const r = await api.get('/medication/medication_list.php', { params: { email: patient.email, actor_email: unlinkedCg.email } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-014', 'Authorization', 'Unlinked caregiver accessing patient vitals returns HTTP 403', async () => {
      const r = await api.get('/vitals/readings.php', { params: { action: 'list', email: patient.email, actor_email: unlinkedCg.email } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-015', 'Authorization', 'Unlinked caregiver accessing patient medical records returns HTTP 403', async () => {
      const r = await api.get('/medical/patient_medical_records.php', { params: { action: 'fetch', email: patient.email, actor_email: unlinkedCg.email } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-016', 'Authorization', 'Unknown actor_email rejected with HTTP 403', async () => {
      const r = await api.get('/profile/profile_fetch.php', { params: { email: patient.email, actor_email: 'ghost@safefall.test' } });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-017', 'Medical QR Auth', 'Caregiver cannot issue Medical QR token (HTTP 403)', async () => {
      const r = await api.post('/medical/medical_qr_token.php', { action: 'generate', email: caregiver.email });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-018', 'Medical QR Auth', 'Caregiver cannot manage patient Medical QR token via actor_email (HTTP 403)', async () => {
      const r = await api.post('/medical/medical_qr_token.php', { action: 'fetch', email: patient.email, actor_email: caregiver.email });
      expect(r.status).to.equal(403);
    }],
    ['AUTH-019', 'Medical QR Auth', 'Patient cannot scan Medical QR code (HTTP 403)', async () => {
      const gen = await api.post('/medical/medical_qr_token.php', { action: 'generate', email: patient.email });
      const scan = await api.post('/medical/scan_medical_qr.php', { caregiver_email: patient.email, qr_token: gen.data.token.qr_token });
      expect(scan.status).to.equal(403);
    }],
    ['AUTH-020', 'Medical QR Auth', 'Unlinked caregiver cannot scan patient Medical QR code (HTTP 403)', async () => {
      const gen = await api.post('/medical/medical_qr_token.php', { action: 'generate', email: patient.email });
      const scan = await api.post('/medical/scan_medical_qr.php', { caregiver_email: unlinkedCg.email, qr_token: gen.data.token.qr_token });
      expect(scan.status).to.equal(403);
    }],
    ['AUTH-021', 'Medical QR Auth', 'Scan without caregiver authentication returns HTTP 401', async () => {
      const scan = await api.post('/medical/scan_medical_qr.php', { caregiver_email: '', qr_token: 'abc' });
      expect(scan.status).to.equal(401);
    }],
    ['AUTH-022', 'Medical QR Auth', 'Expired Medical QR token returns HTTP 410 Gone', async () => {
      const gen = await api.post('/medical/medical_qr_token.php', { action: 'generate', email: patient.email });
      const conn = await getTestDbConnection();
      await conn.query('UPDATE medical_qr_tokens SET expires_at = DATE_SUB(NOW(), INTERVAL 1 DAY) WHERE qr_token = ?', [gen.data.token.qr_token]);
      await conn.end();
      const scan = await api.post('/medical/scan_medical_qr.php', { caregiver_email: caregiver.email, qr_token: gen.data.token.qr_token });
      expect(scan.status).to.equal(410);
    }],
    ['AUTH-023', 'Link Removal', 'Unlinking caregiver revokes subsequent access to patient records (HTTP 403)', async () => {
      const tempCg = `auth_cg_${Date.now()}@safefall.test`;
      await api.post('/auth/signup.php', { fullname: 'Temp CG', email: tempCg, phone: `+9192${String(Date.now()).slice(-8)}`, password: 'Password#1', role: 'CAREGIVER', patient_identifier: patient.email });
      const ok = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient.email, actor_email: tempCg } });
      expect(ok.status).to.equal(200);
      await api.post('/care/link_patient.php', { action: 'unlink', caregiver_email: tempCg, patient_email: patient.email });
      const denied = await api.get('/dashboard/dashboard_fetch.php', { params: { email: patient.email, actor_email: tempCg } });
      expect(denied.status).to.equal(403);
    }],
    ['AUTH-024', 'Credential Masking', 'Login API response never includes password hash', async () => {
      const r = await api.post('/auth/login.php', { email: patient.email, password: patient.password });
      expect(r.status).to.equal(200);
      expect(r.data.user).to.not.have.property('password');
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
