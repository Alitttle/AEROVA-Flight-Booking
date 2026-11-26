import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { extname } from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'

const require = createRequire(import.meta.url)
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const origin = 'https://aerova.test'
const dist = new URL('../flight-booking-front/dist/', import.meta.url)
const types = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.jpg': 'image/jpeg', '.svg': 'image/svg+xml' }

for (const width of [1440, 320]) {
  test(`中英文切换保留搜索与表单，刷新后仍生效（${width}px）`, async context => {
    const browser = await chromium.launch({ channel: process.env.FLIGHT_BROWSER_CHANNEL || undefined })
    context.after(() => browser.close())
    const page = await browser.newPage({ viewport: { width, height: 900 }, locale: 'en-US', serviceWorkers: 'block' })
    page.setDefaultTimeout(6000)
    const queries = []
    const chatRequests = []
    const errors = []
    page.on('pageerror', error => errors.push(error.message))
    await page.route('**/*', async route => {
      const url = new URL(route.request().url())
      if (url.origin !== origin) return route.abort()
      if (url.pathname === '/api/flights/demo') {
        return route.fulfill({ json: { code: 200, data: { departure: '北京', destination: '上海', date: '2099-06-12' } } })
      }
      if (url.pathname === '/api/flights/query') {
        queries.push(route.request().postDataJSON())
        return route.fulfill({ json: { code: 200, data: { flights: [] } } })
      }
      if (url.pathname === '/api/ai/chat') {
        chatRequests.push(route.request().postDataJSON())
        return route.fulfill({ json: { code: 200, data: { reply: '抱歉，未找到 北京→上海 的航班，请换个条件试试~', flights: [] } } })
      }
      if (url.pathname.startsWith('/api/')) return route.abort()
      const relative = url.pathname.startsWith('/assets/') || extname(url.pathname) ? url.pathname.slice(1) : 'index.html'
      return route.fulfill({ path: fileURLToPath(new URL(relative, dist)), contentType: types[extname(relative)] })
    })

    const toEnglish = page.getByRole('button', { name: 'Switch to English' })
    const toChinese = page.getByRole('button', { name: '切换到简体中文' })
    await page.goto(origin)
    await page.getByRole('heading', { name: '演示航线' }).waitFor()
    await page.locator('#cabin-choice').selectOption('business')
    await toEnglish.click()
    await page.getByRole('heading', { name: 'Where to next?' }).waitFor()
    assert.equal(await page.locator('html').getAttribute('lang'), 'en')
    assert.equal(await page.title(), 'Home · AEROVA')
    assert.equal(await page.locator('#cabin-choice').inputValue(), 'business')
    assert.equal(await page.locator('#cabin-choice option:checked').innerText(), 'Business')
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth))

    await page.getByRole('button', { name: 'Open booking assistant' }).click()
    await page.getByPlaceholder('Try “Beijing to Shanghai tomorrow”').fill('Beijing to Shanghai tomorrow')
    await page.getByRole('button', { name: 'Send', exact: true }).click()
    await page.getByText('No flights match your search. Try another route or date.').waitFor()
    assert.equal(chatRequests[0].message, '北京 到 上海 明天')
    await page.getByRole('button', { name: 'Close booking assistant' }).click()

    const date = page.getByPlaceholder('Select a date', { exact: true })
    await date.click()
    await page.getByRole('button', { name: 'Next Month', exact: true }).waitFor()
    await date.press('Escape')
    await page.getByRole('button', { name: 'Search flights', exact: true }).click()
    await page.getByRole('heading', { name: 'Beijing Shanghai' }).waitFor()
    assert.ok(queries.some(q => q.departure === '北京' && q.destination === '上海' && q.date === '2099-06-12'))

    await page.goto(origin + '/login')
    await page.reload()
    const username = page.getByPlaceholder('Enter your username')
    await username.fill('bilingual-passenger')
    await page.locator('form button[type=submit]').click()
    await page.locator('.el-form-item__error').filter({ hasText: 'Enter your password' }).waitFor()
    await toChinese.click()
    assert.equal(await page.getByPlaceholder('请输入用户名').inputValue(), 'bilingual-passenger')
    await page.locator('.el-form-item__error').filter({ hasText: '请输入密码' }).waitFor()
    assert.equal(await page.title(), '登录 · AEROVA')
    assert.deepEqual(errors, [])
  })
}
