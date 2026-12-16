# DATABASE TESTING GUIDE

- **Target**: Isolated MySQL schema `fall_test` on `127.0.0.1:3306` (`mysql2/promise`).
- **Setup & Seed**: `npm run setup` clones all 25 InnoDB table structures from `fall` with zero production data; `npm run seed` populates synthetic `@safefall.test` fixtures; `npm run cleanup` truncates test tables.
- **Run**: `npm run test:database` (`DB-001`..`DB-028`).
