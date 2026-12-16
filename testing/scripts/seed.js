const axios = require('axios');
const fs = require('fs');
const path = require('path');
const { config, assertIsolatedEnvironment } = require('../config/env');
const { getTestDbConnection } = require('../utilities/db-helper');

const ALL_TABLES = [
  'cctv_cameras',
  'dashboard_vitals',
  'emergency_contacts',
  'fall_records',
  'health_readings',
  'medical_access_logs',
  'medical_qr_tokens',
  'medication_dose_history',
  'medication_reminder_prefs',
  'medication_schedules',
  'medications',
  'notifications',
  'patient_appointments',
  'patient_caregiver_links',
  'patient_location_state',
  'patient_locations',
  'patient_medical_conditions',
  'patient_regular_treatments',
  'safe_zone_events',
  'safe_zones',
  'sos_alert_deliveries',
  'sos_alerts',
  'user_devices',
  'users',
  'users1',
];

async function truncateAllTables(conn) {
  await conn.query('SET FOREIGN_KEY_CHECKS = 0');
  for (const tbl of ALL_TABLES) {
    try {
      await conn.query(`TRUNCATE TABLE \`${tbl}\``);
    } catch {
      // Ignore if table doesn't exist
    }
  }
  await conn.query('SET FOREIGN_KEY_CHECKS = 1');
}

async function seedTestData() {
  assertIsolatedEnvironment();
  const conn = await getTestDbConnection();
  try {
    await truncateAllTables(conn);

    // Use isolated backend signup API when available so password_hash + patient_code match PHP runtime;
    // fallback to direct SQL if backend isn't booted yet.
    let backendOnline = false;
    try {
      const idx = await axios.get(`${config.apiBaseUrl}/index.php`, { timeout: 2000 });
      backendOnline = idx.status === 200;
    } catch {
      backendOnline = false;
    }

    const usersToCreate = [
      config.testUsers.patient,
      config.testUsers.patientSecondary,
      config.testUsers.caregiver,
      config.testUsers.unlinkedCaregiver,
      config.testUsers.admin,
    ];

    if (backendOnline) {
      for (const u of usersToCreate) {
        await axios.post(`${config.apiBaseUrl}/auth/signup.php`, {
          fullname: u.fullname,
          email: u.email,
          phone: u.phone,
          password: u.password,
          role: u.role,
        });
      }
      // Link primary caregiver -> primary patient
      await axios.post(`${config.apiBaseUrl}/care/link_patient.php`, {
        action: 'link',
        email: config.testUsers.caregiver.email,
        patient_identifier: config.testUsers.patient.email,
        relationship: 'Primary Family Caregiver',
      });
    } else {
      // Direct SQL seed with PHP-compatible bcrypt-like or test password fallback
      // Wait: PHP password_verify accepts $2y$10$ hashes; run php.exe or insert known $2y$10$ hash
      const { execSync } = require('child_process');
      const phpExe = fs.existsSync('C:\\xampp1\\php\\php.exe') ? 'C:\\xampp1\\php\\php.exe' : 'php';
      for (let i = 0; i < usersToCreate.length; i++) {
        const u = usersToCreate[i];
        const hash = execSync(`"${phpExe}" -r "echo password_hash('${u.password}', PASSWORD_DEFAULT);"`).toString().trim();
        const [res] = await conn.query(
          `INSERT INTO users (fullname, email, phone, password, role, relationship_label, blood_group, medical_qr_consent)
           VALUES (?, ?, ?, ?, ?, ?, 'O+', 1)`,
          [u.fullname, u.email, u.phone, hash, u.role, u.role === 'CAREGIVER' ? 'Primary Family Caregiver' : '']
        );
        const code = `SF-${1000 + res.insertId}`;
        await conn.query(`UPDATE users SET patient_code = ? WHERE id = ?`, [code, res.insertId]);
      }
      const [[pRow]] = await conn.query(`SELECT id FROM users WHERE email = ?`, [config.testUsers.patient.email]);
      const [[cRow]] = await conn.query(`SELECT id FROM users WHERE email = ?`, [config.testUsers.caregiver.email]);
      await conn.query(
        `INSERT INTO patient_caregiver_links (patient_id, patient_email, caregiver_id, caregiver_email, relationship, status)
         VALUES (?, ?, ?, ?, 'Primary Family Caregiver', 'ACTIVE')`,
        [pRow.id, config.testUsers.patient.email, cRow.id, config.testUsers.caregiver.email]
      );
    }

    const pEmail = config.testUsers.patient.email;

    // Seed profile details
    await conn.query(
      `UPDATE users SET age = 72, gender = 'Female', dob = '1954-05-12', home_address = '101 Synthetic QA Lane, Test City',
       height = 162, weight = 64, blood_group = 'O+', medical_conditions = 'Mild Hypertension',
       allergies = 'Penicillin', emergency_medical_info = 'Synthetic test medical record', medical_qr_consent = 1
       WHERE email = ?`,
      [pEmail]
    );

    // Seed dashboard vitals
    await conn.query(
      `INSERT INTO dashboard_vitals (user_email, safety_status, safety_headline, safety_subtext, monitoring_active, connected_device, heart_rate, heart_rate_status, heart_rate_time, blood_oxygen, blood_oxygen_status, bp_systolic, bp_diastolic, temperature, vitals_source)
       VALUES (?, 'Safe', 'All is well at home.', 'Isolated QA Monitoring Active.', 1, 'QA Smart Watch', '74', 'Normal', 'Just now', '98', 'Normal', '120', '78', '98.4', 'MANUAL')`,
      [pEmail]
    );

    // Seed health readings (baseline 12h ago so newly recorded test readings sort as latest)
    await conn.query(
      `INSERT INTO health_readings (patient_email, heart_rate, spo2, bp_systolic, bp_diastolic, temperature, source_type, device_name, notes, client_reading_id, recorded_at)
       VALUES (?, 74, 98, 120, 78, 36.9, 'MANUAL', 'QA Pulse Oximeter', 'Seed baseline reading', 'qa-seed-hr-1', DATE_SUB(NOW(), INTERVAL 12 HOUR))`,
      [pEmail]
    );

    // Seed emergency contacts
    await conn.query(
      `INSERT INTO emergency_contacts (user_email, contact_name, country_code, phone_number, relationship, is_primary, share_location)
       VALUES (?, 'QA Contact Primary', '+91', '9000000201', 'Daughter', 1, 1),
              (?, 'QA Contact Secondary', '+91', '9000000202', 'Neighbor', 0, 1)`,
      [pEmail, pEmail]
    );

    // Seed medications
    await conn.query(
      `INSERT INTO medications (user_email, name, dosage, tablet_count, scheduled_time, start_date, frequency, selected_days, instructions, reminder_enabled, is_active)
       VALUES (?, 'Amlodipine QA', '5mg', '1 tablet', '08:00 AM', CURDATE(), 'DAILY', '1,2,3,4,5,6,7', 'After breakfast', 1, 1),
              (?, 'Metformin QA', '500mg', '1 tablet', '08:00 PM', CURDATE(), 'DAILY', '1,2,3,4,5,6,7', 'After dinner', 1, 1)`,
      [pEmail, pEmail]
    );

    // Seed CCTV camera (local synthetic stream URL, never real camera)
    await conn.query(
      `INSERT INTO cctv_cameras (user_email, camera_name, room_name, description, rtsp_url, stream_type, connection_status, ip_address, port, username, password, is_active)
       VALUES (?, 'QA Living Room Cam', 'Living room', 'Synthetic test camera record', 'rtsp://qauser:qapass@127.0.0.1:8554/stream1', 'RTSP', 'DISCONNECTED', '127.0.0.1', 8554, 'qauser', 'qapass', 1)`,
      [pEmail]
    );

    // Seed fall record
    await conn.query(
      `INSERT INTO fall_records (incident_id, user_email, person_name, event_time, location, status, details, detection_result, notification_status, is_red_dot, source_type)
       VALUES ('INC-QA-SEED-001', ?, 'QA Patient One', NOW(), 'Living room', 'Resolved', 'Synthetic seed fall incident for QA', 'Confirmed Fall (92%)', 'DISPATCHED', 0, 'CCTV_CAMERA')`,
      [pEmail]
    );

    // Seed safe zone & location
    await conn.query(
      `INSERT INTO safe_zones (patient_email, caregiver_email, zone_name, latitude, longitude, radius_meters, is_enabled, place_name, formatted_address)
       VALUES (?, ?, 'QA Home Zone', 13.0827, 80.2707, 250, 1, 'QA Home', '101 Synthetic QA Lane')`,
      [pEmail, config.testUsers.caregiver.email]
    );
    await conn.query(
      `INSERT INTO patient_locations (patient_email, latitude, longitude, accuracy_meters, address_text, city, state, country, recorded_epoch_ms, is_sharing_enabled)
       VALUES (?, 13.0827, 80.2707, 10, '101 Synthetic QA Lane', 'Test City', 'TN', 'India', ?, 1)`,
      [pEmail, Date.now()]
    );

    // Seed notifications
    await conn.query(
      `INSERT INTO notifications (user_email, title, description, time_text, tag_text, tag_type, priority, category, is_read)
       VALUES (?, 'QA System Initialized', 'Synthetic notification fixture seeded.', '09:00 AM', 'System', 'SAFE', 'NORMAL', 'GENERAL', 0)`,
      [pEmail]
    );

    console.log('[seed] Synthetic QA data seeded into fall_test successfully.');
  } finally {
    await conn.end();
  }
}

if (require.main === module) {
  seedTestData()
    .then(() => process.exit(0))
    .catch((err) => {
      console.error('[seed] Failed:', err);
      process.exit(1);
    });
}

module.exports = { seedTestData, truncateAllTables };
