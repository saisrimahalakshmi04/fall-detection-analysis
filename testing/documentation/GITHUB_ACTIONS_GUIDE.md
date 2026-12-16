# GITHUB ACTIONS CI/CD GUIDE

Workflows reside in `.github/workflows/`:
- `smoke-tests.yml` (push, PR, manual)
- `web-selenium-tests.yml` (push/PR on web & test paths, manual)
- `android-appium-tests.yml` (PR on `app/**`, manual — builds debug APK + runs Android emulator)
- `backend-api-tests.yml` (push, PR, manual)
- `database-integration-tests.yml` (push, PR, manual)
- `security-assessment.yml` (push, PR, weekly cron, manual)
- `performance-tests.yml` (weekly cron, manual only — bounded load)
- `full-regression-tests.yml` (weekly cron, manual)
- `consolidated-report.yml` (manual)

Every workflow enforces `permissions: contents: read`, never pushes or deploys to production, and uploads artifacts with `if: always()`.
