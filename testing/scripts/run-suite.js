const path = require('path');
const fs = require('fs');
const { spawnSync } = require('child_process');
const { config, assertIsolatedEnvironment } = require('../config/env');
const { startIsolatedServers } = require('./server-manager');

const SUITE_MAP = {
  web: ['tests/web/web-functional.test.js'],
  android: ['tests/android/android-functional.test.js'],
  api: ['tests/api/api.test.js'],
  database: ['tests/database/database.test.js'],
  integration: ['tests/integration/integration.test.js'],
  validation: ['tests/validation/validation.test.js'],
  auth: ['tests/authentication/auth.test.js'],
  security: ['tests/security/security.test.js'],
  performance: ['tests/performance/performance.test.js'],
  accessibility: ['tests/accessibility/accessibility.test.js'],
  reliability: ['tests/reliability/reliability.test.js'],
  ai: ['tests/ai/ai.test.js'],
  smoke: ['tests/api/api.test.js', 'tests/database/database.test.js'],
  regression: [
    'tests/database/database.test.js',
    'tests/api/api.test.js',
    'tests/validation/validation.test.js',
    'tests/authentication/auth.test.js',
    'tests/integration/integration.test.js',
    'tests/security/security.test.js',
    'tests/reliability/reliability.test.js',
    'tests/ai/ai.test.js',
    'tests/web/web-functional.test.js',
    'tests/accessibility/accessibility.test.js',
  ],
};

function runMochaFiles(files, label, extraArgs = []) {
  const mochaBin = path.join(config.testingRoot, 'node_modules', 'mocha', 'bin', 'mocha.js');
  const junitDir = path.join(config.testingRoot, 'reports', 'junit');
  fs.mkdirSync(junitDir, { recursive: true });
  const args = [
    mochaBin,
    ...files,
    '--timeout', String(config.testTimeout * 2),
    '--reporter', 'spec',
    ...extraArgs,
  ];
  const res = spawnSync(process.execPath, args, {
    cwd: config.testingRoot,
    stdio: 'inherit',
    env: process.env,
  });
  return res.status || 0;
}

async function main() {
  assertIsolatedEnvironment();
  const suiteName = (process.argv[2] || '').toLowerCase();
  if (!SUITE_MAP[suiteName]) {
    console.error(`Unknown suite "${suiteName}". Available: ${Object.keys(SUITE_MAP).join(', ')}`);
    process.exit(1);
  }

  const stopServers = await startIsolatedServers();
  try {
    const code = runMochaFiles(SUITE_MAP[suiteName], suiteName);
    process.exitCode = code;
  } finally {
    await stopServers();
  }
}

if (require.main === module) {
  main().catch((err) => {
    console.error(err);
    process.exit(1);
  });
}

module.exports = { SUITE_MAP, runMochaFiles };
