# API TESTING GUIDE

- **Target**: Isolated PHP built-in test server (`http://127.0.0.1:8090`) serving `testing/.isolated-backend` connected strictly to `fall_test`.
- **Client**: Axios (`tests/api/api.test.js`, `tests/validation/validation.test.js`, `tests/authentication/auth.test.js`, `tests/integration/integration.test.js`).
- **Run**: `npm run test:api`, `npm run test:validation`, `npm run test:auth`, `npm run test:integration`.
