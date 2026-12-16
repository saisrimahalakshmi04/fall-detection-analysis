const path = require('path');
const fs = require('fs');
const dotenv = require('dotenv');

const testingRoot = path.resolve(__dirname, '..');
const envPath = path.join(testingRoot, '.env');
if (fs.existsSync(envPath)) {
  dotenv.config({ path: envPath });
} else {
  dotenv.config({ path: path.join(testingRoot, '.env.example') });
}

const config = {
  testingRoot,
  workspaceRoot: path.resolve(testingRoot, '..'),
  backendSourceDir: process.env.BACKEND_SOURCE_DIR || 'C:\\xampp1\\htdocs\\fall_backend',
  isolatedBackendDir: path.join(testingRoot, '.isolated-backend'),
  isolatedBackendPort: Number(process.env.ISOLATED_BACKEND_PORT || 8090),
  webPort: Number(process.env.WEB_PORT || 5174),

  webBaseUrl: (process.env.WEB_BASE_URL || 'http://127.0.0.1:5174').replace(/\/+$/, ''),
  apiBaseUrl: (process.env.API_BASE_URL || 'http://127.0.0.1:8090').replace(/\/+$/, ''),
  aiServiceUrl: (process.env.AI_SERVICE_URL || 'http://127.0.0.1:8080').replace(/\/+$/, ''),

  androidAppPath: path.resolve(testingRoot, process.env.ANDROID_APP_PATH || '../app/build/outputs/apk/debug/app-debug.apk'),
  androidPackage: process.env.ANDROID_PACKAGE || 'com.example.simats',
  androidActivity: process.env.ANDROID_ACTIVITY || '.MainActivity',
  appiumServerUrl: process.env.APPIUM_SERVER_URL || 'http://127.0.0.1:4723',
  androidDeviceName: process.env.ANDROID_DEVICE_NAME || 'Android_Test_Device',
  androidPlatformVersion: process.env.ANDROID_PLATFORM_VERSION || '14',

  testUsers: {
    patient: {
      fullname: process.env.TEST_USER_NAME || 'QA Patient One',
      email: process.env.TEST_USER_EMAIL || 'qa.patient@safefall.test',
      password: process.env.TEST_USER_PASSWORD || 'TestPatient#2026',
      phone: process.env.TEST_USER_PHONE || '+919000000101',
      role: 'PATIENT',
    },
    patientSecondary: {
      fullname: 'QA Patient Two',
      email: 'qa.patient2@safefall.test',
      password: 'TestPatient2#2026',
      phone: '+919000000103',
      role: 'PATIENT',
    },
    caregiver: {
      fullname: process.env.TEST_CAREGIVER_NAME || 'QA Caregiver One',
      email: process.env.TEST_CAREGIVER_EMAIL || 'qa.caregiver@safefall.test',
      password: process.env.TEST_CAREGIVER_PASSWORD || 'TestCaregiver#2026',
      phone: process.env.TEST_CAREGIVER_PHONE || '+919000000102',
      role: 'CAREGIVER',
    },
    unlinkedCaregiver: {
      fullname: 'QA Unlinked Caregiver',
      email: 'qa.unlinked.cg@safefall.test',
      password: 'TestCaregiver2#2026',
      phone: '+919000000104',
      role: 'CAREGIVER',
    },
    admin: {
      fullname: 'QA Admin Verifier',
      email: process.env.TEST_ADMIN_EMAIL || 'qa.admin@safefall.test',
      password: process.env.TEST_ADMIN_PASSWORD || 'TestAdmin#2026',
      phone: '+919000000105',
      role: 'CAREGIVER',
    },
  },

  db: {
    host: process.env.TEST_DB_HOST || '127.0.0.1',
    port: Number(process.env.TEST_DB_PORT || 3306),
    database: process.env.TEST_DB_NAME || 'fall_test',
    user: process.env.TEST_DB_USER || 'root',
    password: process.env.TEST_DB_PASSWORD || '',
  },

  testTimeout: Number(process.env.TEST_TIMEOUT || 30000),
  browser: (process.env.BROWSER || 'chrome').toLowerCase(),
  headless: String(process.env.HEADLESS || 'true').toLowerCase() !== 'false',
  allowProduction: String(process.env.ALLOW_PRODUCTION || 'false').toLowerCase() === 'true',
};

function assertIsolatedEnvironment() {
  if (config.allowProduction) return;
  const dbName = (config.db.database || '').toLowerCase();
  if (dbName === 'fall' || !dbName.includes('test')) {
    throw new Error(
      `SAFETY ABORT: TEST_DB_NAME="${config.db.database}" looks like a non-isolated/production database. Must be an isolated *_test database (e.g. fall_test).`
    );
  }
  const apiLower = config.apiBaseUrl.toLowerCase();
  if (apiLower.includes('ngrok') || apiLower.endsWith('/fall_backend')) {
    throw new Error(
      `SAFETY ABORT: API_BASE_URL="${config.apiBaseUrl}" points to production/ngrok backend. Use isolated local test backend (e.g. http://127.0.0.1:8090).`
    );
  }
}

module.exports = {
  config,
  assertIsolatedEnvironment,
};
