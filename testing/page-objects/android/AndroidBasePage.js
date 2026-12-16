const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');
const { remote } = require('webdriverio');
const { config } = require('../../config/env');
const { BlockedTestError } = require('../../utilities/test-registry');

function getAdbPath() {
  const candidate = 'C:\\Users\\ADMIN\\AppData\\Local\\Android\\Sdk\\platform-tools\\adb.exe';
  return fs.existsSync(candidate) ? `"${candidate}"` : 'adb';
}

function getAttachedAndroidDevices() {
  try {
    const out = execSync(`${getAdbPath()} devices`, { stdio: ['ignore', 'pipe', 'pipe'] }).toString();
    return out
      .split(/\r?\n/)
      .slice(1)
      .map((l) => l.trim())
      .filter((l) => l && /\tdevice$/.test(l))
      .map((l) => l.split(/\s+/)[0]);
  } catch {
    return [];
  }
}

class AndroidBasePage {
  constructor(driver = null) {
    this.driver = driver;
  }

  static async createDriverIfReady() {
    if (!fs.existsSync(config.androidAppPath)) {
      throw new BlockedTestError(`Android debug APK missing at ${config.androidAppPath}`, 'Missing debug APK');
    }
    const devices = getAttachedAndroidDevices();
    if (devices.length === 0) {
      throw new BlockedTestError(
        'BLOCKED: No Android emulator (AVD/system-image) or physical USB device attached to ADB.',
        'Android device/emulator unavailable'
      );
    }
    const u = new URL(config.appiumServerUrl);
    const driver = await remote({
      protocol: u.protocol.replace(':', ''),
      hostname: u.hostname,
      port: Number(u.port || 4723),
      path: '/',
      logLevel: 'error',
      capabilities: {
        platformName: 'Android',
        'appium:automationName': 'UiAutomator2',
        'appium:deviceName': devices[0],
        'appium:udid': devices[0],
        'appium:app': config.androidAppPath,
        'appium:appPackage': config.androidPackage,
        'appium:appActivity': config.androidActivity,
        'appium:autoGrantPermissions': true,
        'appium:noReset': false,
        'appium:newCommandTimeout': 120,
      },
    });
    return driver;
  }

  ensureDriver() {
    if (!this.driver) {
      throw new BlockedTestError(
        'BLOCKED: Appium WebdriverIO session not started (no attached Android device or emulator).',
        'Android device/emulator unavailable'
      );
    }
  }

  async findByText(text, timeout = 8000) {
    this.ensureDriver();
    const el = await this.driver.$(`android=new UiSelector().textContains("${text}")`);
    await el.waitForDisplayed({ timeout });
    return el;
  }

  async findByContentDesc(desc, timeout = 8000) {
    this.ensureDriver();
    const el = await this.driver.$(`~${desc}`);
    await el.waitForDisplayed({ timeout });
    return el;
  }

  async tapText(text) {
    const el = await this.findByText(text);
    await el.click();
  }

  async saveScreenshot(filename) {
    this.ensureDriver();
    const dir = path.join(config.testingRoot, 'reports', 'screenshots', 'android');
    fs.mkdirSync(dir, { recursive: true });
    const full = path.join(dir, filename);
    await this.driver.saveScreenshot(full);
    return path.relative(config.testingRoot, full).replace(/\\/g, '/');
  }

  async captureLogcat(filename) {
    const devices = getAttachedAndroidDevices();
    if (devices.length === 0) return '';
    const dir = path.join(config.testingRoot, 'reports', 'logs');
    fs.mkdirSync(dir, { recursive: true });
    const full = path.join(dir, filename);
    const out = execSync(`${getAdbPath()} -s ${devices[0]} logcat -d -t 200`).toString();
    fs.writeFileSync(full, out, 'utf8');
    return path.relative(config.testingRoot, full).replace(/\\/g, '/');
  }
}

module.exports = {
  AndroidBasePage,
  getAttachedAndroidDevices,
};
