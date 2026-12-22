import { spawn, type ChildProcess } from 'node:child_process'
import { existsSync, mkdtempSync, readFileSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { expect, type Page } from '@playwright/test'
import { begin, finish, test, tick } from './show'

// The booth as it runs at an event: the jar itself, and a browser window for each screen.
const jar = join(import.meta.dirname, '../booth/build/libs/off-script-booth.jar')
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java'

class Booth {
  private program?: ChildProcess
  private readonly data = mkdtempSync(join(tmpdir(), 'off-script-'))
  address = ''

  async start(port = '0') {
    expect(existsSync(jar), 'build it first: ./gradlew :booth:boothJar').toBe(true)
    this.program = spawn(java, ['-jar', jar, '--quiet', '--port', port, '--data', this.data])
    this.address = await new Promise((ready, failed) => {
      this.program!.stdout!.on('data', text => {
        const found = /queue's screen:\s+(http:\/\/[^/]+)/.exec(String(text))
        if (found) ready(found[1])
      })
      this.program!.stderr!.on('data', text => failed(new Error(String(text))))
    })
  }

  async kill() {
    const gone = new Promise(done => this.program!.once('exit', done))
    this.program!.kill('SIGKILL')
    await gone
  }

  async close() {
    await this.kill()
    rmSync(this.data, { recursive: true, force: true, maxRetries: 5 })
  }
}

async function stage(page: Page, booth: Booth) {
  await page.goto(`${booth.address}/?clock=manual&sound=off&booth`)
  await page.waitForFunction(() => window.offScript !== undefined)
}

let booth: Booth
// Each test ends by killing the server while its screens are still open.
test.use({ expected: /ERR_(CONNECTION|INCOMPLETE|EMPTY|NETWORK|CONTENT_LENGTH)/ })
test.beforeEach(async () => {
  booth = new Booth()
  await booth.start()
})
test.afterEach(() => booth.close())

test('the queue follows from its own window, and the board reaches it', async ({ page, browser }) => {
  const queue = await (await browser.newContext()).newPage()
  await queue.goto(`${booth.address}/?view=page`)
  await stage(page, booth)
  await expect(queue.locator('.nobody')).toBeVisible()
  await begin(page)
  await expect(queue.locator('.word.sealed')).toBeVisible()
  await page.keyboard.press('ArrowLeft')
  await expect(queue.locator('.line.written, .line.off')).toHaveCount(1)
})

test('the export still has every contact after staff have changed the board', async ({ page, context }) => {
  const desk = await context.newPage()
  await desk.goto(`${booth.address}/?view=staff`)
  await desk.getByLabel('Ask players for an email').check()
  await stage(page, booth)
  await finish(page)
  await page.keyboard.type('ZED')
  await page.keyboard.press('Enter')
  await page.getByLabel('Email, optional').fill('fan@example.com')
  await page.locator('.agree input').check()
  await page.getByRole('button', { name: 'Finish' }).click()
  await desk.getByRole('button', { name: 'Make it the run to beat' }).click()
  await expect(desk.getByRole('button', { name: 'To beat (undo)' })).toBeVisible()
  await desk.waitForTimeout(400) // the news of the change comes back from the server
  const download = desk.waitForEvent('download')
  await desk.getByRole('button', { name: /Download/ }).click()
  expect(readFileSync(await (await download).path(), 'utf8')).toContain('fan@example.com')
})

test('a run goes on, and is saved, when the server is killed in the middle of it', async ({ page, browser }) => {
  const queue = await (await browser.newContext()).newPage()
  await queue.goto(`${booth.address}/?view=page`)
  await stage(page, booth)
  await begin(page)
  for (const key of ['ArrowLeft', 'ArrowRight']) {
    await page.keyboard.press(key)
    await tick(page, 900)
  }
  const port = new URL(booth.address).port
  await booth.kill()
  await page.keyboard.press('ArrowLeft')
  await tick(page, 900)
  await booth.start(port)
  // The queue's screen finds its line again, and catches up with what it missed.
  await expect(queue.locator('.line.written, .line.off')).toHaveCount(3, { timeout: 15_000 })
})

test('a run signed while the server is away reaches the board, even if the window is closed first', async ({ page, context }) => {
  await stage(page, booth)
  await finish(page)
  const port = new URL(booth.address).port
  await booth.kill()
  await page.keyboard.type('OFF')
  await page.keyboard.press('Enter')
  await expect(page.locator('.last .ask')).toHaveText('OFF, you are 1st today.')
  await page.close()
  await booth.start(port)
  const next = await context.newPage()
  await stage(next, booth)
  await expect.poll(async () => (await (await next.request.get(`${booth.address}/booth/ledger`)).json()).board.credits.map((it: { name: string }) => it.name)).toEqual(['OFF'])
})

test('the orders of two windows wait side by side, and the queue\'s window leaves them alone', async ({ page, context }) => {
  await stage(page, booth)
  const desk = await context.newPage()
  await desk.goto(`${booth.address}/?view=staff`)
  await finish(page)
  await context.route('**/booth/orders*', route => route.abort('connectionfailed'))
  await page.keyboard.type('TWO')
  await page.keyboard.press('Enter')
  await desk.getByLabel(/Event name/).fill('Main hall')
  await desk.getByLabel(/Event name/).blur()
  const waiting = () => page.evaluate(() => Object.keys(localStorage).filter(it => it.startsWith('off-script.order.')).length)
  await expect.poll(waiting).toBe(2)
  await Promise.all([page.close(), desk.close()])
  let sent = 0
  await context.unroute('**/booth/orders*')
  context.on('request', request => { if (request.url().includes('/booth/orders')) sent++ })
  const queue = await context.newPage()
  await queue.goto(`${booth.address}/?view=page`)
  await queue.waitForTimeout(600)
  expect(sent).toBe(0)
  const next = await context.newPage()
  await stage(next, booth)
  await expect.poll(async () => {
    const ledger = await (await next.request.get(`${booth.address}/booth/ledger`)).json()
    return [ledger.board.credits.map((it: { name: string }) => it.name).join(), ledger.settings.event]
  }).toEqual(['TWO', 'Main hall'])
})
