const fs = require('fs');
const path = require('path');
const { config, assertIsolatedEnvironment } = require('../config/env');
const { getTestDbConnection } = require('../utilities/db-helper');
const { truncateAllTables } = require('./seed');

async function cleanupTestData() {
  assertIsolatedEnvironment();
  const conn = await getTestDbConnection();
  try {
    await truncateAllTables(conn);
    console.log('[cleanup] Truncated all synthetic test tables in fall_test.');
  } finally {
    await conn.end();
  }

  // Clean uploaded test files in isolated backend uploads folder only
  const isolatedUploads = path.join(config.isolatedBackendDir, 'uploads');
  if (fs.existsSync(isolatedUploads)) {
    fs.rmSync(isolatedUploads, { recursive: true, force: true });
    fs.mkdirSync(isolatedUploads, { recursive: true });
    console.log('[cleanup] Cleared isolated backend temporary uploads.');
  }
}

if (require.main === module) {
  cleanupTestData()
    .then(() => process.exit(0))
    .catch((err) => {
      console.error('[cleanup] Failed:', err.message);
      process.exit(1);
    });
}

module.exports = { cleanupTestData };
