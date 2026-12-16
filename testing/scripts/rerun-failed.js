const { loadAllRecords } = require('../utilities/test-registry');
const { SUITE_MAP, runMochaFiles } = require('./run-suite');
const { startIsolatedServers } = require('./server-manager');
const { generateAllReports } = require('./generate-all-reports');

async function rerunFailed() {
  const records = Object.values(loadAllRecords());
  const failed = records.filter((r) => r.status === 'FAILED');
  if (failed.length === 0) {
    console.log('[test:failed] No failed test cases recorded in suite-results.json.');
    return;
  }

  const grepPattern = failed.map((f) => f.id).join('|');
  console.log(`[test:failed] Rerunning ${failed.length} failed test(s): ${grepPattern}`);

  const stopServers = await startIsolatedServers();
  try {
    const allFiles = Object.values(SUITE_MAP).flat().filter((v, i, a) => a.indexOf(v) === i);
    const code = runMochaFiles(allFiles, 'failed-rerun', ['--grep', grepPattern]);
    await generateAllReports();
    process.exitCode = code;
  } finally {
    await stopServers();
  }
}

rerunFailed().catch((err) => {
  console.error('[test:failed] Error:', err);
  process.exit(1);
});
