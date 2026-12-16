const fs = require('fs');
const path = require('path');
const { config } = require('../config/env');

const PREFIXES = ['WEB', 'AND', 'API', 'DB', 'INT', 'VAL', 'AUTH', 'SEC', 'PERF', 'ACC', 'REL', 'AI'];
const MINIMUMS = {
  WEB: 80,
  AND: 80,
  API: 70,
  DB: 25,
  INT: 30,
  VAL: 30,
  AUTH: 20,
  SEC: 25,
  PERF: 15,
  ACC: 15,
  REL: 10,
  AI: 0,
};

function scanUniqueTestIds() {
  const testsDir = path.join(config.testingRoot, 'tests');
  const idsByPrefix = Object.fromEntries(PREFIXES.map((p) => [p, new Set()]));
  const allIds = new Set();
  const duplicates = [];

  function walk(dir) {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, e.name);
      if (e.isDirectory()) walk(full);
      else if (e.name.endsWith('.test.js')) {
        const content = fs.readFileSync(full, 'utf8');
        const matches = content.match(/\b(WEB|AND|API|DB|INT|VAL|AUTH|SEC|PERF|ACC|REL|AI)-\d{3}\b/g) || [];
        const localSeen = new Set();
        for (const id of matches) {
          if (localSeen.has(id)) continue; // references in same test block (it title + id property)
          localSeen.add(id);
          const prefix = id.split('-')[0];
          if (allIds.has(id)) {
            duplicates.push(`${id} (${e.name})`);
          } else {
            allIds.add(id);
            if (idsByPrefix[prefix]) idsByPrefix[prefix].add(id);
          }
        }
      }
    }
  }

  walk(testsDir);
  return { idsByPrefix, total: allIds.size, duplicates };
}

if (require.main === module) {
  const { idsByPrefix, total, duplicates } = scanUniqueTestIds();
  console.log('=== Test Case Inventory Coverage Verification ===');
  let failed = false;
  for (const p of PREFIXES) {
    const count = idsByPrefix[p].size;
    const min = MINIMUMS[p];
    const ok = count >= min;
    if (!ok) failed = true;
    console.log(`${p.padEnd(5)} : ${String(count).padStart(3)} / min ${String(min).padStart(3)} [${ok ? 'OK' : 'BELOW MIN'}]`);
  }
  console.log(`TOTAL UNIQUE TEST CASES: ${total} (minimum required: 400)`);
  if (duplicates.length > 0) {
    console.warn(`Duplicates across files: ${duplicates.join(', ')}`);
  }
  if (total < 400 || failed) {
    process.exit(1);
  }
}

module.exports = { scanUniqueTestIds };
