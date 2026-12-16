const { AndroidBasePage } = require('./AndroidBasePage');

class AndroidAuthPage extends AndroidBasePage {
  async waitForSplashOrOnboarding() {
    this.ensureDriver();
    await this.driver.pause(1500);
  }

  async selectRole(roleLabel) {
    await this.tapText(roleLabel);
  }

  async login(email, password) {
    this.ensureDriver();
    const fields = await this.driver.$$('android.widget.EditText');
    if (fields.length >= 2) {
      await fields[0].setValue(email);
      await fields[1].setValue(password);
    }
    await this.tapText('Sign In');
  }
}

class AndroidDashboardPage extends AndroidBasePage {
  async openTab(tabLabel) {
    await this.tapText(tabLabel);
  }
}

module.exports = {
  AndroidAuthPage,
  AndroidDashboardPage,
};
