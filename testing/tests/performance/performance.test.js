const fs = require('fs');
const path = require('path');
const autocannon = require('autocannon');
const { expect } = require('chai');
const { config, assertIsolatedEnvironment } = require('../../config/env');
const { createSuiteRecorder, runTrackedTest, saveEvidence } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Performance & Load',
  platform: 'Isolated PHP Backend (Autocannon)',
  category: 'Performance',
});

function runAutocannon(opts) {
  assertIsolatedEnvironment();
  return new Promise((resolve, reject) => {
    const instance = autocannon(
      {
        duration: 2,
        connections: 1,
        ...opts,
      },
      (err, result) => {
        if (err) return reject(err);
        resolve(result);
      }
    );
    autocannon.track(instance, { renderProgressBar: false });
  });
}

describe('Phase 13: Bounded Performance & Load Suite (16 Scenarios)', function () {
  this.timeout(90000);
  const perfSummary = [];
  const email = encodeURIComponent(config.testUsers.patient.email);

  after(function () {
    const dir = path.join(config.testingRoot, 'reports', 'performance');
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, 'performance-results.json'), JSON.stringify(perfSummary, null, 2), 'utf8');
  });

  const scenarios = [
    { id: 'PERF-001', name: 'Cold-start health endpoint (1 conn, 2s)', path: '/index.php', connections: 1, maxP95: 400 },
    { id: 'PERF-002', name: 'Warm health endpoint (2 conns, 2s)', path: '/index.php', connections: 2, maxP95: 350 },
    { id: 'PERF-003', name: 'Read-only dashboard_fetch (1 conn, 2s)', path: `/dashboard/dashboard_fetch.php?email=${email}`, connections: 1, maxP95: 500 },
    { id: 'PERF-004', name: 'Small concurrent dashboard_fetch (5 conns, 2s)', path: `/dashboard/dashboard_fetch.php?email=${email}`, connections: 5, maxP95: 800 },
    { id: 'PERF-005', name: 'Controlled workload increase dashboard_fetch (10 conns, 2s)', path: `/dashboard/dashboard_fetch.php?email=${email}`, connections: 10, maxP95: 1200 },
    { id: 'PERF-006', name: 'Repeated profile_fetch retrieval (3 conns, 2s)', path: `/profile/profile_fetch.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-007', name: 'Fall history retrieval (3 conns, 2s)', path: `/fall/fall_history.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-008', name: 'Fall history date-filter query (3 conns, 2s)', path: `/fall/fall_history.php?email=${email}&start_date=2020-01-01&end_date=2030-12-31`, connections: 3, maxP95: 600 },
    { id: 'PERF-009', name: 'Medications list retrieval (3 conns, 2s)', path: `/medication/medication_list.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-010', name: 'Medication history status filter (3 conns, 2s)', path: `/medication/medication_history.php?email=${email}&status=TAKEN`, connections: 3, maxP95: 600 },
    { id: 'PERF-011', name: 'Vitals readings pagination limit=10 (3 conns, 2s)', path: `/vitals/readings.php?action=list&email=${email}&limit=10`, connections: 3, maxP95: 600 },
    { id: 'PERF-012', name: 'Cameras list serialization (3 conns, 2s)', path: `/cctv/cameras_list.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-013', name: 'Emergency contacts fetch (3 conns, 2s)', path: `/sos/contacts_fetch.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-014', name: 'Notifications list retrieval (3 conns, 2s)', path: `/notifications/notifications_list.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-015', name: 'Safe zone & location sync read (3 conns, 2s)', path: `/location/safe_zone_sync.php?email=${email}`, connections: 3, maxP95: 600 },
    { id: 'PERF-016', name: 'Post-load recovery baseline check (1 conn, 2s)', path: '/index.php', connections: 1, maxP95: 400 },
  ];

  for (const s of scenarios) {
    it(`${s.id}: ${s.name}`, runTrackedTest(recorder, {
      id: s.id,
      module: 'API Performance',
      scenario: s.name,
      expectedResult: `P95 <= ${s.maxP95}ms and 0% error rate`,
    }, async () => {
      const memBefore = process.memoryUsage().rss;
      const res = await runAutocannon({
        url: `${config.apiBaseUrl}${s.path}`,
        connections: s.connections,
        duration: 2,
      });
      const memAfter = process.memoryUsage().rss;
      const totalReqs = res.requests.total;
      const failed = (res.errors || 0) + (res.timeouts || 0) + (res['5xx'] || 0);
      const errPct = totalReqs > 0 ? Number(((failed / totalReqs) * 100).toFixed(2)) : 0;

      const metric = {
        id: s.id,
        name: s.name,
        connections: s.connections,
        totalRequests: totalReqs,
        successfulRequests: res['2xx'] || 0,
        failedRequests: failed,
        rpsAvg: res.requests.average,
        latencyMinMs: res.latency.min,
        latencyAvgMs: res.latency.average,
        latencyMaxMs: res.latency.max,
        p50Ms: res.latency.p50,
        p95Ms: res.latency.p97_5 || res.latency.p90 || res.latency.average,
        p99Ms: res.latency.p99,
        throughputBytesPerSec: res.throughput.average,
        errorPercent: errPct,
        processRssMb: Number((memAfter / (1024 * 1024)).toFixed(2)),
        memDeltaKb: Number(((memAfter - memBefore) / 1024).toFixed(1)),
      };
      perfSummary.push(metric);
      const ev = saveEvidence(`${s.id}-results.json`, metric);

      expect(totalReqs).to.be.greaterThan(0);
      expect(errPct).to.equal(0);
      expect(metric.p95Ms).to.be.at.most(s.maxP95);

      return {
        actualResult: `Reqs=${totalReqs}, RPS=${metric.rpsAvg}, Avg=${metric.latencyAvgMs}ms, P95=${metric.p95Ms}ms, Err=${errPct}%`,
        evidencePath: ev,
      };
    }));
  }
});
