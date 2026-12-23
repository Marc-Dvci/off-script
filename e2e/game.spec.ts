import { expect, type Page } from '@playwright/test'
import { begin, finish, open, play, scene, test, tick } from './show'

test('a run goes from the title to the board and back to the title', async ({ page }) => {
  await open(page)
  expect(await scene(page)).toBe('HOUSE')
  await finish(page)
  const score = (await page.locator('.last .total').textContent())!.replace(/\D+$/, '')
  await expect(page.locator('.last .verdict')).toHaveText(/The machine wrote \d+ of your \d+ moves\. Luck would write \d+\./)
  await expect(page.locator('.last .rule')).toHaveText('Points come only from moves it did not write.')
  await page.keyboard.type('MRC')
  await page.keyboard.press('Enter')
  await expect(page.locator('.last .ask')).toHaveText('MRC, you are 1st today.')
  await expect(page.locator('.last .cast li .points')).toHaveText(score)
  await tick(page, 9500)
  expect(await scene(page)).toBe('HOUSE')
  await expect(page.locator('.last')).toHaveCount(0)
  await page.evaluate(() => window.offScript.draw())
})

test('three keys are enough to play and to sign', async ({ page }) => {
  await open(page)
  await finish(page)
  await page.keyboard.press('ArrowRight')
  await expect(page.locator('.letter.on .sort')).toHaveText('B')
  for (let letter = 0; letter < 3; letter++) await page.keyboard.press('ArrowDown')
  await expect(page.locator('.last .ask')).toHaveText('BAA, you are 1st today.')
})

test('nothing of one player is left for the next', async ({ page }) => {
  await open(page)
  await finish(page)
  await page.keyboard.type('ONE')
  await page.keyboard.press('Enter')
  await tick(page, 9500)
  await finish(page)
  await expect(page.locator('.letter .sort')).toHaveText(['A', 'A', 'A'])
  await expect(page.locator('.last .line').first().locator('.no')).toHaveText('1')
  await page.keyboard.type('TWO')
  await page.keyboard.press('Enter')
  await expect(page.locator('.last .cast li')).toHaveCount(2)
})

test('a player who walks away gives the stage back', async ({ page }) => {
  await open(page)
  await begin(page)
  await page.keyboard.press('ArrowLeft')
  await tick(page, 12_000)
  expect(await scene(page)).toBe('HOUSE')
})

test('a player who does not sign gives the stage back', async ({ page }) => {
  await open(page)
  await finish(page)
  await tick(page, 26_000)
  expect(await scene(page)).toBe('HOUSE')
  expect(await page.evaluate(() => window.offScript.signed())).toBe(0)
})

test('names a booth does not want are sent back', async ({ page }) => {
  await open(page)
  await finish(page)
  await page.keyboard.type('KKK')
  await page.keyboard.press('Enter')
  await expect(page.locator('.last .hint')).toHaveText('Three other letters, please.')
  await page.keyboard.type('KAI')
  await page.keyboard.press('Enter')
  await expect(page.locator('.last .ask')).toContainText('KAI, you are 1st')
})

test('the stage can be played by touch', async ({ page }) => {
  await open(page)
  const stage = page.locator('canvas')
  await stage.click({ position: { x: 480, y: 300 } })
  await tick(page, 2700)
  expect(await scene(page)).toBe('PLAY')
  for (const x of [100, 800, 480]) {
    await stage.click({ position: { x, y: 400 } })
    await tick(page, 900)
  }
  expect(await page.evaluate(() => window.offScript.waiting())).toBe(true)
})

test('a held key counts once', async ({ page }) => {
  await open(page, '&view=both')
  await begin(page)
  await page.keyboard.down('ArrowLeft')
  for (let i = 0; i < 5; i++) await page.keyboard.down('ArrowLeft')
  await tick(page, 1300)
  await expect(page.locator('.page .line.written, .page .line.off')).toHaveCount(1)
  await page.keyboard.up('ArrowLeft')
})

test('a key held since the game does not sign the script', async ({ page }) => {
  await open(page)
  await begin(page)
  await play(page)
  await tick(page, 6500)
  await play(page)
  await page.keyboard.down('Enter')
  for (let i = 0; i < 40; i++) {
    await page.keyboard.down('Enter')
    await tick(page, 100)
  }
  await expect(page.locator('.last .ask')).toHaveText('Played by')
  expect(await page.evaluate(() => window.offScript.signed())).toBe(0)
  await page.keyboard.up('Enter')
  await page.keyboard.press('Enter')
  await expect(page.locator('.last .ask')).toHaveText('AAA, you are 1st today.')
})

test('a tap or a held arrow as the page appears does not touch the signature', async ({ page }) => {
  await open(page)
  await begin(page)
  await play(page)
  await tick(page, 6500)
  await play(page)
  await page.keyboard.down('ArrowRight')
  while ((await scene(page)) !== 'LAST_PAGE') await tick(page, 50)
  await page.getByRole('button', { name: 'Sign the script' }).click({ force: true })
  for (let i = 0; i < 20; i++) {
    await page.keyboard.down('ArrowRight')
    await tick(page, 100)
  }
  await expect(page.locator('.letter .sort')).toHaveText(['A', 'A', 'A'])
  await expect(page.locator('.last .ask')).toHaveText('Played by')
  await page.keyboard.up('ArrowRight')
  await page.keyboard.press('ArrowRight')
  await expect(page.locator('.letter.on .sort')).toHaveText('B')
})

test('the board is still there after the browser is closed', async ({ page }) => {
  await open(page)
  await finish(page)
  await page.keyboard.type('ZED')
  await page.keyboard.press('Enter')
  await open(page, '&view=both')
  await expect(page.locator('.page .cast li .who')).toHaveText('ZED')
})

test('pictures at almost the same moment do not tear the costume', async ({ page }) => {
  await open(page)
  await begin(page)
  const darkest = () => page.evaluate(() => {
    window.offScript.draw()
    const canvas = document.querySelector('canvas')!
    const small = Object.assign(document.createElement('canvas'), { width: 64, height: 40 })
    const pen = small.getContext('2d')!
    pen.drawImage(canvas, 0, 0, 64, 40)
    const pixels = pen.getImageData(0, 0, 64, 40).data
    let black = 0
    for (let i = 0; i < pixels.length; i += 4) if (pixels[i] + pixels[i + 1] + pixels[i + 2] === 0) black++
    return black
  })
  for (let move = 0; move < 8; move++) {
    await page.keyboard.press(move % 2 ? 'ArrowLeft' : 'ArrowRight')
    for (let i = 0; i < 40; i++) {
      await tick(page, 16)
      await tick(page, 0.000001)
    }
    // A sum that ran away turns whole blocks of the picture pure black, which the grain of the film never is.
    expect(await darkest()).toBeLessThan(40)
  }
})

test('the game runs by its own clock, with sound', async ({ page }) => {
  await page.setViewportSize({ width: 480, height: 300 })
  await page.goto('/?view=both&understudy=3')
  await expect.poll(() => page.evaluate(() => window.offScript?.scene() ?? 'HOUSE'), { timeout: 40_000 }).not.toBe('HOUSE')
  // Without a graphics card it is enough that the show has begun.
  if (!process.env.CI) await expect(page.locator('.page .line.written, .page .line.off').nth(3)).toBeVisible({ timeout: 20_000 })
})

for (const [computer, sound] of [
  ['whose sound runs at another rate', 'const Real = AudioContext; window.AudioContext = class extends Real { constructor(options) { super({ sampleRate: 44100, ...options }) } }'],
  ['without any sound', 'window.AudioContext = class { constructor() { throw new Error("no device") } }'],
]) {
  test(`the first key starts the game on a computer ${computer}`, async ({ page }) => {
    await page.addInitScript(sound)
    await open(page)
    await begin(page)
    await page.keyboard.press('ArrowLeft')
    await tick(page, 800)
    expect(await scene(page)).toBe('PLAY')
  })
}

/** The browser's clock for pictures, moved by hand: each one says that it came `pace.late` milliseconds after the one before. */
const byHand = (late: number) => `window.pace = { late: ${late}, shown: 0 }; let now = 0
  window.requestAnimationFrame = run => window.setTimeout(() => { now = Math.max(now, performance.now()) + pace.late; pace.shown++; run(now) }, 0)`
type Pace = { pace: { late: number; shown: number } }
const scale = (page: Page) => page.evaluate(() => window.offScript.scale())

/** Lets [count] pictures come, [late] milliseconds apart. */
async function pictures(page: Page, count: number, late: number) {
  const until = await page.evaluate(([n, ms]) => { const { pace } = window as unknown as Pace; pace.late = ms; return pace.shown + n }, [count, late])
  await expect.poll(() => page.evaluate(() => (window as unknown as Pace).pace.shown), { timeout: 120_000 }).toBeGreaterThan(until)
}

test('a computer that cannot keep up gets fewer pixels, soon, and more of them when it can', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 200 })
  await page.addInitScript(byHand(250))
  await page.goto('/?sound=off')
  await page.waitForFunction(() => window.offScript !== undefined)
  await expect.poll(() => scale(page), { timeout: 15_000 }).toBeLessThan(.6)
  await pictures(page, 30, 250)
  const least = await scale(page)
  await pictures(page, 400, 20)
  expect(await scale(page)).toBeGreaterThan(least)
})

test('a browser that saves the battery with 30 pictures a second keeps its sharpness', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 200 })
  await page.addInitScript(byHand(16))
  await page.goto('/?sound=off')
  await page.waitForFunction(() => window.offScript !== undefined)
  await pictures(page, 20, 16)
  const before = await scale(page)
  // It tries fewer pixels, sees that they change nothing, and goes back.
  await pictures(page, 150, 1000 / 30)
  expect(await scale(page)).toBeGreaterThanOrEqual(before)
})

test('the game opens without a network after the first visit', async ({ page, context }) => {
  await open(page)
  await page.evaluate(() => navigator.serviceWorker.ready.then(() => undefined))
  await page.reload()
  await page.waitForFunction(() => navigator.serviceWorker.controller !== null)
  await context.setOffline(true)
  await page.reload()
  await page.waitForFunction(() => window.offScript !== undefined)
  await begin(page)
  expect(await play(page)).toBeGreaterThan(20)
})
