import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'

const target = new URL(process.env.FLIGHT_DEMO_URL || 'http://127.0.0.1:5174')
assert.ok(
  target.protocol === 'http:' && ['127.0.0.1', 'localhost', '[::1]'].includes(target.hostname),
  '回归测试仅允许连接本机演示服务'
)
export const baseURL = target.origin

export const passenger = { name: '回归乘客', type: 'adult', idType: 'passport', idNumber: 'QA000000' }
export const contact = { name: '回归联系人', phone: '19900000000', email: 'qa@example.test' }

export async function request(path, { token, body } = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const response = await fetch(`${baseURL}/api${path}`, {
    method: body === undefined ? 'GET' : 'POST',
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    redirect: 'error',
    signal: AbortSignal.timeout(20_000)
  })
  let payload
  try {
    payload = await response.json()
  } catch {
    assert.fail(`${path} 未返回 JSON (HTTP ${response.status})。请确认独立 demo 服务已启动。`)
  }
  return { response, payload }
}

export async function api(path, options) {
  const { response, payload } = await request(path, options)
  assert.ok(response.ok && payload.code === 200, `${path}: HTTP ${response.status}, code ${payload.code}, ${payload.message}`)
  return payload.data
}

export async function demoFlights({ includeToday = false } = {}) {
  const { departure, destination, date } = await api('/flights/demo')
  assert.equal(departure, '北京', '演示环境握手失败')
  assert.equal(destination, '上海', '演示环境握手失败')
  assert.match(date, /^\d{4}-\d{2}-\d{2}$/)

  const { flights } = await api('/flights/query', {
    body: includeToday ? { departure, destination } : { departure, destination, date }
  })
  const bookable = flights.filter(flight => /^DEMO\d+$/.test(flight.flightNo) && flight.seatsAvailable > 0)
  assert.ok(bookable.length > 0, '演示环境中没有可预订的 DEMO 航班')
  return bookable
}

export async function registerTestUser() {
  const id = randomUUID().replaceAll('-', '')
  const user = { username: `qa_${id.slice(0, 12)}`, password: `Qa!${id}` }
  await api('/user/register', { body: { ...user, phone: contact.phone } })
  return user
}
