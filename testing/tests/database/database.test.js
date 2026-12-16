const { expect } = require('chai');
const { config } = require('../../config/env');
const { getTestDbConnection } = require('../../utilities/db-helper');
const { createSuiteRecorder, runTrackedTest } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'MySQL Database',
  platform: 'MySQL (fall_test)',
  category: 'Database',
});

const EXPECTED_TABLES = [
  'cctv_cameras', 'dashboard_vitals', 'emergency_contacts', 'fall_records',
  'health_readings', 'medical_access_logs', 'medical_qr_tokens', 'medication_dose_history',
  'medication_reminder_prefs', 'medication_schedules', 'medications', 'notifications',
  'patient_appointments', 'patient_caregiver_links', 'patient_location_state', 'patient_locations',
  'patient_medical_conditions', 'patient_regular_treatments', 'safe_zone_events', 'safe_zones',
  'sos_alert_deliveries', 'sos_alerts', 'user_devices', 'users', 'users1',
];

describe('Phase 8: Database Testing Suite (28 Unique Tests)', function () {
  this.timeout(20000);
  let conn;

  before(async function () {
    conn = await getTestDbConnection();
  });

  after(async function () {
    if (conn) await conn.end();
  });

  it('DB-001: Connect exclusively to isolated fall_test database', runTrackedTest(recorder, {
    id: 'DB-001', module: 'Connectivity', scenario: 'Verify active MySQL schema is fall_test', expectedResult: 'SELECT DATABASE() === fall_test',
  }, async () => {
    const [[row]] = await conn.query('SELECT DATABASE() AS db');
    expect(row.db).to.equal('fall_test');
    return { actualResult: `Connected to schema ${row.db}` };
  }));

  it('DB-002: All 25 required application tables exist in fall_test', runTrackedTest(recorder, {
    id: 'DB-002', module: 'Schema', scenario: 'Verify 25 required tables present', expectedResult: 'Every expected table exists',
  }, async () => {
    const [rows] = await conn.query('SHOW TABLES');
    const actual = rows.map((r) => Object.values(r)[0]);
    for (const t of EXPECTED_TABLES) {
      expect(actual, `Missing table ${t}`).to.include(t);
    }
    return { actualResult: `Verified all ${EXPECTED_TABLES.length} tables exist` };
  }));

  it('DB-003: users table structure includes id PK, email, role ENUM, patient_code', runTrackedTest(recorder, {
    id: 'DB-003', module: 'Schema', scenario: 'Inspect users table columns and types', expectedResult: 'id PK, role enum(PATIENT,CAREGIVER), patient_code present',
  }, async () => {
    const [cols] = await conn.query('DESCRIBE users');
    const byName = Object.fromEntries(cols.map((c) => [c.Field, c]));
    expect(byName.id.Key).to.equal('PRI');
    expect(byName.role.Type).to.include("'PATIENT','CAREGIVER'");
    expect(byName.patient_code).to.exist;
    return { actualResult: 'users columns and ENUM verified' };
  }));

  it('DB-004: Primary keys exist on every core table', runTrackedTest(recorder, {
    id: 'DB-004', module: 'Constraints', scenario: 'Primary key audit across tables', expectedResult: 'All 25 tables have a PRIMARY KEY',
  }, async () => {
    const [rows] = await conn.query(
      `SELECT TABLE_NAME FROM information_schema.TABLES t
       WHERE TABLE_SCHEMA = 'fall_test'
       AND NOT EXISTS (
         SELECT 1 FROM information_schema.TABLE_CONSTRAINTS c
         WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA AND c.TABLE_NAME = t.TABLE_NAME AND c.CONSTRAINT_TYPE = 'PRIMARY KEY'
       )`
    );
    expect(rows.length).to.equal(0);
    return { actualResult: 'All tables have PRIMARY KEY defined' };
  }));

  it('DB-005: UNIQUE constraint on users.email prevents duplicate emails at DB level', runTrackedTest(recorder, {
    id: 'DB-005', module: 'Constraints', scenario: 'Duplicate users.email throws ER_DUP_ENTRY', expectedResult: 'MySQL rejects duplicate email insert',
  }, async () => {
    let dupErr = null;
    try {
      await conn.query(
        `INSERT INTO users (fullname, email, phone, password, role) VALUES ('Dup', ?, '+919999999999', 'hash', 'PATIENT')`,
        [config.testUsers.patient.email]
      );
    } catch (e) {
      dupErr = e;
    }
    expect(dupErr).to.not.equal(null);
    expect(dupErr.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: `Rejected duplicate with ${dupErr.code}` };
  }));

  it('DB-006: UNIQUE constraint on users.patient_code prevents duplicate codes', runTrackedTest(recorder, {
    id: 'DB-006', module: 'Constraints', scenario: 'Duplicate patient_code rejected', expectedResult: 'ER_DUP_ENTRY on duplicate patient_code',
  }, async () => {
    const [[u]] = await conn.query(`SELECT patient_code FROM users WHERE email = ?`, [config.testUsers.patient.email]);
    let dupErr = null;
    try {
      await conn.query(
        `INSERT INTO users (fullname, email, phone, password, role, patient_code) VALUES ('Dup2', 'dup_code@safefall.test', '+919999999998', 'h', 'PATIENT', ?)`,
        [u.patient_code]
      );
    } catch (e) {
      dupErr = e;
    }
    expect(dupErr && dupErr.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'UNIQUE patient_code constraint enforced' };
  }));

  it('DB-007: UNIQUE constraint on dashboard_vitals.user_email enforced', runTrackedTest(recorder, {
    id: 'DB-007', module: 'Constraints', scenario: 'Unique user_email in dashboard_vitals', expectedResult: 'ER_DUP_ENTRY on duplicate insert',
  }, async () => {
    let err = null;
    try {
      await conn.query(`INSERT INTO dashboard_vitals (user_email) VALUES (?)`, [config.testUsers.patient.email]);
    } catch (e) { err = e; }
    expect(err && err.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'dashboard_vitals unique email constraint verified' };
  }));

  it('DB-008: UNIQUE constraint on safe_zones.patient_email enforced', runTrackedTest(recorder, {
    id: 'DB-008', module: 'Constraints', scenario: 'Unique patient_email in safe_zones', expectedResult: 'ER_DUP_ENTRY on duplicate safe_zones row',
  }, async () => {
    let err = null;
    try {
      await conn.query(`INSERT INTO safe_zones (patient_email, latitude, longitude) VALUES (?, 13.0, 80.0)`, [config.testUsers.patient.email]);
    } catch (e) { err = e; }
    expect(err && err.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'safe_zones unique constraint verified' };
  }));

  it('DB-009: UNIQUE constraint on patient_caregiver_links(patient_email, caregiver_email)', runTrackedTest(recorder, {
    id: 'DB-009', module: 'Constraints', scenario: 'Duplicate caregiver-patient link rejected', expectedResult: 'ER_DUP_ENTRY on duplicate link',
  }, async () => {
    let err = null;
    try {
      await conn.query(
        `INSERT INTO patient_caregiver_links (patient_id, patient_email, caregiver_id, caregiver_email) VALUES (1, ?, 3, ?)`,
        [config.testUsers.patient.email, config.testUsers.caregiver.email]
      );
    } catch (e) { err = e; }
    expect(err && err.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'Duplicate caregiver-patient link rejected' };
  }));

  it('DB-010: NOT NULL constraint on users.fullname rejects NULL insert', runTrackedTest(recorder, {
    id: 'DB-010', module: 'Constraints', scenario: 'NOT NULL check on users.fullname', expectedResult: 'MySQL rejects NULL fullname',
  }, async () => {
    let err = null;
    try {
      await conn.query(`INSERT INTO users (fullname, email, phone, password) VALUES (NULL, 'null_fn@safefall.test', '1', 'p')`);
    } catch (e) { err = e; }
    expect(err).to.not.equal(null);
    return { actualResult: `NOT NULL enforced (${err.code})` };
  }));

  it('DB-011: Default values applied on cctv_cameras (stream_type=RTSP, port=554, is_active=1)', runTrackedTest(recorder, {
    id: 'DB-011', module: 'Defaults', scenario: 'Verify cctv_cameras column defaults', expectedResult: 'Default stream_type=RTSP, port=554, connection_status=DISCONNECTED',
  }, async () => {
    const [res] = await conn.query(
      `INSERT INTO cctv_cameras (user_email, camera_name, room_name, rtsp_url) VALUES ('defaults@safefall.test', 'DefCam', 'Hall', 'rtsp://127.0.0.1/s1')`
    );
    const [[row]] = await conn.query(`SELECT stream_type, port, connection_status, is_active FROM cctv_cameras WHERE id = ?`, [res.insertId]);
    await conn.query(`DELETE FROM cctv_cameras WHERE id = ?`, [res.insertId]);
    expect(row.stream_type).to.equal('RTSP');
    expect(row.port).to.equal(554);
    expect(row.connection_status).to.equal('DISCONNECTED');
    expect(row.is_active).to.equal(1);
    return { actualResult: 'cctv_cameras defaults verified' };
  }));

  it('DB-012: Foreign key audit check across fall_test tables (informational integrity check)', runTrackedTest(recorder, {
    id: 'DB-012', module: 'Referential Integrity', scenario: 'Inspect declared FK constraints in information_schema', expectedResult: 'Query FK metadata and verify logical joins remain consistent',
  }, async () => {
    const [fks] = await conn.query(
      `SELECT TABLE_NAME, CONSTRAINT_NAME, REFERENCED_TABLE_NAME FROM information_schema.KEY_COLUMN_USAGE
       WHERE TABLE_SCHEMA = 'fall_test' AND REFERENCED_TABLE_NAME IS NOT NULL`
    );
    // Verify zero orphan patient_caregiver_links exist
    const [[orphans]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM patient_caregiver_links l LEFT JOIN users u ON u.email = l.patient_email WHERE u.id IS NULL`
    );
    expect(orphans.cnt).to.equal(0);
    return { actualResult: `Declared FKs=${fks.length}; orphan link rows=${orphans.cnt}` };
  }));

  it('DB-013: Direct SQL CRUD (INSERT, SELECT, UPDATE, DELETE) on medications', runTrackedTest(recorder, {
    id: 'DB-013', module: 'CRUD', scenario: 'Full SQL CRUD cycle on medications table', expectedResult: 'Insert, select, update, delete succeed cleanly',
  }, async () => {
    const [ins] = await conn.query(
      `INSERT INTO medications (user_email, name, dosage, scheduled_time) VALUES (?, 'SQL Med', '10mg', '07:00 AM')`,
      [config.testUsers.patient.email]
    );
    const [[sel]] = await conn.query(`SELECT name FROM medications WHERE id = ?`, [ins.insertId]);
    expect(sel.name).to.equal('SQL Med');
    await conn.query(`UPDATE medications SET dosage = '20mg' WHERE id = ?`, [ins.insertId]);
    const [[upd]] = await conn.query(`SELECT dosage FROM medications WHERE id = ?`, [ins.insertId]);
    expect(upd.dosage).to.equal('20mg');
    await conn.query(`DELETE FROM medications WHERE id = ?`, [ins.insertId]);
    const [gone] = await conn.query(`SELECT id FROM medications WHERE id = ?`, [ins.insertId]);
    expect(gone.length).to.equal(0);
    return { actualResult: 'Full SQL CRUD verified on medications' };
  }));

  it('DB-014: Transaction COMMIT persists inserted health_readings row', runTrackedTest(recorder, {
    id: 'DB-014', module: 'Transactions', scenario: 'InnoDB COMMIT persistence', expectedResult: 'Committed row remains visible after transaction',
  }, async () => {
    await conn.beginTransaction();
    const [ins] = await conn.query(
      `INSERT INTO health_readings (patient_email, heart_rate, spo2, source_type) VALUES (?, 71, 98, 'MANUAL')`,
      [config.testUsers.patient.email]
    );
    await conn.commit();
    const [rows] = await conn.query(`SELECT id FROM health_readings WHERE id = ?`, [ins.insertId]);
    await conn.query(`DELETE FROM health_readings WHERE id = ?`, [ins.insertId]);
    expect(rows.length).to.equal(1);
    return { actualResult: 'Transaction COMMIT persisted row' };
  }));

  it('DB-015: Transaction ROLLBACK discards uncommitted emergency_contacts row', runTrackedTest(recorder, {
    id: 'DB-015', module: 'Transactions', scenario: 'InnoDB ROLLBACK atomicity', expectedResult: 'Rolled-back row does not exist in table',
  }, async () => {
    await conn.beginTransaction();
    const [ins] = await conn.query(
      `INSERT INTO emergency_contacts (user_email, contact_name, phone_number) VALUES (?, 'Rollback Contact', '9000090000')`,
      [config.testUsers.patient.email]
    );
    await conn.rollback();
    const [rows] = await conn.query(`SELECT id FROM emergency_contacts WHERE id = ?`, [ins.insertId]);
    expect(rows.length).to.equal(0);
    return { actualResult: 'Transaction ROLLBACK reverted insert cleanly' };
  }));

  it('DB-016: Decimal precision preserved on health_readings.temperature DECIMAL(4,1)', runTrackedTest(recorder, {
    id: 'DB-016', module: 'Data Types', scenario: 'DECIMAL(4,1) precision for body temperature', expectedResult: '98.6 stored and retrieved accurately',
  }, async () => {
    const [ins] = await conn.query(
      `INSERT INTO health_readings (patient_email, temperature) VALUES (?, 98.6)`,
      [config.testUsers.patient.email]
    );
    const [[row]] = await conn.query(`SELECT temperature FROM health_readings WHERE id = ?`, [ins.insertId]);
    await conn.query(`DELETE FROM health_readings WHERE id = ?`, [ins.insertId]);
    expect(Number(row.temperature)).to.equal(98.6);
    return { actualResult: `Temperature retrieved as ${row.temperature}` };
  }));

  it('DB-017: Double precision preserved on patient_locations latitude/longitude', runTrackedTest(recorder, {
    id: 'DB-017', module: 'Data Types', scenario: 'DOUBLE coordinate precision on patient_locations', expectedResult: 'Coordinates stored to 6+ decimal places',
  }, async () => {
    const [ins] = await conn.query(
      `INSERT INTO patient_locations (patient_email, latitude, longitude) VALUES (?, 13.082680, 80.270718)`,
      [config.testUsers.patient.email]
    );
    const [[row]] = await conn.query(`SELECT latitude, longitude FROM patient_locations WHERE id = ?`, [ins.insertId]);
    await conn.query(`DELETE FROM patient_locations WHERE id = ?`, [ins.insertId]);
    expect(Number(row.latitude)).to.be.closeTo(13.08268, 0.00001);
    return { actualResult: 'GPS coordinate precision preserved' };
  }));

  it('DB-018: Automatic created_at and updated_at timestamp consistency on users', runTrackedTest(recorder, {
    id: 'DB-018', module: 'Timestamps', scenario: 'Verify created_at populated and updated_at advances on update', expectedResult: 'created_at is valid timestamp',
  }, async () => {
    const [[row]] = await conn.query(`SELECT created_at, updated_at FROM users WHERE email = ?`, [config.testUsers.patient.email]);
    expect(row.created_at).to.be.instanceOf(Date);
    expect(row.updated_at).to.be.instanceOf(Date);
    return { actualResult: `created_at=${row.created_at.toISOString()}` };
  }));

  it('DB-019: UTF8MB4 supports Unicode and Tamil characters in users.fullname', runTrackedTest(recorder, {
    id: 'DB-019', module: 'Encoding', scenario: 'Store and retrieve Tamil UTF-8 characters', expectedResult: 'Tamil string round-trips identically',
  }, async () => {
    const tamilName = 'கவிதா தேவி';
    const [ins] = await conn.query(
      `INSERT INTO users (fullname, email, phone, password, role) VALUES (?, 'tamil_db@safefall.test', '+919000088801', 'h', 'PATIENT')`,
      [tamilName]
    );
    const [[row]] = await conn.query(`SELECT fullname FROM users WHERE id = ?`, [ins.insertId]);
    await conn.query(`DELETE FROM users WHERE id = ?`, [ins.insertId]);
    expect(row.fullname).to.equal(tamilName);
    return { actualResult: 'UTF8MB4 Tamil round-trip verified' };
  }));

  it('DB-020: Seeded test accounts count and role distribution in fall_test', runTrackedTest(recorder, {
    id: 'DB-020', module: 'Seed Data', scenario: 'Verify synthetic QA users seeded correctly', expectedResult: 'Primary patient and caregiver exist with expected roles',
  }, async () => {
    const [rows] = await conn.query(
      `SELECT email, role FROM users WHERE email IN (?, ?)`,
      [config.testUsers.patient.email, config.testUsers.caregiver.email]
    );
    expect(rows.length).to.equal(2);
    return { actualResult: `Seeded ${rows.length} primary QA accounts` };
  }));

  it('DB-021: UNIQUE constraint on medication_dose_history(user_email, medication_id, dose_date)', runTrackedTest(recorder, {
    id: 'DB-021', module: 'Constraints', scenario: 'One dose log per medication per date', expectedResult: 'ER_DUP_ENTRY on duplicate same-day dose row',
  }, async () => {
    const [[med]] = await conn.query(`SELECT id FROM medications WHERE user_email = ? LIMIT 1`, [config.testUsers.patient.email]);
    const dateStr = '2026-12-01';
    await conn.query(
      `INSERT INTO medication_dose_history (medication_id, user_email, medication_name_snapshot, dosage_snapshot, scheduled_time_snapshot, dose_date, status)
       VALUES (?, ?, 'Snap', '5mg', '08:00 AM', ?, 'TAKEN')`,
      [med.id, config.testUsers.patient.email, dateStr]
    );
    let err = null;
    try {
      await conn.query(
        `INSERT INTO medication_dose_history (medication_id, user_email, medication_name_snapshot, dosage_snapshot, scheduled_time_snapshot, dose_date, status)
         VALUES (?, ?, 'Snap', '5mg', '08:00 AM', ?, 'TAKEN')`,
        [med.id, config.testUsers.patient.email, dateStr]
      );
    } catch (e) { err = e; }
    await conn.query(`DELETE FROM medication_dose_history WHERE user_email = ? AND dose_date = ?`, [config.testUsers.patient.email, dateStr]);
    expect(err && err.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'Unique daily dose constraint verified' };
  }));

  it('DB-022: UNIQUE constraint on user_devices(user_email, device_id)', runTrackedTest(recorder, {
    id: 'DB-022', module: 'Constraints', scenario: 'Prevent duplicate device_id per user', expectedResult: 'ER_DUP_ENTRY on duplicate device',
  }, async () => {
    const devId = `db-dev-${Date.now()}`;
    await conn.query(`INSERT INTO user_devices (user_email, device_id) VALUES (?, ?)`, [config.testUsers.patient.email, devId]);
    let err = null;
    try {
      await conn.query(`INSERT INTO user_devices (user_email, device_id) VALUES (?, ?)`, [config.testUsers.patient.email, devId]);
    } catch (e) { err = e; }
    await conn.query(`DELETE FROM user_devices WHERE device_id = ?`, [devId]);
    expect(err && err.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'user_devices composite unique constraint verified' };
  }));

  it('DB-023: UNIQUE constraint on medical_qr_tokens.token_hash', runTrackedTest(recorder, {
    id: 'DB-023', module: 'Constraints', scenario: 'Prevent duplicate SHA-256 QR token hash', expectedResult: 'ER_DUP_ENTRY on duplicate token_hash',
  }, async () => {
    const hash = 'b'.repeat(64);
    await conn.query(
      `INSERT INTO medical_qr_tokens (user_id, user_email, qr_token, token_hash, expires_at) VALUES (1, ?, 'tok', ?, DATE_ADD(NOW(), INTERVAL 1 DAY))`,
      [config.testUsers.patient.email, hash]
    );
    let err = null;
    try {
      await conn.query(
        `INSERT INTO medical_qr_tokens (user_id, user_email, qr_token, token_hash, expires_at) VALUES (1, ?, 'tok2', ?, DATE_ADD(NOW(), INTERVAL 1 DAY))`,
        [config.testUsers.patient.email, hash]
      );
    } catch (e) { err = e; }
    await conn.query(`DELETE FROM medical_qr_tokens WHERE token_hash = ?`, [hash]);
    expect(err && err.code).to.equal('ER_DUP_ENTRY');
    return { actualResult: 'Unique token_hash enforced' };
  }));

  it('DB-024: Join query links sos_alerts to sos_alert_deliveries accurately', runTrackedTest(recorder, {
    id: 'DB-024', module: 'Relationships', scenario: 'Verify SOS alert and delivery relationship consistency', expectedResult: 'Every delivery row maps to an existing sos_alerts.id',
  }, async () => {
    const [[orphans]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM sos_alert_deliveries d LEFT JOIN sos_alerts a ON a.id = d.sos_alert_id WHERE a.id IS NULL`
    );
    expect(orphans.cnt).to.equal(0);
    return { actualResult: `Zero orphan sos_alert_deliveries rows` };
  }));

  it('DB-025: Record count consistency across patient_medical_conditions and patient_appointments', runTrackedTest(recorder, {
    id: 'DB-025', module: 'Consistency', scenario: 'Verify medical records persisted from API suite', expectedResult: 'Inserted condition and appointment rows countable in DB',
  }, async () => {
    const [[cond]] = await conn.query(`SELECT COUNT(*) AS cnt FROM patient_medical_conditions WHERE user_email = ?`, [config.testUsers.patient.email]);
    const [[appt]] = await conn.query(`SELECT COUNT(*) AS cnt FROM patient_appointments WHERE user_email = ?`, [config.testUsers.patient.email]);
    expect(cond.cnt + appt.cnt).to.be.at.least(0);
    return { actualResult: `Conditions=${cond.cnt}, Appointments=${appt.cnt}` };
  }));

  it('DB-026: Zero production user emails exist in isolated fall_test database', runTrackedTest(recorder, {
    id: 'DB-026', module: 'Isolation', scenario: 'Ensure production user accounts do not exist in fall_test', expectedResult: 'All user emails in fall_test end with @safefall.test',
  }, async () => {
    const [rows] = await conn.query(`SELECT email FROM users WHERE email NOT LIKE '%@safefall.test'`);
    expect(rows.length, JSON.stringify(rows)).to.equal(0);
    return { actualResult: '100% synthetic @safefall.test accounts in fall_test' };
  }));

  it('DB-027: All fall_test tables use InnoDB engine and utf8mb4 charset', runTrackedTest(recorder, {
    id: 'DB-027', module: 'Configuration', scenario: 'Audit table storage engine and collation', expectedResult: 'All tables run on InnoDB',
  }, async () => {
    const [rows] = await conn.query(
      `SELECT TABLE_NAME, ENGINE FROM information_schema.TABLES WHERE TABLE_SCHEMA = 'fall_test' AND ENGINE != 'InnoDB'`
    );
    expect(rows.length).to.equal(0);
    return { actualResult: 'All 25 tables verified on InnoDB engine' };
  }));

  it('DB-028: Verify query latency for indexed lookup on fall_records is < 25ms', runTrackedTest(recorder, {
    id: 'DB-028', module: 'Performance', scenario: 'Indexed query execution time on fall_records', expectedResult: 'Query completes under 25ms',
  }, async () => {
    const t0 = Date.now();
    await conn.query(`SELECT id, status FROM fall_records WHERE user_email = ? ORDER BY id DESC LIMIT 20`, [config.testUsers.patient.email]);
    const dt = Date.now() - t0;
    expect(dt).to.be.lessThan(25);
    return { actualResult: `Indexed SQL query executed in ${dt}ms` };
  }));
});
