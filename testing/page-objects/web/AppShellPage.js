const { BasePage, By, until } = require('./BasePage');

class AppShellPage extends BasePage {
  async navigateSidebar(labelText) {
    await this.click(By.xpath(`//nav//a[contains(., "${labelText}")]`));
    await this.waitForDocumentReady();
  }

  async openRoute(route) {
    await this.open(route);
    await this.waitForDocumentReady();
  }

  async getHeaderTitle() {
    const h2 = await this.waitForVisible(By.css('header h2'));
    return h2.getText();
  }

  async openNotificationsFromTopBar() {
    await this.click(By.css('header a[aria-label="Notifications"]'));
    await this.driver.wait(until.urlContains('/notifications'), 10000);
  }

  async openProfileFromTopBar() {
    await this.click(By.css('header a[href="/profile"]'));
    await this.driver.wait(until.urlContains('/profile'), 10000);
  }

  async logoutViaTopBar() {
    await this.click(By.css('button[aria-label="Sign out"]'));
    const confirmBtn = await this.driver.findElements(
      By.xpath('//button[contains(., "Sign Out") or contains(., "Sign out") or contains(., "Confirm") or contains(., "Log out")]')
    );
    if (confirmBtn.length > 0) {
      await confirmBtn[confirmBtn.length - 1].click();
    }
    await this.driver.wait(until.urlContains('/login'), 10000);
  }

  async getAllSidebarLinks() {
    const els = await this.driver.findElements(By.css('aside nav a[href]'));
    const hrefs = [];
    for (const el of els) {
      const h = await el.getAttribute('href');
      if (h) hrefs.push(h);
    }
    return hrefs;
  }
}

module.exports = { AppShellPage };
