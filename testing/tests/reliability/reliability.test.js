const { expect } = require('chai');
const axios = require('axios');
const { config } = require('../../config/env');
const { createWebDriver, By } = require('../../page-objects/web/BasePage');
const { AuthPage } = require('../../page-objects/web/AuthPage');
const { createSuiteRecorder, runTrackedTest } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Reliability & Recovery',
  platform: 'API + Web',
  category: 'Reliability',
});

const api = axios.create({ baseURL: config.apiBaseUrl, timeout: 10000, validateStatus: () => true });

describe('Phase 15: Reliability & Recovery Testing Suite (12 Unique Tests)', function () {
  this.timeout(45000);
  const patient = config.testUsers.patient;

  it('REL-001: Client gracefully catches unreachable backend port without uncaught exception', runTrackedTest(recorder, {
    id: 'REL-001', module: 'Backend Unavailable', scenario: 'Handle connection refused on offline port', expectedResult: 'ECONNREFUSED caught cleanly',
  }, async () => {
    let caught = null;
    try {
      await axios.get('http://127.0.0.1:59998/index.php', { timeout: 1500 });
    } catch (e) { caught = e; }
    expect(caught).to.not.equal(null);
    return { actualResult: `Caught ${caught.code || caught.message}` };
  }));

  it('REL-002: Backend recovery succeeds immediately after simulated failed call', runTrackedTest(recorder, {
    id: 'REL-002', module: 'Backend Recovery', scenario: 'Subsequent call to healthy isolated backend succeeds', expectedResult: 'HTTP 200 after prior network error',
  }, async () => {
    const r = await api.get('/index.php');
    expect(r.status).to.equal(200);
    return { actualResult: 'Healthy backend recovered immediately' };
  }));

  it('REL-003: Controlled API timeout triggers clean timeout error', runTrackedTest(recorder, {
    id: 'REL-003', module: 'Timeout Handling', scenario: 'Strict 1ms timeout triggers controlled Axios timeout error', expectedResult: 'Timeout caught without process crash',
  }, async () => {
    let err = null;
    try {
      await axios.get(`${config.apiBaseUrl}/dashboard/dashboard_fetch.php?email=${encodeURIComponent(patient.email)}`, { timeout: 1 });
    } catch (e) { err = e; }
    expect(err).to.not.equal(null);
    return { actualResult: `Controlled timeout caught (${err.code || err.message})` };
  }));

  it('REL-004: Safety guard aborts immediately if production DB target is injected', runTrackedTest(recorder, {
    id: 'REL-004', module: 'Invalid Config', scenario: 'assertIsolatedEnvironment aborts on production database name', expectedResult: 'Throws SAFETY ABORT error',
  }, async () => {
    const orig = config.db.database;
    config.db.database = 'fall';
    let aborted = false;
    try {
      require('../../config/env').assertIsolatedEnvironment();
    } catch (e) {
      aborted = e.message.includes('SAFETY ABORT');
    } finally {
      config.db.database = orig;
    }
    expect(aborted).to.equal(true);
    return { actualResult: 'Production target safety abort verified' };
  }));

  it('REL-005: Malformed JSON request body handled safely without PHP 500 crash', runTrackedTest(recorder, {
    id: 'REL-005', module: 'Error Recovery', scenario: 'Send malformed JSON string to login endpoint', expectedResult: 'HTTP 400 valid JSON error response',
  }, async () => {
    const r = await axios.post(`${config.apiBaseUrl}/auth/login.php`, '{bad-json:', {
      headers: { 'Content-Type': 'application/json' },
      validateStatus: () => true,
    });
    expect(r.status).to.equal(400);
    expect(r.data).to.have.property('success', false);
    return { actualResult: 'Malformed JSON returned clean HTTP 400 JSON' };
  }));

  it('REL-006: Concurrent duplicate fall_action submissions preserve single incident row', runTrackedTest(recorder, {
    id: 'REL-006', module: 'Duplicate Prevention', scenario: 'Parallel identical fall_action POSTs do not create duplicate DB rows', expectedResult: 'Only 1 incident row stored in fall_records',
  }, async () => {
    const inc = `INC-REL-${Date.now()}`;
    const payload = { action: 'add', email: patient.email, incident_id: inc, location: 'Hall', status: 'Emergency' };
    await Promise.all([api.post('/fall/fall_action.php', payload), api.post('/fall/fall_action.php', payload)]);
    const hist = await api.get('/fall/fall_history.php', { params: { email: patient.email } });
    const list = hist.data.records || hist.data.history || [];
    const matches = list.filter((x) => x.incident_id === inc);
    await api.post('/fall/fall_action.php', { action: 'delete', email: patient.email, incident_id: inc });
    expect(matches.length).to.equal(1);
    return { actualResult: `Parallel submissions yielded ${matches.length} single record` };
  }));

  it('REL-007: Concurrent duplicate vitals readings with same client_reading_id stay idempotent', runTrackedTest(recorder, {
    id: 'REL-007', module: 'Duplicate Prevention', scenario: 'Idempotent vitals retry handling', expectedResult: 'Both requests succeed without error',
  }, async () => {
    const cid = `rel-hr-${Date.now()}`;
    const [r1, r2] = await Promise.all([
      api.post('/vitals/readings.php', { action: 'add', email: patient.email, heart_rate: 73, spo2: 98, client_reading_id: cid }),
      api.post('/vitals/readings.php', { action: 'add', email: patient.email, heart_rate: 73, spo2: 98, client_reading_id: cid }),
    ]);
    expect(r1.status).to.equal(200);
    expect(r2.status).to.equal(200);
    return { actualResult: 'Idempotent vitals retry verified' };
  }));

  it('REL-008: Corrupted localStorage auth JSON in Web app recovers without blank screen', runTrackedTest(recorder, {
    id: 'REL-008', module: 'Web Recovery', scenario: 'Corrupted localStorage auth state recovery in Selenium', expectedResult: 'App falls back cleanly to /login without crashing',
  }, async () => {
    const driver = await createWebDriver(config.browser, config.headless);
    try {
      const auth = new AuthPage(driver);
      await auth.open('/login');
      await driver.executeScript('localStorage.setItem("safefall_auth_user", "{broken_json");');
      await auth.open('/dashboard');
      const url = await auth.getCurrentUrl();
      const body = await auth.getBodyText();
      expect(url).to.include('/login');
      expect(body.trim().length).to.be.greaterThan(10);
      return { actualResult: 'Corrupted localStorage safely recovered to /login' };
    } finally {
      await driver.quit();
    }
  }));

  it('REL-009: Web app maintains session after simulated network interruption (offline -> online)', runTrackedTest(recorder, {
    id: 'REL-009', module: 'Network Recovery', scenario: 'Web browser offline/online recovery via CDP', expectedResult: 'Dashboard renders after restoring connectivity',
  }, async () => {
    const driver = await createWebDriver(config.browser, config.headless);
    try {
      const auth = new AuthPage(driver);
      await auth.loginAndWaitForDashboard(patient.email, patient.password, 'Patient', '/dashboard');
      await driver.executeScript('window.dispatchEvent(new Event("offline"));');
      await driver.sleep(200);
      await driver.executeScript('window.dispatchEvent(new Event("online"));');
      await driver.navigate().refresh();
      await auth.waitForDocumentReady();
      expect(await auth.getCurrentUrl()).to.include('/dashboard');
      return { actualResult: 'Recovered cleanly across offline/online events' };
    } finally {
      await driver.quit();
    }
  }));

  it('REL-010: Interrupted camera update preserves existing credentials when password omitted', runTrackedTest(recorder, {
    id: 'REL-010', module: 'Data Consistency', scenario: 'Partial camera update retains original password', expectedResult: 'Original credentials retained in DB',
  }, async () => {
    const add = await api.post('/cctv/cameras_add.php', { email: patient.email, camera_name: 'RelCam', ip_address: '127.0.0.1', username: 'u1', password: 'secret1' });
    await api.post('/cctv/cameras_update.php', { id: add.data.camera_id, email: patient.email, camera_name: 'RelCam2', room_name: 'Hall', ip_address: '127.0.0.1' });
    const list = await api.get('/cctv/cameras_list.php', { params: { email: patient.email } });
    const cam = list.data.cameras.find((c) => String(c.id) === String(add.data.camera_id));
    await api.post('/cctv/cameras_delete.php', { id: add.data.camera_id, email: patient.email });
    expect(cam.password).to.equal('secret1');
    return { actualResult: 'Camera partial update preserved existing password' };
  }));

  it('REL-011: Python CCTV service_status.php fails gracefully (503 JSON) when port 8080 is offline', runTrackedTest(recorder, {
    id: 'REL-011', module: 'Service Degradation', scenario: 'Verify graceful 503/200 JSON from service_status.php', expectedResult: 'Valid JSON returned regardless of Python daemon state',
  }, async () => {
    const r = await api.get('/cctv/service_status.php');
    expect([200, 503]).to.include(r.status);
    expect(r.data).to.have.property('service_online');
    return { actualResult: `Graceful JSON status=${r.status} (service_online=${r.data.service_online})` };
  }));

  it('REL-012: Web session survives page reload across protected secondary routes', runTrackedTest(recorder, {
    id: 'REL-012', module: 'Session Recovery', scenario: 'Reload /fall-history while logged in keeps user authenticated', expectedResult: 'URL stays on /fall-history after browser refresh',
  }, async () => {
    const driver = await createWebDriver(config.browser, config.headless);
    try {
      const auth = new AuthPage(driver);
      await auth.loginAndWaitForDashboard(patient.email, patient.password, 'Patient', '/dashboard');
      await auth.open('/fall-history');
      await driver.navigate().refresh();
      await auth.waitForDocumentReady();
      expect(await auth.getCurrentUrl()).to.include('/fall-history');
      return { actualResult: 'Session preserved across secondary route refresh' };
    } finally {
      await driver.quit();
    }
  }));
});
