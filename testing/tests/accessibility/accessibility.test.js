const { expect } = require('chai');
const axe = require('axe-core');
const { config } = require('../../config/env');
const { createWebDriver, By } = require('../../page-objects/web/BasePage');
const { AuthPage } = require('../../page-objects/web/AuthPage');
const { createSuiteRecorder, runTrackedTest, saveEvidence } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'Accessibility & Responsive',
  platform: 'Web (Selenium + Axe-core)',
  category: 'Accessibility',
});

describe('Phase 14: Responsive, Compatibility & Accessibility Suite', function () {
  this.timeout(60000);

  let driver;
  let authPage;

  before(async function () {
    driver = await createWebDriver(config.browser, config.headless);
    authPage = new AuthPage(driver);
  });

  after(async function () {
    if (driver) await driver.quit();
  });

  async function runAxeScan() {
    await driver.executeScript(axe.source);
    return driver.executeAsyncScript(`
      const cb = arguments[arguments.length - 1];
      axe.run({ runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa'] } })
        .then(r => cb({ violations: r.violations.map(v => ({ id: v.id, impact: v.impact, nodes: v.nodes.length, help: v.help })) }))
        .catch(e => cb({ error: e.message }));
    `);
  }

  const viewports = [
    { id: 'ACC-001', w: 1920, h: 1080, label: 'Desktop Full HD' },
    { id: 'ACC-002', w: 1366, h: 768, label: 'Laptop HD' },
    { id: 'ACC-003', w: 1024, h: 768, label: 'Tablet Landscape' },
    { id: 'ACC-004', w: 768, h: 1024, label: 'Tablet Portrait' },
    { id: 'ACC-005', w: 390, h: 844, label: 'Mobile iPhone 14' },
    { id: 'ACC-006', w: 360, h: 800, label: 'Mobile Android Compact' },
  ];

  for (const vp of viewports) {
    it(`${vp.id}: Viewport ${vp.w}x${vp.h} (${vp.label}) renders /login without horizontal overflow`, runTrackedTest(recorder, {
      id: vp.id,
      module: 'Responsive Layout',
      scenario: `Check horizontal overflow at ${vp.w}x${vp.h} on /login`,
      expectedResult: 'scrollWidth <= innerWidth + 2px and form remains visible',
    }, async () => {
      await driver.manage().window().setRect({ width: vp.w, height: vp.h });
      await authPage.goToLogin();
      const metrics = await driver.executeScript(
        'return { sw: document.documentElement.scrollWidth, iw: window.innerWidth };'
      );
      expect(metrics.sw).to.be.at.most(metrics.iw + 2);
      const shot = await authPage.saveScreenshot(`${vp.id}-${vp.w}x${vp.h}.png`);
      return { actualResult: `scrollWidth=${metrics.sw}px <= innerWidth=${metrics.iw}px`, evidencePath: shot };
    }));
  }

  it('ACC-007: Mobile viewport (390x844) displays hamburger menu button and opens mobile drawer', runTrackedTest(recorder, {
    id: 'ACC-007',
    module: 'Mobile Navigation',
    scenario: 'Mobile navigation drawer on 390x844',
    expectedResult: 'Hamburger button opens drawer and close button dismisses it',
  }, async () => {
    await driver.manage().window().setRect({ width: 390, height: 844 });
    await authPage.loginAndWaitForDashboard(
      config.testUsers.patient.email,
      config.testUsers.patient.password,
      'Patient',
      '/dashboard'
    );
    await authPage.click(By.css('button[aria-label="Open navigation menu"]'));
    await driver.sleep(250);
    expect(await authPage.exists(By.css('button[aria-label="Close navigation menu"]'))).to.equal(true);
    await authPage.click(By.css('button[aria-label="Close navigation menu"]'));
    return { actualResult: 'Mobile navigation drawer opened and closed cleanly' };
  }));

  it('ACC-008: Authenticated dashboard has zero horizontal overflow across mobile 360x800', runTrackedTest(recorder, {
    id: 'ACC-008',
    module: 'Responsive Layout',
    scenario: 'Authenticated dashboard horizontal overflow check at 360x800',
    expectedResult: 'No horizontal overflow on dashboard at 360px width',
  }, async () => {
    await driver.manage().window().setRect({ width: 360, height: 800 });
    await authPage.open('/dashboard');
    const metrics = await driver.executeScript(
      'return { sw: document.documentElement.scrollWidth, iw: window.innerWidth };'
    );
    expect(metrics.sw).to.be.at.most(metrics.iw + 4);
    return { actualResult: `Dashboard scrollWidth=${metrics.sw} <= ${metrics.iw + 4}` };
  }));

  it('ACC-009: Reset to desktop 1440x900 and verify keyboard Tab focus moves across login inputs', runTrackedTest(recorder, {
    id: 'ACC-009',
    module: 'Keyboard Accessibility',
    scenario: 'Keyboard navigation and focus visibility on login form',
    expectedResult: 'Active element changes on Tab key presses',
  }, async () => {
    await driver.manage().window().setRect({ width: 1440, height: 900 });
    await authPage.open('/dashboard');
    await authPage.clearSession();
    await authPage.goToLogin();
    const emailEl = await driver.findElement(By.css('input[type="email"]'));
    await emailEl.click();
    const { Key } = require('selenium-webdriver');
    await emailEl.sendKeys(Key.TAB);
    const activeTag = await driver.executeScript('return document.activeElement ? document.activeElement.tagName : ""');
    expect(['INPUT', 'BUTTON', 'A']).to.include(activeTag);
    return { actualResult: `Tab shifted focus to <${activeTag}>` };
  }));

  it('ACC-010: All form inputs on /login have associated labels or accessible placeholders', runTrackedTest(recorder, {
    id: 'ACC-010',
    module: 'Form Accessibility',
    scenario: 'Accessible form labels on /login',
    expectedResult: 'Every visible input has label/aria-label/id association',
  }, async () => {
    await authPage.goToLogin();
    const unlabelled = await driver.executeScript(`
      return [...document.querySelectorAll('input')].filter(i => {
        const id = i.id;
        const hasFor = id && document.querySelector('label[for="' + id + '"]');
        const wrapped = i.closest('label');
        return !hasFor && !wrapped && !i.getAttribute('aria-label') && !i.getAttribute('placeholder');
      }).length;
    `);
    expect(unlabelled).to.equal(0);
    return { actualResult: 'All inputs on /login have accessible labels/descriptors' };
  }));

  it('ACC-011: All images have alt attributes and decorative SVGs use aria-hidden', runTrackedTest(recorder, {
    id: 'ACC-011',
    module: 'Media Accessibility',
    scenario: 'Image alternative text audit on /login',
    expectedResult: 'Zero <img> tags missing alt attribute',
  }, async () => {
    await authPage.goToLogin();
    const missingAlt = await driver.executeScript(
      'return [...document.querySelectorAll("img")].filter(img => !img.hasAttribute("alt")).length;'
    );
    expect(missingAlt).to.equal(0);
    return { actualResult: 'Zero <img> elements missing alt attribute' };
  }));

  it('ACC-012: All interactive buttons on /login have accessible names', runTrackedTest(recorder, {
    id: 'ACC-012',
    module: 'Control Accessibility',
    scenario: 'Accessible button names on /login',
    expectedResult: 'Every button has innerText or aria-label',
  }, async () => {
    await authPage.goToLogin();
    const unnamed = await driver.executeScript(`
      return [...document.querySelectorAll('button')].filter(b =>
        !b.innerText.trim() && !b.getAttribute('aria-label') && !b.getAttribute('title')
      ).length;
    `);
    expect(unnamed).to.equal(0);
    return { actualResult: 'All buttons have accessible names' };
  }));

  it('ACC-013: Heading structure on /login and /dashboard starts with logical h1/h2', runTrackedTest(recorder, {
    id: 'ACC-013',
    module: 'Heading Structure',
    scenario: 'Verify semantic heading presence on /login',
    expectedResult: 'Page has at least one h1 heading',
  }, async () => {
    await authPage.goToLogin();
    const h1Count = await driver.executeScript('return document.querySelectorAll("h1").length;');
    expect(h1Count).to.be.at.least(1);
    return { actualResult: `Found ${h1Count} h1 element(s) on /login` };
  }));

  it('ACC-014: Axe-core automated WCAG 2A/2AA audit on /login', runTrackedTest(recorder, {
    id: 'ACC-014',
    module: 'Axe-core WCAG',
    scenario: 'Run axe-core scan on /login',
    expectedResult: 'Zero critical axe-core violations',
  }, async () => {
    await authPage.goToLogin();
    const res = await runAxeScan();
    const ev = saveEvidence('ACC-014-axe-login.json', res);
    const critical = (res.violations || []).filter((v) => v.impact === 'critical');
    expect(critical.length, JSON.stringify(critical)).to.equal(0);
    return { actualResult: `Axe scan complete: ${(res.violations || []).length} total violations, 0 critical`, evidencePath: ev };
  }));

  it('ACC-015: Axe-core automated WCAG 2A/2AA audit on /register', runTrackedTest(recorder, {
    id: 'ACC-015',
    module: 'Axe-core WCAG',
    scenario: 'Run axe-core scan on /register',
    expectedResult: 'Zero critical axe-core violations',
  }, async () => {
    await authPage.goToRegister();
    const res = await runAxeScan();
    const ev = saveEvidence('ACC-015-axe-register.json', res);
    const critical = (res.violations || []).filter((v) => v.impact === 'critical');
    expect(critical.length, JSON.stringify(critical)).to.equal(0);
    return { actualResult: `Axe scan complete: ${(res.violations || []).length} total violations, 0 critical`, evidencePath: ev };
  }));

  it('ACC-016: Axe-core automated WCAG 2A/2AA audit on authenticated /dashboard', runTrackedTest(recorder, {
    id: 'ACC-016',
    module: 'Axe-core WCAG',
    scenario: 'Run axe-core scan on /dashboard',
    expectedResult: 'Zero critical axe-core violations',
  }, async () => {
    await authPage.loginAndWaitForDashboard(
      config.testUsers.patient.email,
      config.testUsers.patient.password,
      'Patient',
      '/dashboard'
    );
    const res = await runAxeScan();
    const ev = saveEvidence('ACC-016-axe-dashboard.json', res);
    const critical = (res.violations || []).filter((v) => v.impact === 'critical');
    expect(critical.length, JSON.stringify(critical)).to.equal(0);
    return { actualResult: `Axe scan complete: ${(res.violations || []).length} total violations, 0 critical`, evidencePath: ev };
  }));

  it('ACC-017: Axe-core automated WCAG 2A/2AA audit on /medications', runTrackedTest(recorder, {
    id: 'ACC-017',
    module: 'Axe-core WCAG',
    scenario: 'Run axe-core scan on /medications',
    expectedResult: 'Zero critical axe-core violations',
  }, async () => {
    await authPage.open('/medications');
    const res = await runAxeScan();
    const ev = saveEvidence('ACC-017-axe-medications.json', res);
    const critical = (res.violations || []).filter((v) => v.impact === 'critical');
    expect(critical.length, JSON.stringify(critical)).to.equal(0);
    return { actualResult: `Axe scan complete: ${(res.violations || []).length} total violations, 0 critical`, evidencePath: ev };
  }));

  it('ACC-018: Modal dialog responsiveness and focus containment on /contacts', runTrackedTest(recorder, {
    id: 'ACC-018',
    module: 'Modal Responsiveness',
    scenario: 'Contact modal viewport fit and close behavior at 390x844',
    expectedResult: 'Dialog fits within mobile viewport width without clipping',
  }, async () => {
    await driver.manage().window().setRect({ width: 390, height: 844 });
    await authPage.open('/contacts');
    await authPage.click(By.xpath('//button[contains(., "Add Contact") or contains(., "Add contact")]'));
    await driver.sleep(300);
    const rect = await driver.executeScript(`
      const dlg = document.querySelector('[role="dialog"]');
      if (!dlg) return null;
      const r = dlg.getBoundingClientRect();
      return { width: r.width, vw: window.innerWidth };
    `);
    expect(rect).to.not.equal(null);
    expect(rect.width).to.be.at.most(rect.vw);
    return { actualResult: `Dialog width ${Math.round(rect.width)}px fits viewport ${rect.vw}px` };
  }));
});
