import { AxeBuilder } from '@axe-core/playwright'
import { expect } from '@playwright/test'
import { begin, finish, open, play, scene, test, tick } from './show'

test('the people in line see that a move is written, and what it says only after the move', async ({ page }) => {
  await open(page, '&view=both')
  await begin(page)
  for (let move = 0; move < 12; move++) {
    const line = page.locator('.page .line').last()
    await expect(line.locator('.word')).toHaveClass(/sealed/)
    expect(await line.innerHTML()).not.toMatch(/LEFT|MIDDLE|RIGHT/)
    await page.keyboard.press('ArrowRight')
    await expect(line.locator('.word')).not.toHaveClass(/sealed/)
    await expect(line.locator('.mark')).toHaveText(/^(LEFT|MIDDLE|RIGHT)$/)
    await tick(page, 900)
    if ((await scene(page)) !== 'PLAY') break
  }
})

test('the bar is as wide for every mark', async ({ page }) => {
  await open(page, '&view=both')
  await begin(page)
  const widths = new Set<number>()
  for (let move = 0; move < 8; move++) {
    widths.add(await page.locator('.page .line').last().locator('.word').evaluate(word => word.getBoundingClientRect().width))
    await page.keyboard.press(move % 2 ? 'ArrowLeft' : 'ArrowRight')
    await tick(page, 900)
  }
  expect(widths.size).toBe(1)
})

test('a wrong line is corrected in red, and the counts follow', async ({ page }) => {
  await open(page, '&view=both')
  await begin(page)
  await play(page)
  const off = await page.locator('.page:not(.last) .line.off').count()
  const written = await page.locator('.page:not(.last) .line.written').count()
  expect(off).toBeGreaterThan(0)
  await expect(page.locator('.page:not(.last) .line.off').first().locator('svg.red path').first()).toBeAttached()
  const [left, right] = await page.locator('.tally b').allTextContents()
  await expect(page.locator('.page:not(.last) .points')).toHaveText(/^[\d,]+ points$/)
  // Old lines leave the page, so the counts can only be higher.
  expect(Number(left)).toBeGreaterThanOrEqual(written)
  expect(Number(right)).toBeGreaterThanOrEqual(off)
})

test('no line runs off the page', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 720 })
  await open(page, '&view=both')
  await begin(page)
  await play(page)
  const over = await page.locator('.page:not(.last) .line').evaluateAll(lines =>
    lines.filter(line => [...line.children].some(child => child.getBoundingClientRect().right > line.closest('.page')!.getBoundingClientRect().right * .985)).length)
  expect(over).toBe(0)
})

test('a second window follows the show, even when it opens in the middle', async ({ page, context }) => {
  await open(page)
  await begin(page)
  for (const key of ['ArrowLeft', 'ArrowRight', 'ArrowLeft']) {
    await page.keyboard.press(key)
    await tick(page, 1000)
  }
  const queue = await context.newPage()
  await queue.goto('/?view=page')
  await expect(queue.locator('.line.written, .line.off')).toHaveCount(3)
  await page.keyboard.press('ArrowDown')
  await expect(queue.locator('.line.written, .line.off')).toHaveCount(4)
})

test('a window that opens while a line is written shows its bar', async ({ page, context }) => {
  await open(page)
  await begin(page)
  await page.keyboard.press('ArrowLeft')
  await tick(page, 1000)
  const queue = await context.newPage()
  await queue.goto('/?view=page')
  await expect(queue.locator('.line')).toHaveCount(2)
  await expect(queue.locator('.line').last().locator('.word')).toHaveClass(/sealed/)
})

test('a window that opens in act two says so', async ({ page, context }) => {
  await open(page)
  await begin(page)
  await play(page)
  while ((await scene(page)) !== 'PLAY') await tick(page, 100)
  await tick(page, 100)
  const queue = await context.newPage()
  await queue.goto('/?view=page')
  await expect(queue.locator('.folio .act')).toHaveText('ACT TWO')
})

test('a wait does not tell the other screen what the machine expected', async ({ page }) => {
  await open(page)
  await page.evaluate(() => {
    const heard: unknown[] = []
    new BroadcastChannel('off-script').onmessage = event => heard.push(JSON.parse(event.data))
    Object.assign(window, { heard })
  })
  await begin(page)
  for (const key of ['ArrowRight', 'ArrowLeft', 'ArrowRight', 'ArrowLeft', 'ArrowRight']) {
    await page.keyboard.press(key)
    await tick(page, 800)
  }
  await tick(page, 2600)
  const beats = () => page.evaluate(() => (window as unknown as { heard: { beat?: { from: string, move?: string | null, read: string } }[] }).heard.flatMap(it => it.beat ?? []))
  await expect.poll(async () => (await beats()).length).toBeGreaterThan(5)
  const waited = (await beats()).filter(beat => !beat.move)
  expect(waited.length).toBeGreaterThan(0)
  // All it says is where the player stands, which everybody sees.
  for (const beat of waited) expect(beat.read).toBe(beat.from)
})

test('the board starts empty after midnight, without a touch', async ({ page }) => {
  await page.clock.install({ time: new Date(2027, 2, 9, 23, 50) })
  await open(page, '&view=both')
  await finish(page)
  await page.keyboard.type('ZED')
  await page.keyboard.press('Enter')
  await tick(page, 9500)
  await expect(page.locator('.page .cast li .who')).toHaveText('ZED')
  await page.clock.setSystemTime(new Date(2027, 2, 10, 0, 1))
  await tick(page, 25_000)
  await expect(page.locator('.page .nobody')).toBeVisible()
})

test('the newest name is on the line\'s screen, however long the board', async ({ page, context }) => {
  await open(page)
  await finish(page)
  await page.keyboard.type('NEW')
  await page.keyboard.press('Enter')
  // Twenty better runs, signed before.
  await page.evaluate(() => {
    const ledger = JSON.parse(localStorage.getItem('off-script.ledger')!)
    const last = ledger.board.credits[0]
    ledger.board.credits = [...Array.from({ length: 20 }, (_, i) => ({ ...last, id: `run${i}`, name: 'TOP', score: last.score + 100 + i })), last]
    localStorage.setItem('off-script.ledger', JSON.stringify(ledger))
    window.dispatchEvent(new StorageEvent('storage', { key: 'off-script.ledger' }))
  })
  await tick(page, 9500)
  const queue = await context.newPage()
  for (const size of [{ width: 1920, height: 1080 }, { width: 800, height: 600 }, { width: 700, height: 1000 }]) {
    await queue.setViewportSize(size)
    await queue.goto('/?view=page')
    const newest = queue.locator('.cast li.new')
    await expect(newest.locator('.who')).toHaveText('NEW')
    const [name, board] = await Promise.all([newest.boundingBox(), queue.locator('.cast').boundingBox()])
    expect(name!.y + name!.height).toBeLessThanOrEqual(board!.y + board!.height + 1)
    expect(await queue.locator('.cast li').count()).toBeGreaterThan(3)
  }
})

test('staff can set the run to beat, remove a run and export the day', async ({ page, context }) => {
  await open(page)
  await finish(page)
  await page.keyboard.type('ZED')
  await page.keyboard.press('Enter')
  const desk = await context.newPage()
  await desk.goto('/?view=staff')
  await expect(desk.locator('tbody tr')).toHaveCount(1)
  await expect(desk.locator('.day li').first()).toHaveText(/^1 player\. The busiest hour was \d\d:00 to \d\d:00, with 1\.$/)
  await expect(desk.locator('.hours li')).toHaveCount(1)
  await desk.getByRole('button', { name: 'Make it the run to beat' }).click()
  await expect(desk.getByRole('button', { name: 'To beat (undo)' })).toBeVisible()
  const download = desk.waitForEvent('download')
  await desk.getByRole('button', { name: /Download/ }).click()
  expect((await download).suggestedFilename()).toMatch(/^off-script-\d{4}-\d\d-\d\d\.csv$/)
  await desk.getByRole('button', { name: 'Remove' }).click()
  await expect(desk.getByText('Nobody has signed yet.')).toBeVisible()
  expect(await page.evaluate(() => window.offScript.signed())).toBe(0)
})

test('a contact is asked for only when staff turn it on, and needs a tick', async ({ page, context }) => {
  const desk = await context.newPage()
  await desk.goto('/?view=staff')
  await desk.getByLabel('Ask players for an email').check()
  await open(page)
  await finish(page)
  await page.keyboard.type('ZED')
  await page.keyboard.press('Enter')
  await page.getByLabel('Email, optional').fill('fan@example.com')
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.locator('.last .hint')).toHaveText('Tick the box, or leave the line empty.')
  await page.locator('.agree input').check()
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.locator('.last .ask')).toContainText('ZED, you are 1st')
  await desk.getByRole('button', { name: 'Forget all contacts' }).click()
  expect(await page.evaluate(() => localStorage.getItem('off-script.ledger'))).not.toContain('example.com')
})

test('the script prints on one page, with every line on it', async ({ page }) => {
  await open(page)
  await finish(page)
  await page.keyboard.type('ZED')
  await page.keyboard.press('Enter')
  const lines = await page.locator('.last .line').count()
  await page.emulateMedia({ media: 'print' })
  const seen = await page.locator('.last .line').evaluateAll(all => all.filter(line => {
    const box = line.getBoundingClientRect()
    return box.width > 80 && box.height > 8
  }).length)
  expect(seen).toBe(lines)
  await expect(page.locator('.last')).toHaveCSS('opacity', '1')
  await expect(page.locator('.last .ask')).toContainText('ZED')
  await expect(page.locator('.last .done')).toBeHidden()
  const pdf = await page.pdf({ preferCSSPageSize: true })
  expect(pdf.toString('latin1').match(/\/Type\s*\/Page\b/g)).toHaveLength(1)
})

for (const [name, path] of [['the line\'s screen', '/?view=page'], ['the staff desk', '/?view=staff']]) {
  test(`${name} has no accessibility faults`, async ({ page }) => {
    await page.goto(path)
    await expect(page.locator('.page, .desk')).toBeVisible()
    const report = await new AxeBuilder({ page }).analyze()
    expect(report.violations.map(fault => `${fault.id}: ${fault.nodes[0]?.html}`)).toEqual([])
  })
}

test('the player\'s last page has no accessibility faults', async ({ page }) => {
  await open(page)
  await finish(page)
  await page.waitForTimeout(800)
  const report = await new AxeBuilder({ page }).analyze()
  expect(report.violations.map(fault => `${fault.id}: ${fault.nodes[0]?.html}`)).toEqual([])
})
