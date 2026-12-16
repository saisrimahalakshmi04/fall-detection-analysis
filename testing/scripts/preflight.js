const { execSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const { config, assertIsolatedEnvironment } = require('../config/env');
const { getAdminConnection } = require('../utilities/db-helper');

function tryExec(cmd) {
  try {
    return { ok: true, out: execSync(cmd, { stdio: ['ignore', 'pipe', 'pipe'] }).toString().trim() };
  } catch (e) {
    return { ok: false, out: (e.stdout ? e.stdout.toString() : '') + (e.stderr ? e.stderr.toString() : e.message) };
  }
}

async function runPreflight() {
  console.log('=== Safe Fall QA Preflight Verification ===');
  assertIsolatedEnvironment();
  console.log(`[OK] Isolated target enforced (DB=${config.db.database}, API=${config.apiBaseUrl})`);

  const checks = [];
  checks.push({ name: 'Node.js', ...tryExec('node -v') });
  checks.push({ name: 'npm', ...tryExec('npm -v') });
  checks.push({ name: 'Java', ...tryExec('java -version 2>&1') });

  const phpBin = fs.existsSync('C:\\xampp1\\php\\php.exe') ? 'C:\\xampp1\\php\\php.exe' : 'php';
  checks.push({ name: 'PHP CLI', ...tryExec(`"${phpBin}" -v`) });

  const chromeExists =
    fs.existsSync('C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe') ||
    fs.existsSync('C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe') ||
    tryExec('which google-chrome || which chromium-browser').ok;
  checks.push({ name: 'Chrome Browser', ok: chromeExists, out: chromeExists ? 'Found' : 'Not found' });

  const edgeExists = fs.existsSync('C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe');
  checks.push({ name: 'Edge Browser', ok: edgeExists, out: edgeExists ? 'Found' : 'Not found' });

  const adbPath = process.env.ANDROID_HOME
    ? path.join(process.env.ANDROID_HOME, 'platform-tools', 'adb.exe')
    : 'C:\\Users\\ADMIN\\AppData\\Local\\Android\\Sdk\\platform-tools\\adb.exe';
  const adbCheck = fs.existsSync(adbPath) ? tryExec(`"${adbPath}" devices`) : tryExec('adb devices');
  const attachedDevices = (adbCheck.out || '')
    .split(/\r?\n/)
    .slice(1)
    .map((l) => l.trim())
    .filter((l) => l && /\tdevice$/.test(l));
  checks.push({
    name: 'Android ADB Devices',
    ok: attachedDevices.length > 0,
    out: attachedDevices.length > 0 ? attachedDevices.join(', ') : 'No attached device/emulator',
  });

  checks.push({
    name: 'Android Debug APK',
    ok: fs.existsSync(config.androidAppPath),
    out: fs.existsSync(config.androidAppPath) ? config.androidAppPath : `Missing (${config.androidAppPath})`,
  });

  let mysqlOk = false;
  let mysqlMsg = '';
  try {
    const conn = await getAdminConnection();
    const [rows] = await conn.query(`SHOW DATABASES LIKE '${config.db.database}'`);
    mysqlOk = rows.length > 0;
    mysqlMsg = mysqlOk ? `Connected; database '${config.db.database}' ready` : `Connected; database '${config.db.database}' not yet created (run npm run setup)`;
    await conn.end();
  } catch (e) {
    mysqlMsg = e.message;
  }
  checks.push({ name: 'MySQL Test DB', ok: mysqlOk, out: mysqlMsg });

  for (const c of checks) {
    console.log(`[${c.ok ? 'PASS' : 'WARN'}] ${c.name}: ${String(c.out).split(/\r?\n/)[0]}`);
  }

  return { checks, attachedDevices };
}

if (require.main === module) {
  runPreflight()
    .then(({ checks }) => {
      const mandatory = ['Node.js', 'PHP CLI', 'MySQL Test DB'];
      const failedMandatory = checks.filter((c) => mandatory.includes(c.name) && !c.ok);
      if (failedMandatory.length > 0) {
        process.exit(1);
      }
      process.exit(0);
    })
    .catch((err) => {
      console.error('[preflight] Fatal:', err.message);
      process.exit(1);
    });
}

module.exports = { runPreflight };
