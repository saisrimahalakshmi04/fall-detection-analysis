const { config } = require('./config/env');

exports.config = {
  runner: 'local',
  hostname: new URL(config.appiumServerUrl).hostname,
  port: Number(new URL(config.appiumServerUrl).port || 4723),
  path: '/',
  specs: ['./tests/android/**/*.test.js'],
  maxInstances: 1,
  capabilities: [
    {
      platformName: 'Android',
      'appium:automationName': 'UiAutomator2',
      'appium:deviceName': config.androidDeviceName,
      'appium:platformVersion': config.androidPlatformVersion,
      'appium:app': config.androidAppPath,
      'appium:appPackage': config.androidPackage,
      'appium:appActivity': config.androidActivity,
      'appium:autoGrantPermissions': true,
      'appium:noReset': false,
      'appium:newCommandTimeout': 120,
    },
  ],
  logLevel: 'warn',
  bail: 0,
  waitforTimeout: 10000,
  connectionRetryTimeout: 60000,
  connectionRetryCount: 1,
  framework: 'mocha',
  mochaOpts: {
    ui: 'bdd',
    timeout: 60000,
  },
};
