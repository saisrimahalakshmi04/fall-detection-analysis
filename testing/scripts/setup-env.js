const fs = require('fs');
const path = require('path');
const { config, assertIsolatedEnvironment } = require('../config/env');
const { getAdminConnection } = require('../utilities/db-helper');

function copyDirRecursive(src, dest) {
  fs.mkdirSync(dest, { recursive: true });
  for (const entry of fs.readdirSync(src, { withFileTypes: true })) {
    const srcPath = path.join(src, entry.name);
    const destPath = path.join(dest, entry.name);
    if (entry.name === '.git' || entry.name === '.postman' || entry.name === 'uploads') {
      if (entry.name === 'uploads') {
        fs.mkdirSync(destPath, { recursive: true });
      }
      continue;
    }
    if (entry.isDirectory()) {
      copyDirRecursive(srcPath, destPath);
    } else if (entry.isFile()) {
      fs.copyFileSync(srcPath, destPath);
    }
  }
}

async function setupIsolatedBackendAndDb() {
  assertIsolatedEnvironment();

  const dirsToCreate = [
    'config',
    'fixtures',
    'test-data',
    'page-objects/web',
    'page-objects/android',
    'tests/web',
    'tests/android',
    'tests/api',
    'tests/database',
    'tests/integration',
    'tests/validation',
    'tests/authentication',
    'tests/security',
    'tests/performance',
    'tests/accessibility',
    'tests/reliability',
    'tests/ai',
    'utilities',
    'scripts',
    'reports/excel',
    'reports/html',
    'reports/json',
    'reports/junit',
    'reports/screenshots/web',
    'reports/screenshots/android',
    'reports/logs',
    'reports/performance',
    'reports/security',
    'documentation',
  ];
  for (const d of dirsToCreate) {
    fs.mkdirSync(path.join(config.testingRoot, d), { recursive: true });
  }

  if (!fs.existsSync(config.backendSourceDir)) {
    throw new Error(`Backend source directory not found: ${config.backendSourceDir}`);
  }

  console.log(`[setup] Syncing isolated PHP backend to ${config.isolatedBackendDir}...`);
  copyDirRecursive(config.backendSourceDir, config.isolatedBackendDir);

  const isolatedConfigPhp = `<?php
/**
 * ISOLATED TEST ENVIRONMENT CONFIG - Points ONLY to ${config.db.database}
 */
$host = "${config.db.host}";
$user = "${config.db.user}";
$password = "${config.db.password}";
$database = "${config.db.database}";

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

$conn = null;
try {
    $conn = new mysqli($host, $user, $password, $database, ${config.db.port});
    $conn->set_charset("utf8mb4");
} catch (Throwable $e) {
    while (ob_get_level() > 0) { @ob_end_clean(); }
    if (!headers_sent()) {
        header("Content-Type: application/json; charset=UTF-8");
        http_response_code(503);
    }
    echo json_encode([
        'success' => false,
        'service' => 'fall_backend_test',
        'database_connected' => false,
        'message' => 'Test database unavailable: ' . $e->getMessage(),
    ]);
    exit;
}
`;
  fs.writeFileSync(path.join(config.isolatedBackendDir, 'config', 'config.php'), isolatedConfigPhp, 'utf8');

  console.log(`[setup] Creating isolated MySQL database '${config.db.database}' (schema-only clone of 'fall')...`);
  const admin = await getAdminConnection();
  try {
    await admin.query(`CREATE DATABASE IF NOT EXISTS \`${config.db.database}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`);
    const [srcTables] = await admin.query(
      `SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = 'fall' AND TABLE_TYPE = 'BASE TABLE'`
    );
    await admin.query(`USE \`${config.db.database}\`; SET FOREIGN_KEY_CHECKS = 0;`);
    for (const row of srcTables) {
      const tbl = row.TABLE_NAME;
      const [createRows] = await admin.query(`SHOW CREATE TABLE \`fall\`.\`${tbl}\``);
      const createSql = createRows[0]['Create Table'];
      await admin.query(`DROP TABLE IF EXISTS \`${config.db.database}\`.\`${tbl}\``);
      await admin.query(createSql);
    }
    await admin.query(`SET FOREIGN_KEY_CHECKS = 1;`);
    console.log(`[setup] Cloned ${srcTables.length} table schemas into '${config.db.database}' with zero production rows.`);
  } finally {
    await admin.end();
  }
}

if (require.main === module) {
  setupIsolatedBackendAndDb()
    .then(() => {
      console.log('[setup] Isolated testing environment setup complete.');
      process.exit(0);
    })
    .catch((err) => {
      console.error('[setup] Failed:', err.message);
      process.exit(1);
    });
}

module.exports = { setupIsolatedBackendAndDb };
