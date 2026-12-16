# PERFORMANCE TESTING GUIDE

- **Tool**: `autocannon` (`tests/performance/performance.test.js`, `PERF-001`..`PERF-016`).
- **Safety Boundaries**: Runs exclusively against `http://127.0.0.1:8090` (`fall_test`), bounded to 2-second durations and 1–10 concurrent connections with P95 latency & 0% error rate thresholds.
- **Run**: `npm run test:performance`.
- **Output**: `testing/reports/performance/performance-results.json` and `Performance Testing` worksheet in `MASTER_SOFTWARE_TEST_REPORT.xlsx`.
