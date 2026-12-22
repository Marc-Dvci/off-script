// Leaves the game alone with its stand-in player, which plays, signs and starts again, on a clock that runs fast.
// Usage, after ./gradlew :stage:jsBrowserDistribution:  node soak.mjs [minutes]
import { spawn } from 'node:child_process'
import { chromium } from '@playwright/test'

const minutes = Number(process.argv[2] ?? 7)
const server = spawn(process.execPath, ['serve.mjs', '4174'], { cwd: import.meta.dirname, stdio: 'inherit' })
await new Promise(ready => setTimeout(ready, 500))
const browser = await chromium.launch({ executablePath: process.env.CHROME || undefined, args: ['--mute-audio', '--enable-gpu', '--ignore-gpu-blocklist'] })
try {
  const page = await browser.newPage({ viewport: { width: 960, height: 540 } })
  let problems = 0
  page.on('pageerror', error => { problems++; console.log(String(error)) })
  page.on('console', message => { if (message.type() !== 'log') { problems++; console.log(message.text()) } })
  await page.goto('http://127.0.0.1:4174/?understudy=5&clock=manual&sound=off&view=both')
  await page.waitForFunction(() => window.offScript)
  const inspector = await page.context().newCDPSession(page)
  const memory = async () => {
    await inspector.send('HeapProfiler.collectGarbage')
    return ((await inspector.send('Runtime.getHeapUsage')).usedSize / 1e6).toFixed(1)
  }
  const end = Date.now() + minutes * 60_000
  let hours = 0
  let shown = 0
  while (Date.now() < end) {
    const runs = await page.evaluate(() => {
      for (let i = 0; i < 120; i++) {
        window.offScript.tick(100)
        window.offScript.draw()
      }
      return window.offScript.signed()
    })
    hours += 12 / 3600
    if (runs >= shown + 20) {
      shown = runs
      console.log(`${runs} runs, ${hours.toFixed(1)} hours of show, ${await memory()} MB`)
    }
  }
  console.log(`${await page.evaluate(() => window.offScript.signed())} runs signed, ${await memory()} MB, ${problems} problems`)
  process.exitCode = problems ? 1 : 0
} finally {
  await browser.close()
  server.kill()
}
