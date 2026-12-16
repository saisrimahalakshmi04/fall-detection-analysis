const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const axios = require('axios');
const { config, assertIsolatedEnvironment } = require('../config/env');

async function waitForHttp(url, timeoutMs = 25000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    try {
      const r = await axios.get(url, { timeout: 1500, validateStatus: () => true });
      if (r.status > 0 && r.status < 500) return true;
    } catch {
      // retry
    }
    await new Promise((r) => setTimeout(r, 400));
  }
  throw new Error(`Timed out waiting for ${url}`);
}

async function isUp(url) {
  try {
    const r = await axios.get(url, { timeout: 1000, validateStatus: () => true });
    return r.status > 0 && r.status < 500;
  } catch {
    return false;
  }
}

async function startIsolatedServers() {
  assertIsolatedEnvironment();
  const procs = [];

  if (!(await isUp(`${config.apiBaseUrl}/index.php`))) {
    const logsDir = path.join(config.testingRoot, 'reports', 'logs');
    fs.mkdirSync(logsDir, { recursive: true });
    const httpdExe = 'C:\\xampp1\\apache\\bin\\httpd.exe';

    if (fs.existsSync(httpdExe) && fs.existsSync('C:\\xampp1\\php\\php8apache2_4.dll')) {
      const docRoot = config.isolatedBackendDir.replace(/\\/g, '/');
      const pidFile = path.join(logsDir, 'httpd-test.pid').replace(/\\/g, '/');
      const errLog = path.join(logsDir, 'httpd-test-error.log').replace(/\\/g, '/');
      const confPath = path.join(logsDir, 'httpd-test.conf');
      const conf = [
        'ServerRoot "C:/xampp1/apache"',
        `ServerName 127.0.0.1:${config.isolatedBackendPort}`,
        `Listen 127.0.0.1:${config.isolatedBackendPort}`,
        `PidFile "${pidFile}"`,
        `ErrorLog "${errLog}"`,
        'LoadModule authz_core_module modules/mod_authz_core.so',
        'LoadModule dir_module modules/mod_dir.so',
        'LoadModule mime_module modules/mod_mime.so',
        'LoadFile "C:/xampp1/php/php8ts.dll"',
        'LoadModule php_module "C:/xampp1/php/php8apache2_4.dll"',
        'PHPINIDir "C:/xampp1/php"',
        '<FilesMatch "\\.php$">',
        '    SetHandler application/x-httpd-php',
        '</FilesMatch>',
        'DirectoryIndex index.php',
        `DocumentRoot "${docRoot}"`,
        `<Directory "${docRoot}">`,
        '    AllowOverride All',
        '    Require all granted',
        '</Directory>',
        'ThreadsPerChild 32',
        'MaxConnectionsPerChild 0',
      ].join('\n');
      fs.writeFileSync(confPath, conf, 'ascii');

      const apacheProc = spawn(httpdExe, ['-f', confPath], {
        cwd: 'C:\\xampp1\\apache',
        stdio: 'ignore',
        windowsHide: true,
      });
      procs.push(apacheProc);
      await waitForHttp(`${config.apiBaseUrl}/index.php`, 15000);
      console.log(`[servers] Isolated Apache+PHP backend listening on ${config.apiBaseUrl}`);
    } else {
      const phpExe = fs.existsSync('C:\\xampp1\\php\\php.exe') ? 'C:\\xampp1\\php\\php.exe' : 'php';
      const backendLog = fs.createWriteStream(path.join(logsDir, 'isolated-php-backend.log'), { flags: 'a' });
      const phpProc = spawn(phpExe, ['-S', `127.0.0.1:${config.isolatedBackendPort}`, '-t', config.isolatedBackendDir], {
        cwd: config.isolatedBackendDir,
        stdio: ['ignore', 'pipe', 'pipe'],
        windowsHide: true,
      });
      phpProc.stdout.pipe(backendLog);
      phpProc.stderr.pipe(backendLog);
      procs.push(phpProc);
      await waitForHttp(`${config.apiBaseUrl}/index.php`, 15000);
      console.log(`[servers] Isolated PHP built-in backend listening on ${config.apiBaseUrl}`);
    }
  }

  if (!(await isUp(config.webBaseUrl))) {
    const webDir = path.join(config.workspaceRoot, 'web-app');
    const viteJs = path.join(webDir, 'node_modules', 'vite', 'bin', 'vite.js');
    const webLog = fs.createWriteStream(path.join(config.testingRoot, 'reports', 'logs', 'isolated-vite-web.log'), { flags: 'a' });
    const webProc = spawn(process.execPath, [viteJs, '--host', '127.0.0.1', '--port', String(config.webPort), '--strictPort'], {
      cwd: webDir,
      env: {
        ...process.env,
        VITE_BACKEND_TARGET: config.apiBaseUrl,
        VITE_CCTV_SERVICE_TARGET: config.aiServiceUrl,
      },
      stdio: ['ignore', 'pipe', 'pipe'],
      windowsHide: true,
    });
    webProc.stdout.pipe(webLog);
    webProc.stderr.pipe(webLog);
    procs.push(webProc);
    await waitForHttp(config.webBaseUrl, 25000);
    console.log(`[servers] Isolated Web app listening on ${config.webBaseUrl}`);
  }

  return async function stopServers() {
    for (const p of procs) {
      try {
        if (process.platform === 'win32' && p.pid) {
          require('child_process').execSync(`taskkill /PID ${p.pid} /T /F`, { stdio: 'ignore' });
        } else {
          p.kill('SIGTERM');
        }
      } catch {
        // ignore
      }
    }
  };
}

module.exports = { startIsolatedServers };
