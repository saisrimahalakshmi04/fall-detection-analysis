# SELENIUM TESTING GUIDE

- **Driver Setup**: `testing/page-objects/web/BasePage.js` (`createWebDriver`) supports Chrome (`--headless=new`), Edge, and Firefox.
- **Page Objects**: `AuthPage.js`, `AppShellPage.js`.
- **Suites**: `tests/web/web-functional.test.js` (`WEB-001`..`WEB-084`) and `tests/accessibility/accessibility.test.js` (`ACC-001`..`ACC-018`).
- **Run**: `npm run test:web` and `npm run test:accessibility`.
- **Screenshots**: Saved automatically to `testing/reports/screenshots/web/`.
