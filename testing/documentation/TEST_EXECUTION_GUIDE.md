# TESTING GUIDES — Execution, Selenium, Appium, API, DB, Performance & CI/CD

## 1. Test Execution Guide
1. Run `npm run verify:coverage` inside `testing/` to validate all >= 400 unique IDs.
2. Run `npm run preflight` to verify Node, PHP, MySQL (`fall_test`), Chrome/Edge, and ADB/APK.
3. Run `npm run test:all` to execute all 12 suites sequentially against isolated local servers (`127.0.0.1:8090` & `127.0.0.1:5174`), generate `MASTER_SOFTWARE_TEST_REPORT.xlsx` + `reports/html/index.html` + `reports/junit/test-results.xml`, and clean up temporary DB rows.
4. Run `npm run test:failed` to re-execute only failed tests while preserving initial failure flags.

## 2. Selenium WebDriver Guide (`tests/web/`, `tests/accessibility/`)
- Configured via `page-objects/web/BasePage.js` supporting Chrome (`--headless=new`), Edge, and Firefox.
- Page Objects (`AuthPage.js`, `AppShellPage.js`) isolate locators and explicit waits (`until.elementLocated`, `until.elementIsVisible`, `until.urlContains`).
- Screenshots are automatically saved under `testing/reports/screenshots/web/`.

## 3. Appium Android Guide (`tests/android/`)
- Uses `appium@2.19.0`, `uiautomator2@3.9.4` (installed in `testing/.appium-home`), and `webdriverio@9.10.0`.
- Targets `com.example.simats/.MainActivity` using the freshly built `app/build/outputs/apk/debug/app-debug.apk`.
- When no device/AVD is attached to ADB, `AND-001` verifies the compiled APK while `AND-002..AND-082` cleanly record `BLOCKED` with the exact missing SDK/emulator prerequisite instead of fabricating results.

## 4. API, Database & Performance Guides
- **API (`tests/api/`)**: Uses Axios against `http://127.0.0.1:8090` (`testing/.isolated-backend`). Never targets `C:\xampp1\htdocs\fall_backend` or ngrok.
- **Database (`tests/database/`)**: Uses `mysql2/promise` against `fall_test` only.
- **Performance (`tests/performance/`)**: Uses `autocannon` with bounded 2-second durations and 1–10 connections against `127.0.0.1:8090` only.

## 5. GitHub Actions CI/CD Guide (`.github/workflows/`)
- 9 modular workflows (`smoke-tests.yml`, `web-selenium-tests.yml`, `android-appium-tests.yml`, `backend-api-tests.yml`, `database-integration-tests.yml`, `security-assessment.yml`, `performance-tests.yml`, `full-regression-tests.yml`, `consolidated-report.yml`).
- All artifact uploads use `if: always()`. Least-privilege `contents: read` permissions are configured on every workflow.
