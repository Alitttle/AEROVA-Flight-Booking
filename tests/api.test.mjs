import assert from 'node:assert/strict'
import test from 'node:test'
import { api, contact, demoFlights, passenger, registerTestUser, request } from './demo-client.mjs'

function economySeats(seatMap) {
  return seatMap.cabins.find(cabin => cabin.type === 'economy').rows.flatMap(row => row.seats)
}

test('查航班、选座、模拟出票，再按服务端报价退票', { timeout: 90_000 }, async t => {
  const flights = await demoFlights({ includeToday: true })
  const flight = [...flights].sort((a, b) => a.departureTime.localeCompare(b.departureTime))[0]
  const user = await registerTestUser()
  const { token } = await api('/user/login', { body: user })
  const getOrder = id => api(`/orders/${id}`, { token })
  let orderId, seat, quote

  await t.test('用有效航班和真实座位完成一次模拟出票', async () => {
    const seatMap = await api(`/flight/${flight.id}/seats`)
    seat = economySeats(seatMap).find(seat => seat.status === 'available')
    assert.ok(seat, '演示航班没有可用经济舱座位')

    const created = await api('/orders/create', {
      token,
      body: { flightId: flight.id, cabin: 'economy', passengers: [passenger], contact }
    })
    orderId = created.orderId
    assert.equal(created.status, '待选座')
    const seatLabel = `${seat.seatRow}${seat.seatCol}`
    await api('/orders/confirm-seats', {
      token,
      body: { orderId, seats: [{ passengerName: passenger.name, type: passenger.type, seatId: seat.id, seatLabel }] }
    })
    const pending = await getOrder(orderId)
    assert.equal(pending.status, '待支付')
    assert.equal(pending.seatNo, seatLabel)
    await api(`/orders/${orderId}/pay`, { token, body: {} })
    const issued = await getOrder(orderId)
    assert.equal(issued.status, '已出票')
    assert.equal(issued.flightNo, flight.flightNo)
  })

  await t.test('报价采用对应的时间档位，旧金额不得改变订单', async () => {
    assert.ok(orderId, '出票步骤未产出有效订单')
    const issued = await getOrder(orderId)
    quote = await api(`/orders/${orderId}/refund-quote`, { token })
    const hours = (Date.parse(`${issued.departureTime.replace(' ', 'T')}+08:00`) - Date.now()) / 3_600_000
    const expectedRate = hours > 24 ? 10 : hours > 2 ? 20 : 30
    assert.equal(quote.orderId, orderId)
    assert.equal(quote.originalPrice, issued.price)
    assert.equal(quote.feeRate, expectedRate)
    assert.equal(quote.refundFee, Math.trunc(issued.price * expectedRate / 100))
    assert.equal(quote.refundAmount, issued.price - quote.refundFee)

    const { payload } = await request('/orders/refund', {
      token,
      body: { orderId, expectedRefundAmount: quote.refundAmount + 1 }
    })
    assert.equal(payload.code, 409)
    assert.equal((await getOrder(orderId)).status, '已出票')
  })

  await t.test('实际退票金额等于报价，已占座位重新可选', async () => {
    assert.ok(quote, '报价步骤未返回退款金额')
    const confirmed = await api('/orders/refund', { token, body: { orderId, expectedRefundAmount: quote.refundAmount } })
    assert.equal(confirmed.refundFee, quote.refundFee)
    assert.equal(confirmed.refundAmount, quote.refundAmount)
    assert.equal((await getOrder(orderId)).status, '已取消')
    const updated = economySeats(await api(`/flight/${flight.id}/seats`)).find(candidate => candidate.id === seat.id)
    assert.equal(updated.status, 'available')
  })
})
