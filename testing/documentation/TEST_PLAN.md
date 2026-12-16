# MASTER TEST PLAN — Safe Fall Platform

## 1. Objectives & Scope
Establish a centralized, isolated Node.js + JavaScript QA automation suite covering >= 400 unique test cases across Web (Selenium WebDriver + Mocha), Android (Appium UiAutomator2 + WebdriverIO), Backend API (Axios + Mocha), MySQL (`mysql2`), Cross-Platform Integration, Input Validation, Authentication/Authorization, Defensive Security, Performance/Load (`autocannon`), Accessibility (`axe-core` + responsive viewports), Reliability/Recovery, and AI/CCTV Pose Pipeline verification.

## 2. Test Distribution Targets
| Prefix | Category | Target Minimum | Implemented Target |
|---|---|---:|---:|
| `WEB-` | Web Functional (Selenium) | 80 | 84 |
| `AND-` | Android Functional (Appium) | 80 | 82 |
| `API-` | Backend API (Axios) | 70 | 74 |
| `DB-` | Database (`mysql2`) | 25 | 28 |
| `INT-` | Cross-Platform Integration | 30 | 32 |
| `VAL-` | Input Validation & Boundary | 30 | 32 |
| `AUTH-` | Authentication & Authorization | 20 | 24 |
| `SEC-` | Defensive Security Checks | 25 | 27 |
| `PERF-` | Performance & Load (`autocannon`) | 15 | 16 |
| `ACC-` | Responsive & Accessibility (`axe-core`) | 15 | 18 |
| `REL-` | Reliability & Recovery | 10 | 12 |
| `AI-` | AI / YOLOv8 Pose & Risk Features (extra) | — | 14 |
| **Total** | | **400** | **443** |

## 3. Isolated Infrastructure Strategy
- **Database**: `fall_test` on `127.0.0.1:3306` (schema cloned from `fall`; production `fall` never touched).
- **Backend**: `php -S 127.0.0.1:8090` serving `testing/.isolated-backend` bound strictly to `fall_test`.
- **Web App**: Vite server on `http://127.0.0.1:5174` proxying `/api` to `http://127.0.0.1:8090`.
- **Android**: Debug APK built via `./gradlew.bat assembleDebug`; Appium + UiAutomator2 executes when a device/emulator is attached, or cleanly marks execution `BLOCKED` if no Android system image/device is available.
- **Safety Gate**: `assertIsolatedEnvironment()` aborts immediately if production DB or ngrok URL is configured.

## 4. Quality Gates (Phase 22)
- >= 400 unique test cases verified via `npm run verify:coverage`.
- >= 95% pass rate on executed tests; 100% pass rate on critical auth/fall/SOS workflows.
- Zero unresolved critical defects or confirmed critical security findings without remediation tracking.
- Automatic generation of `MASTER_SOFTWARE_TEST_REPORT.xlsx`, `reports/html/index.html`, `reports/json/master-results.json`, `reports/junit/test-results.xml`, screenshots, and defect register.
