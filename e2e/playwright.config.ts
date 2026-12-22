import { defineConfig } from '@playwright/test'

// The tests open the finished web files. Build them first: ./gradlew :stage:jsBrowserDistribution
export default defineConfig({
  testDir: '.',
  // A build server has no graphics card and draws every picture on the processor.
  timeout: process.env.CI ? 180_000 : 60_000,
  expect: { timeout: 10_000 },
  fullyParallel: true,
  workers: process.env.CI ? 2 : 3,
  forbidOnly: true,
  reporter: process.env.CI ? [['list'], ['github']] : 'list',
  use: {
    baseURL: 'http://127.0.0.1:4173',
    viewport: { width: 960, height: 600 },
    launchOptions: {
      executablePath: process.env.CHROME || undefined,
      args: ['--mute-audio', '--ignore-gpu-blocklist', ...(process.env.CI ? ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] : ['--enable-gpu'])],
    },
  },
  webServer: { command: 'node serve.mjs 4173', url: 'http://127.0.0.1:4173', reuseExistingServer: !process.env.CI },
})
