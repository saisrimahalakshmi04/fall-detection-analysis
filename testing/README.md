# Safe Fall — Centralized Full-Stack QA & Automation Testing Framework

## 1. Framework Architecture
```text
testing/
├── config/             # Environment loader & production safety guards (env.js)
├── documentation/      # Phase 1 & Phase 24 QA analysis, plans, guides, summaries
├── page-objects/
│   ├── web/            # Selenium Page Object Models (BasePage, AuthPage, AppShellPage)
│   └── android/        # Appium WebdriverIO Page Objects (AndroidBasePage, AndroidPages)
├── tests/
│   ├── web/            # 84 Selenium functional tests (WEB-001..WEB-084)
│   ├── android/        # 82 Appium UiAutomator2 tests (AND-001..AND-082)
│   ├── api/            # 74 Axios REST API tests (API-001..API-074)
│   ├── database/       # 28 MySQL2 schema & constraint tests (DB-001..DB-028)
│   ├── integration/    # 32 Cross-platform integration tests (INT-001..INT-032)
│   ├── validation/     # 32 Input validation & boundary tests (VAL-001..VAL-032)
│   ├── authentication/ # 24 Auth & authorization tests (AUTH-001..AUTH-024)
│   ├── security/       # 27 Defensive security checks (SEC-001..SEC-027)
│   ├── performance/    # 16 Bounded Autocannon load tests (PERF-001..PERF-016)
│   ├── accessibility/  # 18 Responsive & Axe-core WCAG tests (ACC-001..ACC-018)
│   ├── reliability/    # 12 Reliability & recovery tests (REL-001..REL-012)
│   └── ai/             # 14 YOLOv8-Pose, TemporalTracker & Risk tests (AI-001..AI-014)
├── utilities/          # Test registry, evidence masker, MySQL connection helpers
├── scripts/            # Setup, preflight, seed, cleanup, suite runners, report builders
└── reports/            # Generated Excel, HTML, JSON, JUnit XML, screenshots, logs
```

## 2. Prerequisites
- Node.js >= 20 (`v26.14.0` verified) & npm
- Java JDK 11+ (`19.0.2` verified)
- PHP 8.1+ CLI with `mysqli` (`C:\xampp1\php\php.exe` verified)
- MySQL / MariaDB on `127.0.0.1:3306` (XAMPP MySQL)
- Google Chrome / Microsoft Edge for Selenium WebDriver
- Android SDK + AVD or physical USB device + Appium (`uiautomator2@3.9.4` installed in `.appium-home`) for Android execution
- Python 3.11 + `ultralytics` + `opencv-python` for AI pipeline verification

## 3. Environment Setup & Isolated Execution
1. `cd testing && npm install`
2. Copy `.env.example` to `.env` (verified isolated DB `fall_test` and isolated PHP port `8090`).
3. `npm run setup` — clones all 25 table schemas from `fall` into `fall_test` with zero production rows and creates `testing/.isolated-backend/`.
4. `npm run preflight` — checks Node, Java, PHP, Chrome/Edge, ADB/APK, and `fall_test` connectivity.
5. `npm run seed` — seeds synthetic `@safefall.test` users and baseline records.

## 4. Starting App Components Manually (When Inspecting Manually)
- **Isolated Backend**: `C:\xampp1\php\php.exe -S 127.0.0.1:8090 -t testing\.isolated-backend`
- **Web App**: `cd web-app && set VITE_BACKEND_TARGET=http://127.0.0.1:8090 && npm run dev -- --port 5174`
- **Android APK Build**: `java -Xmx1536m -jar gradle\wrapper\gradle-wrapper.jar assembleDebug --no-daemon`
- **Appium Server**: `set APPIUM_HOME=%CD%\.appium-home && npx appium --port 4723`

## 5. Running Test Suites & Viewing Reports
- Individual suites: `npm run test:smoke`, `npm run test:web`, `npm run test:android`, `npm run test:api`, `npm run test:database`, `npm run test:integration`, `npm run test:validation`, `npm run test:auth`, `npm run test:security`, `npm run test:performance`, `npm run test:accessibility`, `npm run test:reliability`, `npm run test:ai`, `npm run test:regression`
- Full run: `npm run test:all` (sets up isolated DB/servers, seeds data, runs all 12 suites, builds Excel/HTML/JSON/JUnit reports, cleans up temp data)
- Rerun failures: `npm run test:failed`
- Verify unique test count >= 400: `npm run verify:coverage`
- Reports:
  - Excel: `testing/reports/excel/MASTER_SOFTWARE_TEST_REPORT.xlsx` (21 worksheets + charts + formulas)
  - HTML: `testing/reports/html/index.html`
  - JSON & JUnit: `testing/reports/json/master-results.json`, `testing/reports/junit/test-results.xml`

## 6. Troubleshooting
- **SAFETY ABORT**: Triggered intentionally if `TEST_DB_NAME` is `fall` or `API_BASE_URL` points to production/ngrok. Always keep `TEST_DB_NAME=fall_test`.
- **Android tests marked BLOCKED**: Connect a physical Android device with USB debugging enabled or install an Android SDK system image (`sdkmanager "system-images;android-34;google_apis;x86_64"`) and create an AVD, then start Appium on port `4723`.
- **MySQL connection refused**: Start MySQL in XAMPP Control Panel before running `npm run setup` or `npm run test:all`.
