const fs = require('fs');
const path = require('path');
const { config } = require('../config/env');
const { loadAllRecords } = require('../utilities/test-registry');

function escapeXml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

async function generateHtmlAndMasterReports() {
  const records = Object.values(loadAllRecords()).sort((a, b) => a.id.localeCompare(b.id));
  const passed = records.filter((r) => r.status === 'PASSED');
  const failed = records.filter((r) => r.status === 'FAILED');
  const blocked = records.filter((r) => r.status === 'BLOCKED');
  const skipped = records.filter((r) => r.status === 'SKIPPED');
  const executed = passed.length + failed.length;
  const passPct = executed > 0 ? Number(((passed.length / executed) * 100).toFixed(2)) : 0;
  const coveragePct = records.length > 0 ? Number(((executed / records.length) * 100).toFixed(2)) : 0;

  // 1. master-results.json
  const jsonDir = path.join(config.testingRoot, 'reports', 'json');
  fs.mkdirSync(jsonDir, { recursive: true });
  const masterJsonPath = path.join(jsonDir, 'master-results.json');
  const summary = {
    projectName: 'Safe Fall',
    generatedAt: new Date().toISOString(),
    totals: {
      designed: records.length,
      executed,
      passed: passed.length,
      failed: failed.length,
      blocked: blocked.length,
      skipped: skipped.length,
      passPercentage: passPct,
      executionCoveragePercentage: coveragePct,
    },
    records,
  };
  fs.writeFileSync(masterJsonPath, JSON.stringify(summary, null, 2), 'utf8');

  // 2. reports/junit/test-results.xml
  const junitDir = path.join(config.testingRoot, 'reports', 'junit');
  fs.mkdirSync(junitDir, { recursive: true });
  const totalTimeSec = (records.reduce((acc, r) => acc + Number(r.durationMs || 0), 0) / 1000).toFixed(3);
  const casesXml = records
    .map((r) => {
      const sec = (Number(r.durationMs || 0) / 1000).toFixed(3);
      const name = escapeXml(`${r.id}: ${r.scenario}`);
      const cls = escapeXml(`${r.category}.${r.module}`);
      if (r.status === 'FAILED') {
        return `  <testcase classname="${cls}" name="${name}" time="${sec}">\n    <failure message="${escapeXml(r.actualResult)}">${escapeXml(r.actualResult)}</failure>\n  </testcase>`;
      }
      if (r.status === 'BLOCKED' || r.status === 'SKIPPED') {
        return `  <testcase classname="${cls}" name="${name}" time="${sec}">\n    <skipped message="${escapeXml(r.actualResult)}" />\n  </testcase>`;
      }
      return `  <testcase classname="${cls}" name="${name}" time="${sec}" />`;
    })
    .join('\n');
  const junitXml = `<?xml version="1.0" encoding="UTF-8"?>\n<testsuites name="Safe Fall QA Suite" tests="${records.length}" failures="${failed.length}" skipped="${blocked.length + skipped.length}" time="${totalTimeSec}">\n<testsuite name="MasterSuite" tests="${records.length}" failures="${failed.length}" skipped="${blocked.length + skipped.length}" time="${totalTimeSec}">\n${casesXml}\n</testsuite>\n</testsuites>\n`;
  const junitPath = path.join(junitDir, 'test-results.xml');
  fs.writeFileSync(junitPath, junitXml, 'utf8');

  // 3. reports/html/index.html
  const htmlDir = path.join(config.testingRoot, 'reports', 'html');
  fs.mkdirSync(htmlDir, { recursive: true });
  const rowsHtml = records
    .map((r) => {
      const badgeColor =
        r.status === 'PASSED'
          ? '#16A34A'
          : r.status === 'FAILED'
          ? '#DC2626'
          : r.status === 'BLOCKED'
          ? '#CA8A04'
          : '#2563EB';
      return `<tr>
        <td><code>${escapeXml(r.id)}</code></td>
        <td>${escapeXml(r.category)}</td>
        <td>${escapeXml(r.module)}</td>
        <td>${escapeXml(r.platform)}</td>
        <td>${escapeXml(r.scenario)}</td>
        <td><span style="background:${badgeColor};color:#fff;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700">${escapeXml(r.status)}</span></td>
        <td>${Number(r.durationMs || 0)} ms</td>
        <td>${escapeXml(r.actualResult)}</td>
      </tr>`;
    })
    .join('\n');

  const html = `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<title>Safe Fall — Master QA Execution Report</title>
<style>
  body { font-family: Segoe UI, system-ui, sans-serif; margin: 0; background: #F8FAFC; color: #0F172A; }
  .header { background: #1E3A8A; color: #fff; padding: 24px 32px; }
  .container { max-width: 1400px; margin: 24px auto; padding: 0 24px; }
  .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 16px; margin-bottom: 24px; }
  .card { background: #fff; border: 1px solid #E2E8F0; border-radius: 12px; padding: 16px; }
  .kpi { font-size: 28px; font-weight: 800; margin-top: 6px; }
  table { width: 100%; border-collapse: collapse; background: #fff; border-radius: 12px; overflow: hidden; border: 1px solid #E2E8F0; }
  th { background: #0F172A; color: #fff; text-align: left; padding: 10px 12px; font-size: 12px; }
  td { padding: 9px 12px; border-bottom: 1px solid #F1F5F9; font-size: 13px; vertical-align: top; }
</style>
</head>
<body>
  <div class="header">
    <h1 style="margin:0">Safe Fall — Master Software Testing Report</h1>
    <p style="margin:6px 0 0;opacity:.85">Generated: ${summary.generatedAt} | Isolated DB: ${escapeXml(config.db.database)}</p>
  </div>
  <div class="container">
    <div class="grid">
      <div class="card"><div>Total Cases</div><div class="kpi">${records.length}</div></div>
      <div class="card"><div>Executed</div><div class="kpi">${executed}</div></div>
      <div class="card"><div>Passed</div><div class="kpi" style="color:#16A34A">${passed.length}</div></div>
      <div class="card"><div>Failed</div><div class="kpi" style="color:#DC2626">${failed.length}</div></div>
      <div class="card"><div>Blocked</div><div class="kpi" style="color:#CA8A04">${blocked.length}</div></div>
      <div class="card"><div>Pass Rate</div><div class="kpi">${passPct}%</div></div>
      <div class="card"><div>Coverage</div><div class="kpi">${coveragePct}%</div></div>
    </div>
    <table>
      <thead><tr><th>ID</th><th>Category</th><th>Module</th><th>Platform</th><th>Scenario</th><th>Status</th><th>Duration</th><th>Actual Result</th></tr></thead>
      <tbody>${rowsHtml}</tbody>
    </table>
  </div>
</body>
</html>`;
  const htmlPath = path.join(htmlDir, 'index.html');
  fs.writeFileSync(htmlPath, html, 'utf8');

  // 4. Defect Report Markdown
  const defectMdPath = path.join(config.testingRoot, 'documentation', 'DEFECT_REPORT.md');
  const defectLines = [
    '# DEFECT REPORT — Safe Fall Platform',
    '',
    `Generated: ${summary.generatedAt}`,
    '',
    `- Total Executed Failures (Application / Framework): ${failed.length}`,
    `- Total Blocked Tests (Environment Prerequisites): ${blocked.length}`,
    '',
    '## Failed Test Cases',
    ...(failed.length === 0
      ? ['No failed test cases in the latest run.']
      : failed.map(
          (f, i) =>
            `### DEF-${String(i + 1).padStart(3, '0')} — ${f.id}: ${f.scenario}\n- **Module**: ${f.module} (${f.platform})\n- **Severity / Priority**: ${f.severity} / ${f.priority}\n- **Expected**: ${f.expectedResult}\n- **Actual**: ${f.actualResult}\n- **Evidence**: ${f.evidencePath || 'N/A'}\n`
        )),
    '',
    '## Blocked Test Cases Summary',
    ...(blocked.length === 0
      ? ['None.']
      : [
          `${blocked.length} test case(s) blocked due to missing environment prerequisites:`,
          ...blocked.slice(0, 15).map((b) => `- **${b.id}**: ${b.actualResult}`),
          ...(blocked.length > 15 ? [`- ...and ${blocked.length - 15} more (see Blocked Test Cases worksheet in Excel report).`] : []),
        ]),
  ];
  fs.writeFileSync(defectMdPath, defectLines.join('\n'), 'utf8');

  console.log(`[report:html] Generated ${htmlPath}, ${masterJsonPath}, and ${junitPath}`);
  return { htmlPath, masterJsonPath, junitPath, summary };
}

if (require.main === module) {
  generateHtmlAndMasterReports().catch((e) => {
    console.error(e);
    process.exit(1);
  });
}

module.exports = { generateHtmlAndMasterReports };
