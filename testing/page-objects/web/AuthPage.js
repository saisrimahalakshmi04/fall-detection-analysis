const { BasePage, By, until } = require('./BasePage');

class AuthPage extends BasePage {
  async goToLogin() {
    await this.open('/login');
    await this.waitForVisible(By.css('form'));
  }

  async goToRegister() {
    await this.open('/register');
    await this.waitForVisible(By.css('form'));
  }

  async goToForgotPassword() {
    await this.open('/forgot-password');
    await this.waitForVisible(By.css('form'));
  }

  async selectRole(roleLabel) {
    await this.click(By.xpath(`//button[contains(., "${roleLabel}")]`));
  }

  async login(email, password, role = 'Patient') {
    await this.goToLogin();
    if (role) {
      await this.selectRole(role);
    }
    await this.type(By.css('input[type="email"], input[name="email"]'), email);
    await this.type(By.css('input[type="password"], input[name="password"]'), password);
    await this.click(By.css('button[type="submit"]'));
  }

  async loginAndWaitForDashboard(email, password, role = 'Patient', expectedPath = '/dashboard') {
    await this.login(email, password, role);
    await this.driver.wait(until.urlContains(expectedPath), 15000);
    await this.waitForDocumentReady();
  }

  async register({ fullname, email, phone, password, role = "I'm a patient", acceptTerms = true }) {
    await this.goToRegister();
    if (role) {
      await this.selectRole(role);
    }
    const inputs = await this.driver.findElements(By.css('form input'));
    if (inputs.length >= 4) {
      await inputs[0].clear();
      if (fullname) await inputs[0].sendKeys(fullname);
      await inputs[1].clear();
      if (email) await inputs[1].sendKeys(email);
      await inputs[2].clear();
      if (phone) await inputs[2].sendKeys(phone);
      await inputs[3].clear();
      if (password) await inputs[3].sendKeys(password);
    }
    if (acceptTerms) {
      const cb = await this.driver.findElements(By.css('input[type="checkbox"]'));
      if (cb.length > 0 && !(await cb[0].isSelected())) {
        await cb[0].click();
      }
    }
    await this.click(By.css('button[type="submit"]'));
  }

  async togglePasswordVisibility() {
    const toggleBtn = await this.driver.findElement(
      By.css('button[aria-label*="password" i], button[aria-label*="Show" i], button[aria-label*="Hide" i]')
    );
    await toggleBtn.click();
  }
}

module.exports = { AuthPage };
