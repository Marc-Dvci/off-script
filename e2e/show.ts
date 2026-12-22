import { expect, test as base, type Page } from '@playwright/test'

declare global {
  interface Window {
    offScript: { tick(ms: number): void; draw(): void; scene(): string; waiting(): boolean; signed(): number; scale(): number }
  }
}

/** Every test also fails on an error in any window it opened. [expected] names the ones a test causes on purpose. */
export const test = base.extend<{ expected: RegExp | null; clean: void }>({
  expected: [null, { option: true }],
  clean: [async ({ context, expected }, use) => {
    const problems: string[] = []
    const note = (text: string) => { if (!expected?.test(text)) problems.push(text) }
    context.on('weberror', error => note(String(error.error())))
    context.on('console', message => { if (message.type() === 'error' || message.text().includes('GL_INVALID')) note(message.text()) })
    await use()
    expect(problems).toEqual([])
  }, { auto: true }],
})

export const KEYS = ['ArrowLeft', 'ArrowDown', 'ArrowRight']

/** Opens the stage with a clock that only moves when the test says so. */
export async function open(page: Page, options = '') {
  await page.goto(`/?clock=manual&sound=off${options}`)
  await page.waitForFunction(() => window.offScript !== undefined)
}

export const tick = (page: Page, ms: number) => page.evaluate(time => window.offScript.tick(time), ms)
export const scene = (page: Page) => page.evaluate(() => window.offScript.scene())

/** Steps up and waits until the first line is written. */
export async function begin(page: Page) {
  await page.keyboard.press('ArrowDown')
  await expect.poll(() => scene(page)).toBe('OPENING')
  await tick(page, 2700)
  expect(await scene(page)).toBe('PLAY')
}

/** Plays with real key presses until the show leaves the play scene. */
export async function play(page: Page, next: (move: number) => number = move => (move * 7 + (move >> 2)) % 3) {
  let move = 0
  while ((await scene(page)) === 'PLAY' && move < 120) {
    await page.keyboard.press(KEYS[next(move++)])
    await tick(page, 700)
  }
  return move
}

/** A whole run, to the page the player signs. */
export async function finish(page: Page) {
  await begin(page)
  await play(page)
  expect(await scene(page)).toBe('INTERVAL')
  await tick(page, 6500)
  await play(page)
  await tick(page, 4000)
  await expect(page.locator('.last .total')).toBeVisible()
}
