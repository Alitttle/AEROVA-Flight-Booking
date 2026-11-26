import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import test from 'node:test'
import { api, baseURL, contact, demoFlights, passenger, registerTestUser } from './demo-client.mjs'

const require = createRequire(import.meta.url)
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')

async function assertFitsMobile(page, screen) {
  const { clientWidth, scrollWidth } = await page.evaluate(() => ({
    clientWidth: document.documentElement.clientWidth,
    scrollWidth: document.documentElement.scrollWidth
  }))
  assert.ok(scrollWidth <= clientWidth + 1, `${screen} 横向溢出：${scrollWidth}px > ${clientWidth}px`)
}

function observeResponse(page, path, method = 'GET') {
  return page.waitForResponse(response => {
    const url = new URL(response.url())
    return url.origin === baseURL && url.pathname === path && response.request().method() === method
  })
}

test('往返和多城市表单可查询并切换真实演示航段', { timeout: 60_000 }, async t => {
  const { date } = await api('/flights/demo')
  const followingDate = new Date(Date.parse(date) + 86_400_000).toISOString().slice(0, 10)
  const browser = await chromium.launch({ channel: process.env.FLIGHT_BROWSER_CHANNEL || undefined })
  t.after(() => browser.close())
  const page = await browser.newPage({ viewport: { width: 1440, height: 1100 }, timezoneId: 'Asia/Shanghai' })
  page.setDefaultTimeout(10_000)

  async function openSearch(mode) {
    await page.goto(baseURL)
    await page.getByRole('heading', { name: '演示航线' }).waitFor()
    await page.locator('.trip-modes').getByText(mode, { exact: true }).click()
  }

  async function assertLeg(routeName) {
    await page.getByRole('button', { name: new RegExp(routeName) }).click()
    await page.getByRole('heading', { name: routeName.replace(' → ', ' ') }).waitFor()
    await page.locator('.flight-card').first().waitFor()
  }

  await openSearch('往返')
  await page.getByRole('heading', { level: 1, name: '下一站，去哪儿？' }).waitFor()
  const returnDate = page.getByLabel('返程日期', { exact: true })
  await returnDate.click()
  await page.getByRole('button', { name: '下个月', exact: true }).waitFor()
  await returnDate.fill(followingDate)
  await returnDate.press('Enter')
  await page.getByRole('button', { name: '查询航班', exact: true }).click()
  await page.getByRole('heading', { name: '北京 上海' }).waitFor()
  await assertLeg('上海 → 北京')

  await openSearch('多城市')
  const firstDestination = page.locator('.query-form > .el-form-item').filter({ hasText: '到达城市' }).getByRole('combobox')
  await firstDestination.click()
  const listId = await firstDestination.getAttribute('aria-controls')
  assert.ok(listId, '到达城市下拉框应关联这段行程的选项')
  await page.locator(`[id="${listId}"]`).getByRole('option', { name: '杭州', exact: true }).click()
  await page.locator('#leg-city-0').selectOption('北京')
  await page.locator('#leg-date-0').fill(followingDate)
  await page.locator('#leg-date-0').press('Enter')
  await page.getByRole('button', { name: '查询航班', exact: true }).click()
  await page.getByRole('heading', { name: '北京 杭州' }).waitFor()
  await assertLeg('杭州 → 北京')
})

test('手机端完成查票、确认出票、管理行程和更新资料', { timeout: 120_000 }, async t => {
  const [flight] = await demoFlights()
  const browser = await chromium.launch({ channel: process.env.FLIGHT_BROWSER_CHANNEL || undefined })
  t.after(() => browser.close())
  const user = await registerTestUser()
  const page = await browser.newPage({
    viewport: { width: 390, height: 844 },
    isMobile: true,
    hasTouch: true,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai'
  })
  page.setDefaultTimeout(15_000)

  const demoData = observeResponse(page, '/api/flights/demo')
  await page.goto(baseURL)
  assert.equal((await (await demoData).json()).code, 200)
  await page.getByRole('heading', { name: '航班查询' }).waitFor()
  await assertFitsMobile(page, '首页')
  await page.getByRole('button', { name: '查询航班', exact: true }).click()

  const flightCard = page.locator('.flight-card').filter({ hasText: flight.flightNo })
  const book = flightCard.getByRole('button', { name: '预订', exact: true })
  await book.waitFor()
  await assertFitsMobile(page, '查询结果页')
  await book.click()

  await page.waitForURL(/\/login(?:\?|$)/)
  await page.getByPlaceholder('请输入用户名').fill(user.username)
  await page.getByPlaceholder('请输入密码').fill(user.password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL(url => url.pathname === `/booking/${flight.id}`)
  await page.getByPlaceholder('请输入姓名', { exact: true }).fill(passenger.name)
  await page.getByPlaceholder('请输入证件号码', { exact: true }).fill(passenger.idNumber)
  await page.getByPlaceholder('姓名', { exact: true }).fill(contact.name)
  await page.getByPlaceholder('手机号', { exact: true }).fill(contact.phone)
  await page.getByPlaceholder('邮箱', { exact: true }).fill(contact.email)
  await assertFitsMobile(page, '预订页')
  await page.getByRole('button', { name: '提交订单并选择座位' }).click()

  const seat = page.locator('button.seat-available:not(.seat-blocked)').first()
  await seat.waitFor()
  await assertFitsMobile(page, '选座页')
  assert.match(await seat.getAttribute('aria-label'), /\d+[A-Z]/)
  await seat.focus()
  await seat.press('Space')
  await page.getByRole('button', { name: '确认座位并跳转支付' }).click()
  await page.waitForURL(/\/payment\/\d+/)
  const orderId = Number(new URL(page.url()).pathname.split('/').at(-1))
  const pay = page.getByRole('button', { name: '模拟支付并出票' })
  await pay.waitFor()
  await assertFitsMobile(page, '支付页')
  await pay.click()
  const payDialog = page.getByRole('dialog', { name: '模拟支付确认' })
  await payDialog.getByText(/本次操作不会扣款/).waitFor()
  const ticketResponse = observeResponse(page, `/api/orders/${orderId}`)
  await payDialog.getByRole('button', { name: '确认支付' }).click()

  await page.waitForURL(url => url.pathname === `/booking-confirmation/${orderId}`)
  const ticket = await (await ticketResponse).json()
  assert.equal(ticket.code, 200)
  assert.equal(ticket.data.status, '已出票')
  await page.getByRole('heading', { name: '已完成模拟出票' }).waitFor()
  await page.getByText(flight.flightNo, { exact: true }).waitFor()
  await page.getByText(ticket.data.orderNo, { exact: false }).waitFor()
  await assertFitsMobile(page, '出票确认页')
  await page.getByRole('link', { name: '查看我的行程' }).click()
  await page.waitForURL(/\/my-orders/)
  await page.getByRole('heading', { name: '我的行程' }).waitFor()
  const orderCard = page.locator('.order-card').filter({ hasText: flight.flightNo })
  await orderCard.getByText('已出票', { exact: true }).waitFor()
  await assertFitsMobile(page, '订单页')
  const tripSearch = page.getByRole('searchbox', { name: '搜索行程' })
  await tripSearch.fill('没有匹配的测试航班')
  await page.getByRole('heading', { name: '没有找到匹配的行程' }).waitFor()
  await tripSearch.fill(flight.flightNo)
  await orderCard.getByText('已出票', { exact: true }).waitFor()

  const quotePath = `/api/orders/${orderId}/refund-quote`
  await page.route(`**${quotePath}`, route => route.abort(), { times: 1 })
  await orderCard.locator('summary').click()
  await orderCard.getByRole('link', { name: '申请退票' }).click()
  await page.getByText('无法获取退票报价，请重试。', { exact: true }).waitFor()
  const refund = page.getByRole('button', { name: '确认退票', exact: true })
  assert.ok(await refund.isDisabled(), '无有效报价时应禁止提交退票')
  await assertFitsMobile(page, '退票报价失败')

  const quoteResponse = observeResponse(page, quotePath)
  await page.getByRole('button', { name: '重试报价' }).click()
  const quote = await (await quoteResponse).json()
  assert.equal(quote.code, 200)
  const amountLabel = `¥${quote.data.refundAmount}`
  const amount = page.locator('.refund-amount')
  await amount.waitFor()
  assert.equal(await amount.innerText(), amountLabel)
  await assertFitsMobile(page, '退票报价页')
  await refund.click()
  const dialog = page.getByRole('dialog', { name: '确认退票' })
  await dialog.getByText(`预计退还 ${amountLabel}`, { exact: false }).waitFor()

  const refundResponse = observeResponse(page, '/api/orders/refund', 'POST')
  await dialog.getByRole('button', { name: '确认', exact: true }).click()
  const response = await refundResponse
  assert.equal(response.request().postDataJSON().expectedRefundAmount, quote.data.refundAmount)
  const confirmed = await response.json()
  assert.equal(confirmed.code, 200)
  assert.equal(confirmed.data.refundAmount, quote.data.refundAmount)
  await page.getByText(`退票成功，退款金额 ${amountLabel}`, { exact: true }).waitFor()
  await orderCard.getByText('已取消', { exact: true }).waitFor()
  await page.getByRole('button', { name: '已取消', exact: true }).click()
  await orderCard.getByText('已取消', { exact: true }).waitFor()

  await page.getByRole('button', { name: '菜单', exact: true }).click()
  await page.getByRole('link', { name: '个人资料', exact: true }).click()
  await page.waitForURL(url => url.pathname === '/profile')
  await page.getByRole('heading', { name: '个人资料' }).waitFor()
  const phone = page.getByLabel('手机号', { exact: true })
  const email = page.getByLabel('邮箱', { exact: true })
  await phone.waitFor()
  await assertFitsMobile(page, '个人资料页')
  await phone.fill('123')
  await email.fill('错误地址')
  const save = page.getByRole('button', { name: '保存资料' })
  await save.click()
  await page.getByText('请输入有效的 11 位手机号。', { exact: true }).waitFor()
  await page.getByText('请输入有效的邮箱地址。', { exact: true }).waitFor()

  const profile = { phone: '19900000001', email: 'updated-qa@example.test' }
  await phone.fill(profile.phone)
  await email.fill(profile.email)
  const saveProfileResponse = observeResponse(page, '/api/user/info', 'PUT')
  await save.click()
  assert.equal((await (await saveProfileResponse).json()).code, 200)
  await page.getByRole('status').filter({ hasText: '个人资料已保存' }).waitFor()
  await page.reload()
  await phone.waitFor()
  assert.equal(await phone.inputValue(), profile.phone)
  assert.equal(await email.inputValue(), profile.email)
})
