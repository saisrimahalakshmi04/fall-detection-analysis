# DEFECT REPORT — Safe Fall Platform

Generated: 2026-12-16T04:33:20.053Z

- Total Executed Failures (Application / Framework): 8
- Total Blocked Tests (Environment Prerequisites): 81

## Failed Test Cases
### DEF-001 — ACC-017: Run axe-core scan on /medications
- **Module**: Axe-core WCAG (Web (Selenium + Axe-core))
- **Severity / Priority**: Medium / High
- **Expected**: Zero critical axe-core violations
- **Actual**: [{"help":"Buttons must have discernible text","id":"button-name","impact":"critical","nodes":1}]: expected 1 to equal +0
- **Evidence**: N/A

### DEF-002 — REL-006: Parallel identical fall_action POSTs do not create duplicate DB rows
- **Module**: Duplicate Prevention (API + Web)
- **Severity / Priority**: Medium / High
- **Expected**: Only 1 incident row stored in fall_records
- **Actual**: expected 2 to equal 1
- **Evidence**: N/A

### DEF-003 — WEB-011: End-to-end synthetic patient registration
- **Module**: Registration (Web (Selenium))
- **Severity / Priority**: Medium / High
- **Expected**: New user created and redirected to /profile-setup
- **Actual**: Waiting for URL to contain "/profile-setup"
Wait timed out after 8159ms
- **Evidence**: N/A

### DEF-004 — WEB-013: Password reset 2-step OTP flow via /forgot-password
- **Module**: Authentication (Web (Selenium))
- **Severity / Priority**: Medium / High
- **Expected**: Forgot password form generates verification code, submits new password, and navigates to /login
- **Actual**: Request failed with status code 503
- **Evidence**: N/A

### DEF-005 — WEB-015: Patient login and session persistence across browser refresh
- **Module**: Authentication (Web (Selenium))
- **Severity / Priority**: Medium / High
- **Expected**: User lands on /dashboard and remains authenticated after refresh
- **Actual**: Waiting for URL to contain "/dashboard"
Wait timed out after 15167ms
- **Evidence**: N/A

### DEF-006 — WEB-027: Live Monitoring page camera list & source switcher
- **Module**: CCTV Monitoring (Web (Selenium))
- **Severity / Priority**: Medium / High
- **Expected**: Seeded QA Living Room Cam visible with CCTV/Webcam tabs
- **Actual**: Waiting for element to be located By(xpath, //*[contains(., "QA Living Room Cam")])
Wait timed out after 8033ms
- **Evidence**: N/A

### DEF-007 — WEB-028: Add new CCTV camera via modal form
- **Module**: CCTV Monitoring (Web (Selenium))
- **Severity / Priority**: Medium / High
- **Expected**: New camera appears in camera list after submission
- **Actual**: element not interactable
  (Session info: chrome=159.0.8154.58)
- **Evidence**: N/A

### DEF-008 — WEB-075: Caregiver Hub displays linked patient
- **Module**: Caregiver Hub (Web (Selenium))
- **Severity / Priority**: Medium / High
- **Expected**: Caregiver sees QA Patient One in linked patients list
- **Actual**: expected 'Safe Fall\nFall Detection & Care\nACC…' to include 'QA Patient One'
- **Evidence**: N/A


## Blocked Test Cases Summary
81 test case(s) blocked due to missing environment prerequisites:
- **AND-002**: BLOCKED: No Android physical device connected via ADB and no AVD/system-image installed in Android SDK (C:\Users\ADMIN\AppData\Local\Android\Sdk\system-images missing).
- **AND-003**: BLOCKED (AND-003): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-004**: BLOCKED (AND-004): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-005**: BLOCKED (AND-005): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-006**: BLOCKED (AND-006): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-007**: BLOCKED (AND-007): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-008**: BLOCKED (AND-008): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-009**: BLOCKED (AND-009): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-010**: BLOCKED (AND-010): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-011**: BLOCKED (AND-011): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-012**: BLOCKED (AND-012): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-013**: BLOCKED (AND-013): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-014**: BLOCKED (AND-014): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-015**: BLOCKED (AND-015): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- **AND-016**: BLOCKED (AND-016): Requires attached Android device or emulator with system-image + running Appium server on http://127.0.0.1:4723.
- ...and 66 more (see Blocked Test Cases worksheet in Excel report).