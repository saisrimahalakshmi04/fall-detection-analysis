const fs = require('fs');
const path = require('path');
const { Builder, By, until } = require('selenium-webdriver');
const chrome = require('selenium-webdriver/chrome');
const edge = require('selenium-webdriver/edge');
const firefox = require('selenium-webdriver/firefox');
const { config } = require('../../config/env');

async function createWebDriver(browserName = config.browser, headless = config.headless) {
  const browser = (browserName || 'chrome').toLowerCase();
  if (browser === 'edge') {
    const options = new edge.Options();
    if (headless) options.addArguments('--headless=new');
    options.addArguments('--window-size=1440,900', '--no-sandbox', '--disable-dev-shm-usage');
    return new Builder().forBrowser('MicrosoftEdge').setEdgeOptions(options).build();
  }
  if (browser === 'firefox') {
    const options = new firefox.Options();
    if (headless) options.addArguments('-headless');
    options.windowSize({ width: 1440, height: 900 });
    return new Builder().forBrowser('firefox').setFirefoxOptions(options).build();
  }
  const options = new chrome.Options();
  if (headless) options.addArguments('--headless=new');
  options.addArguments('--window-size=1440,900', '--no-sandbox', '--disable-dev-shm-usage', '--disable-gpu');
  return new Builder().forBrowser('chrome').setChromeOptions(options).build();
}

class BasePage {
  constructor(driver) {
    this.driver = driver;
    this.baseUrl = config.webBaseUrl;
  }

  async open(route = '/') {
    const target = route.startsWith('http') ? route : `${this.baseUrl}${route}`;
    await this.driver.get(target);
    await this.waitForDocumentReady();
  }

  async waitForDocumentReady(timeout = 15000) {
    await this.driver.wait(async () => {
      const state = await this.driver.executeScript('return document.readyState');
      return state === 'complete';
    }, timeout);
    // Allow React lazy Suspense fallback to settle if present
    await this.driver.sleep(250);
  }

  async waitForVisible(locator, timeout = 12000) {
    const el = await this.driver.wait(until.elementLocated(locator), timeout);
    await this.driver.wait(until.elementIsVisible(el), timeout);
    return el;
  }

  async click(locator, timeout = 12000) {
    const el = await this.waitForVisible(locator, timeout);
    await this.driver.executeScript('arguments[0].scrollIntoView({block:"center"});', el);
    try {
      await el.click();
    } catch {
      await this.driver.executeScript('arguments[0].click();', el);
    }
    return el;
  }

  async type(locator, text, clearFirst = true) {
    const el = await this.waitForVisible(locator);
    if (clearFirst) {
      await el.clear();
    }
    if (text !== '') {
      await el.sendKeys(text);
    }
    return el;
  }

  async getText(locator) {
    const el = await this.waitForVisible(locator);
    return el.getText();
  }

  async getBodyText() {
    return this.driver.executeScript('return document.body ? document.body.innerText : ""');
  }

  async exists(locator, timeout = 2500) {
    try {
      await this.driver.wait(until.elementLocated(locator), timeout);
      return true;
    } catch {
      return false;
    }
  }

  async getTitle() {
    return this.driver.getTitle();
  }

  async getCurrentUrl() {
    return this.driver.getCurrentUrl();
  }

  async saveScreenshot(filename) {
    const dir = path.join(config.testingRoot, 'reports', 'screenshots', 'web');
    fs.mkdirSync(dir, { recursive: true });
    const full = path.join(dir, filename);
    const b64 = await this.driver.takeScreenshot();
    fs.writeFileSync(full, b64, 'base64');
    return path.relative(config.testingRoot, full).replace(/\\/g, '/');
  }

  async clearSession() {
    await this.driver.executeScript('localStorage.clear(); sessionStorage.clear();');
  }
}

module.exports = {
  By,
  until,
  createWebDriver,
  BasePage,
};
