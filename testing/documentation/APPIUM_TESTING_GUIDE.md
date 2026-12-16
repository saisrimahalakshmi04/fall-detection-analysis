# APPIUM TESTING GUIDE

- **Driver & Server**: Appium `2.19.0` + `uiautomator2@3.9.4` (in `testing/.appium-home`) + WebdriverIO `9.10.0` (`wdio.conf.js`).
- **APK Build**: `java -Xmx1536m -jar gradle\wrapper\gradle-wrapper.jar assembleDebug --no-daemon` -> `app/build/outputs/apk/debug/app-debug.apk`.
- **Capabilities**: `platformName: Android`, `automationName: UiAutomator2`, `appPackage: com.example.simats`, `appActivity: .MainActivity`.
- **Running on Emulator/Device**: Attach device via USB debugging (`adb devices`) or create an AVD with a system image, start Appium (`APPIUM_HOME=./.appium-home npx appium --port 4723`), then run `npm run test:android`.
- **Blocked Handling**: Without a physical device or AVD system image, `AND-001` verifies the compiled APK while `AND-002..AND-082` are transparently recorded as `BLOCKED`.
