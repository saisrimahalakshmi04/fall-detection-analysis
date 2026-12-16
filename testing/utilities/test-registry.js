const fs = require('fs');
const path = require('path');
const { config } = require('../config/env');

const RESULTS_DIR = path.join(config.testingRoot, 'reports', 'json');
const RESULTS_FILE = path.join(RESULTS_DIR, 'suite-results.json');

function ensureDir(dir) {
  fs.mkdirSync(dir, { recursive: true });
}

function maskSensitive(value) {
  if (value == null) return '';
  let str = typeof value === 'string' ? value : JSON.stringify(value);
  str = str.replace(/(password["']?\s*[:=]\s*["']?)[^"',}\s]+/gi, '$1***');
  str = str.replace(/(rtsp:\/\/)[^:@/\s]+:[^@/\s]+@/gi, '$1***:***@');
  str = str.replace(/(qr_token["']?\s*[:=]\s*["']?)[a-f0-9]{16,}/gi, '$1***MASKED_TOKEN***');
  str = str.replace(/(X-Service-Key["']?\s*[:=]\s*["']?)[^"',}\s]+/gi, '$1***');
  return str;
}

function saveEvidence(filename, content) {
  const isJson = filename.endsWith('.json');
  const subdir = isJson ? 'logs' : 'logs';
  const dir = path.join(config.testingRoot, 'reports', subdir);
  ensureDir(dir);
  const fullPath = path.join(dir, filename);
  const safeContent = maskSensitive(typeof content === 'string' ? content : JSON.stringify(content, null, 2));
  fs.writeFileSync(fullPath, safeContent, 'utf8');
  return path.relative(config.testingRoot, fullPath).replace(/\\/g, '/');
}

function loadAllRecords() {
  if (!fs.existsSync(RESULTS_FILE)) return {};
  try {
    return JSON.parse(fs.readFileSync(RESULTS_FILE, 'utf8'));
  } catch {
    return {};
  }
}

function persistRecord(record) {
  ensureDir(RESULTS_DIR);
  const store = loadAllRecords();
  const prev = store[record.id];
  const initialFailureRecorded = Boolean(
    (prev && (prev.status === 'FAILED' || prev.initialFailureRecorded)) || record.status === 'FAILED'
  );
  store[record.id] = {
    ...record,
    testData: maskSensitive(record.testData),
    actualResult: maskSensitive(record.actualResult),
    initialFailureRecorded,
    updatedAt: new Date().toISOString(),
  };
  fs.writeFileSync(RESULTS_FILE, JSON.stringify(store, null, 2), 'utf8');
}

function createSuiteRecorder(suiteMeta) {
  return {
    record(tc) {
      persistRecord({
        id: tc.id,
        module: tc.module || suiteMeta.module,
        platform: tc.platform || suiteMeta.platform,
        category: tc.category || suiteMeta.category,
        scenario: tc.scenario,
        preconditions: tc.preconditions || 'Isolated test environment running',
        testData: tc.testData || 'Synthetic QA fixture',
        steps: tc.steps || 'Execute automated test assertion',
        expectedResult: tc.expectedResult || 'Expected assertion passes',
        actualResult: tc.actualResult || '',
        status: tc.status || 'PASSED',
        priority: tc.priority || 'High',
        severity: tc.severity || 'Medium',
        durationMs: Number(tc.durationMs || 0),
        executedAt: tc.executedAt || new Date().toISOString(),
        evidencePath: tc.evidencePath || '',
        defectRef: tc.defectRef || '',
        remarks: tc.remarks || '',
        requirementId: tc.requirementId || '',
        sourceFile: tc.sourceFile || '',
      });
    },
  };
}

function runTrackedTest(recorder, meta, fn) {
  return async function () {
    const started = Date.now();
    try {
      const details = await fn.call(this);
      recorder.record({
        ...meta,
        status: (details && details.status) || 'PASSED',
        actualResult: (details && details.actualResult) || meta.expectedResult,
        evidencePath: (details && details.evidencePath) || meta.evidencePath || '',
        remarks: (details && details.remarks) || meta.remarks || '',
        durationMs: Date.now() - started,
      });
    } catch (err) {
      const isBlocked = err && err.isBlocked === true;
      recorder.record({
        ...meta,
        status: isBlocked ? 'BLOCKED' : 'FAILED',
        actualResult: err && err.message ? err.message : String(err),
        evidencePath: (err && err.evidencePath) || meta.evidencePath || '',
        remarks: isBlocked ? (err.reason || 'Environment prerequisite unavailable') : (err.remarks || 'Assertion failed'),
        durationMs: Date.now() - started,
      });
      if (!isBlocked) {
        throw err;
      }
    }
  };
}

class BlockedTestError extends Error {
  constructor(message, reason = message) {
    super(message);
    this.name = 'BlockedTestError';
    this.isBlocked = true;
    this.reason = reason;
  }
}

module.exports = {
  RESULTS_FILE,
  maskSensitive,
  saveEvidence,
  loadAllRecords,
  persistRecord,
  createSuiteRecorder,
  runTrackedTest,
  BlockedTestError,
};
