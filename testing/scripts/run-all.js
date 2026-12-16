const fs = require('fs');
const path = require('path');
const { config, assertIsolatedEnvironment } = require('../config/env');
const { setupIsolatedBackendAndDb } = require('./setup-env');
const { seedTestData } = require('./seed');
const { startIsolatedServers } = require('./server-manager');
const { SUITE_MAP, runMochaFiles } = require('./run-suite');
const { generateAllReports } = require('./generate-all-reports');
const { cleanupTestData } = require('./cleanup');

const ORDERED_SUITES = [
  'database',
  'api',
  'validation',
  'auth',
  'integration',
  'security',
  'performance',
  'reliability',
  'ai',
  'web',
  'accessibility',
  'android',
];

async function runAll() {
  assertIsolatedEnvironment();
  fs.mkdirSync(path.join(config.testingRoot, 'reports', 'logs'), { recursive: true });
  fs.mkdirSync(path.join(config.testingRoot, 'reports', 'json'), { recursive: true });

  // Reset per-run suite results file cleanly before full run
  const suiteResultsFile = path.join(config.testingRoot, 'reports', 'json', 'suite-results.json');
  if (fs.existsSync(suiteResultsFile)) {
    fs.unlinkSync(suiteResultsFile);
  }

  await setupIsolatedBackendAndDb();
  const stopServers = await startIsolatedServers();
  await seedTestData();

  const suiteStatuses = [];
  let mandatoryFailed = false;

  try {
    for (const suite of ORDERED_SUITES) {
      console.log(`\n==================== RUNNING SUITE: ${suite.toUpperCase()} ====================`);
      const exitCode = runMochaFiles(SUITE_MAP[suite], suite);
      suiteStatuses.push({ suite, exitCode });
      if (exitCode !== 0 && suite !== 'android') {
        mandatoryFailed = true;
      }
    }
  } finally {
    await stopServers();
  }

  // Generate master Excel, HTML, JSON, JUnit, and Defect reports regardless of individual failures
  await generateAllReports();

  // Clean temporary test data in fall_test (preserving reports and evidence)
  await cleanupTestData();

  console.log('\n=== Suite Exit Summary ===');
  for (const s of suiteStatuses) {
    console.log(`- ${s.suite}: exit=${s.exitCode}`);
  }

  if (mandatoryFailed) {
    process.exitCode = 1;
  }
}

runAll().catch((err) => {
  console.error('[test:all] Fatal:', err);
  process.exit(1);
});
