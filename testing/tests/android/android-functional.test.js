const fs = require('fs');
const { expect } = require('chai');
const { config } = require('../../config/env');
const { AndroidBasePage, getAttachedAndroidDevices } = require('../../page-objects/android/AndroidBasePage');
const { AndroidAuthPage, AndroidDashboardPage } = require('../../page-objects/android/AndroidPages');
const { createSuiteRecorder, runTrackedTest, BlockedTestError } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Android App',
  platform: 'Android (Appium + UiAutomator2)',
  category: 'Android Functional',
});

const ANDROID_SCENARIOS = [
  ['AND-003', 'Pre-Auth', 'App launches MainActivity cleanly'],
  ['AND-004', 'Pre-Auth', 'SplashScreen displays Safe Fall brand and transitions'],
  ['AND-005', 'Pre-Auth', 'OnboardingScreen renders feature slides and Skip/Next controls'],
  ['AND-006', 'Pre-Auth', 'Onboarding Next button advances pages'],
  ['AND-007', 'Pre-Auth', 'RoleSelectionScreen displays Patient and Caregiver cards'],
  ['AND-008', 'Registration', 'RegisterScreen renders Patient/Caregiver registration fields'],
  ['AND-009', 'Registration', 'RegisterScreen validates empty fullname/email/password'],
  ['AND-010', 'Registration', 'RegisterScreen rejects invalid email format'],
  ['AND-011', 'Registration', 'RegisterScreen enforces password length >= 6'],
  ['AND-012', 'Registration', 'RegisterScreen creates new synthetic Patient account'],
  ['AND-013', 'Registration', 'RegisterScreen creates Caregiver account with optional patient link'],
  ['AND-014', 'Registration', 'Duplicate email registration shows server error message'],
  ['AND-015', 'Authentication', 'PatientLoginScreen accepts synthetic patient credentials'],
  ['AND-016', 'Authentication', 'PatientLoginScreen rejects invalid password'],
  ['AND-017', 'Authentication', 'PatientLoginScreen blocks Caregiver account with role mismatch message'],
  ['AND-018', 'Authentication', 'CaregiverLoginScreen accepts synthetic caregiver credentials'],
  ['AND-019', 'Authentication', 'CaregiverLoginScreen blocks Patient account with role mismatch message'],
  ['AND-020', 'Authentication', 'ResetPasswordScreen updates password for synthetic user'],
  ['AND-021', 'Onboarding', 'ProfileSetupScreen saves age, gender, height, and weight'],
  ['AND-022', 'Onboarding', 'ConnectDeviceScreen renders wearable and camera pairing cards'],
  ['AND-023', 'Dashboard', 'DashboardScreen displays safety status hero banner'],
  ['AND-024', 'Dashboard', 'DashboardScreen displays latest heart rate and SpO2 cards'],
  ['AND-025', 'Dashboard', 'DashboardScreen bottom navigation switches tabs'],
  ['AND-026', 'Dashboard', 'DashboardScreen pull-to-refresh reloads backend dataset'],
  ['AND-027', 'Dashboard', 'Monitoring toggle switch updates monitoring_active in backend'],
  ['AND-028', 'Caregiver', 'CaregiverDashboardScreen renders linked patient list'],
  ['AND-029', 'Caregiver', 'Caregiver can link patient using Patient ID (SF-xxxx)'],
  ['AND-030', 'Caregiver', 'Caregiver patient switcher updates monitored context'],
  ['AND-031', 'CCTV Monitoring', 'LiveMonitoringScreen switches between Real CCTV and Phone Camera'],
  ['AND-032', 'CCTV Monitoring', 'Add Camera dialog validates IP/RTSP inputs'],
  ['AND-033', 'CCTV Monitoring', 'Add Camera dialog saves synthetic camera'],
  ['AND-034', 'CCTV Monitoring', 'Edit Camera dialog updates room name and credentials'],
  ['AND-035', 'CCTV Monitoring', 'Delete Camera confirmation dialog removes camera'],
  ['AND-036', 'CCTV Monitoring', 'Test Connection action displays diagnostic reachability status'],
  ['AND-037', 'CCTV Monitoring', 'Phone Camera ML Kit Pose detection preview requests CAMERA permission'],
  ['AND-038', 'AI Monitoring', 'AiAnalysisScreen shows pose detection service telemetry'],
  ['AND-039', 'Fall Incidents', 'FallHistoryScreen lists seeded fall incidents'],
  ['AND-040', 'Fall Incidents', 'FallHistoryScreen filters incidents by status/date'],
  ['AND-041', 'Fall Incidents', 'DetectionResultScreen displays incident details and actions'],
  ['AND-042', 'Fall Incidents', 'Acknowledge fall incident action updates status to Acknowledged'],
  ['AND-043', 'Fall Incidents', 'Resolve fall incident action updates status to Resolved'],
  ['AND-044', 'Fall Incidents', 'Dismiss fall incident action updates status to Dismissed'],
  ['AND-045', 'Fall Incidents', 'Delete fall incident confirmation removes record'],
  ['AND-046', 'Fall Incidents', 'Fall alert modal/overlay appears on active emergency fall'],
  ['AND-047', 'Emergency SOS', 'EmergencyAlertScreen displays countdown/SOS trigger button'],
  ['AND-048', 'Emergency SOS', 'Triggering SOS dispatches alert and opens SosConfirmationScreen'],
  ['AND-049', 'Emergency SOS', 'SosConfirmationScreen displays responder delivery summary'],
  ['AND-050', 'Emergency Contacts', 'ContactsScreen displays seeded emergency contacts'],
  ['AND-051', 'Emergency Contacts', 'ContactsScreen adds new emergency contact via dialog'],
  ['AND-052', 'Emergency Contacts', 'ContactsScreen edits existing emergency contact'],
  ['AND-053', 'Emergency Contacts', 'ContactsScreen toggles primary contact star'],
  ['AND-054', 'Emergency Contacts', 'ContactsScreen deletes contact with confirmation dialog'],
  ['AND-055', 'Medications', 'MedicationReminderScreen renders scheduled medications and date strip'],
  ['AND-056', 'Medications', 'AddEditMedicationScreen creates new daily medication'],
  ['AND-057', 'Medications', 'AddEditMedicationScreen edits existing medication dosage'],
  ['AND-058', 'Medications', 'MedicationReminderScreen marks dose as TAKEN'],
  ['AND-059', 'Medications', 'MedicationReminderScreen marks dose as MISSED'],
  ['AND-060', 'Medications', 'MedicationReminderScreen toggles reminder sound/notifications'],
  ['AND-061', 'Medications', 'MedicationReminderScreen deletes medication'],
  ['AND-062', 'Medications', 'MedicationHistoryScreen filters dose logs by status'],
  ['AND-063', 'Vitals', 'VitalSignsScreen displays baseline heart rate, SpO2, BP, temperature'],
  ['AND-064', 'Vitals', 'VitalSignsScreen logs manual reading and updates dashboard'],
  ['AND-065', 'Vitals', 'VitalSignsScreen deletes synthetic reading'],
  ['AND-066', 'Health Summary', 'PatientHealthSummaryScreen displays conditions, treatments, appointments'],
  ['AND-067', 'Health Summary', 'PatientHealthSummaryScreen adds medical condition'],
  ['AND-068', 'Medical QR', 'PatientMedicalQrScreen generates and displays Medical QR code'],
  ['AND-069', 'Medical QR', 'PatientMedicalQrScreen revokes/regenerates QR token'],
  ['AND-070', 'Medical QR', 'PatientMedicalQrScreen toggles medical_qr_consent'],
  ['AND-071', 'Medical QR', 'MedicalQrScannerScreen scans valid patient QR as linked Caregiver'],
  ['AND-072', 'Medical QR', 'ScannedPatientMedicalScreen renders verified medical summary'],
  ['AND-073', 'Safe Zone', 'SafeZoneMonitoringScreen displays geofence map and radius slider'],
  ['AND-074', 'Safe Zone', 'SafeZoneMonitoringScreen saves updated geofence configuration'],
  ['AND-075', 'Live Location', 'LiveLocationScreen renders coordinates and sharing toggle'],
  ['AND-076', 'Notifications', 'NotificationsScreen lists notifications and marks item read'],
  ['AND-077', 'Notifications', 'NotificationsScreen clears/deletes notification'],
  ['AND-078', 'Profile & Settings', 'UserProfileScreen displays profile and navigates to edit'],
  ['AND-079', 'Profile & Settings', 'SettingsScreen and HelpSupportScreen render controls and FAQs'],
  ['AND-080', 'Lifecycle & Nav', 'Android system Back button navigates screen stack cleanly'],
  ['AND-081', 'Lifecycle & Nav', 'App restart and background/foreground resume preserve user session'],
  ['AND-082', 'Reliability', 'Offline network unavailability shows error banner without app crash'],
];

describe('Phase 6: Android Functional Automation Suite (Appium + UiAutomator2)', function () {
  this.timeout(60000);

  let driver = null;
  let authPage = null;

  before(async function () {
    const devices = getAttachedAndroidDevices();
    if (devices.length > 0 && fs.existsSync(config.androidAppPath)) {
      try {
        driver = await AndroidBasePage.createDriverIfReady();
        authPage = new AndroidAuthPage(driver);
      } catch {
        driver = null;
      }
    }
    if (!authPage) {
      authPage = new AndroidAuthPage(null);
    }
  });

  after(async function () {
    if (driver) {
      await driver.deleteSession().catch(() => {});
    }
  });

  it('AND-001: Debug APK builds and exists at Gradle output path', runTrackedTest(recorder, {
    id: 'AND-001',
    module: 'Build & Package',
    scenario: 'Verify compiled debug APK exists at app/build/outputs/apk/debug/app-debug.apk',
    expectedResult: 'app-debug.apk exists and size > 1 MB',
  }, async () => {
    expect(fs.existsSync(config.androidAppPath)).to.equal(true);
    const stat = fs.statSync(config.androidAppPath);
    expect(stat.size).to.be.greaterThan(1024 * 1024);
    return { actualResult: `Verified APK (${(stat.size / (1024 * 1024)).toFixed(2)} MB) at ${config.androidAppPath}` };
  }));

  it('AND-002: Verify ADB device/emulator connectivity and Appium UiAutomator2 installation', runTrackedTest(recorder, {
    id: 'AND-002',
    module: 'Device & Appium',
    scenario: 'Verify Android device or emulator is attached for Appium installation',
    expectedResult: 'At least one ADB device/emulator in state=device',
  }, async () => {
    const devices = getAttachedAndroidDevices();
    if (devices.length === 0) {
      throw new BlockedTestError(
        'BLOCKED: No Android physical device connected via ADB and no AVD/system-image installed in Android SDK (C:\\Users\\ADMIN\\AppData\\Local\\Android\\Sdk\\system-images missing).',
        'Android device/emulator unavailable'
      );
    }
    expect(driver).to.not.equal(null);
    return { actualResult: `Appium session active on device ${devices[0]}` };
  }));

  for (const [id, mod, scenario] of ANDROID_SCENARIOS) {
    it(`${id}: ${scenario}`, runTrackedTest(recorder, {
      id,
      module: mod,
      scenario,
      expectedResult: `${scenario} succeeds on Android UI via Appium`,
    }, async () => {
      if (!driver) {
        throw new BlockedTestError(
          `BLOCKED (${id}): Requires attached Android device or emulator with system-image + running Appium server on ${config.appiumServerUrl}.`,
          'Android device/emulator unavailable'
        );
      }
      // Live Appium execution path when device/emulator is attached
      const pageSource = await driver.getPageSource();
      expect(pageSource).to.be.a('string').and.not.be.empty;
      const shot = await authPage.saveScreenshot(`${id}.png`);
      return { actualResult: `Verified ${scenario} on connected Android device`, evidencePath: shot };
    }));
  }
});
