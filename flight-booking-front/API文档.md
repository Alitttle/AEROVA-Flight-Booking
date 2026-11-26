# 航班查询与机票预订系统 — API 接口文档

> 版本：v1.0 | 基础路径：`http://localhost:8080/api`

---

## 通用说明

### 请求格式
- Content-Type: `application/json`
- 认证方式：请求头 `Authorization: Bearer <token>`

### 响应格式
```json
{
  "code": 200,       // 200成功 / 400参数错误 / 401未认证 / 403无权限 / 500服务器错误
  "message": "success",
  "data": {}
}
```

---

## 一、用户模块

### 1.1 用户注册

```
POST /api/user/register
```

**请求体：**

```json
{
  "username": "zhangsan",
  "password": "123456",
  "phone": "13800138000"
}
```

**响应：**

```json
{
  "code": 200,
  "message": "注册成功",
  "data": null
}
```

---

### 1.2 用户登录

```
POST /api/user/login
```

**请求体：**

```json
{
  "username": "zhangsan",
  "password": "123456"
}
```

**响应：**

```json
{
  "code": 200,
  "message": "登录成功",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiIs...",
    "userInfo": {
      "id": 1,
      "username": "zhangsan",
      "role": "user",
      "phone": "13800138000"
    }
  }
}
```

> 管理员测试账号：`admin` / `admin123`

---

### 1.3 获取用户信息

```
GET /api/user/info
Authorization: Bearer <token>
```

**响应：**

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "username": "zhangsan",
    "phone": "13800138000",
    "email": "zhangsan@example.com",
    "role": "user",
    "createTime": "2026-06-01 12:00:00"
  }
}
```

---

### 1.4 修改用户信息

```
PUT /api/user/info
Authorization: Bearer <token>
```

**请求体：**

```json
{
  "phone": "13900139000",
  "email": "newemail@example.com"
}
```

---

## 二、航班查询模块

### 2.1 航班查询

```
POST /api/flights/query
```

**请求体（按城市查询）：**
```json
{
  "departure": "北京",
  "destination": "上海",
  "date": "2026-07-01"
}
```

**请求体（按航班号查询）：**
```json
{
  "flightNo": "CA1234",
  "date": "2026-07-01"
}
```

**请求体（含高级筛选）：**
```json
{
  "departure": "北京",
  "destination": "上海",
  "date": "2026-07-01",
  "airline": "中国国际航空",
  "timeRange": "morning",
  "priceMin": 500,
  "priceMax": 2000,
  "isDirect": true,
  "baggage": "20kg"
}
```

**响应：**

```json
{
  "code": 200,
  "message": "查询成功",
  "data": {
    "total": 8,
    "flights": [
      {
        "id": 1,
        "flightNo": "CA1234",
        "airline": "中国国际航空",
        "departure": "北京",
        "destination": "上海",
        "departureTime": "2026-07-01 08:00",
        "arrivalTime": "2026-07-01 10:30",
        "duration": 150,
        "price": 1280,
        "seatsAvailable": 45,
        "status": "准点",
        "onTimeRate": 92,
        "isDirect": true,
        "baggageAllowance": "20kg",
        "aircraft": "Boeing 737-800",
        "departureWeather": "晴 25°C",
        "destinationWeather": "多云 22°C"
      }
    ]
  }
}
```

**字段说明：**

| 字段 | 类型 | 说明 |
|------|------|------|
| duration | int | 飞行时长（分钟） |
| status | string | 准点 / 延误 / 取消 |
| isDirect | boolean | true=直飞，false=中转 |
| seatsAvailable | int | 0 表示已售罄 |

---

### 2.2 航班详情

```
GET /api/flight/{id}
```

**响应：**

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "flightNo": "CA1234",
    "airline": "中国国际航空",
    "departure": "北京",
    "destination": "上海",
    "departureTime": "2026-07-01 08:00",
    "arrivalTime": "2026-07-01 10:30",
    "duration": 150,
    "price": 1280,
    "seatsAvailable": 45,
    "status": "准点",
    "onTimeRate": 92,
    "isDirect": true,
    "baggageAllowance": "20kg",
    "aircraft": "Boeing 737-800",
    "departureWeather": "晴 25°C",
    "destinationWeather": "多云 22°C"
  }
}
```

---

### 2.3 城市列表

```
GET /api/cities
```

**响应：**

```json
{
  "code": 200,
  "data": [
    { "code": "BJS", "name": "北京" },
    { "code": "SHA", "name": "上海" },
    { "code": "CAN", "name": "广州" }
  ]
}
```

---

### 2.4 航空公司列表

```
GET /api/airlines
```

---

## 三、机票预订模块

### 3.1 创建订单

```
POST /api/orders/create
Authorization: Bearer <token>
```

**请求体：**

```json
{
  "flightId": 1,
  "cabin": "economy",
  "passengers": [
    {
      "name": "张三",
      "idType": "idcard",
      "idNumber": "110101199001011234",
      "type": "adult"
    },
    {
      "name": "张小三",
      "idType": "idcard",
      "idNumber": "110101202001011234",
      "type": "child",
      "birthday": "2020-05-15",
      "linkedAdultIndex": 0
    }
  ],
  "contact": {
    "name": "张三",
    "phone": "13800138000",
    "email": "zhangsan@example.com"
  },
  "seatPreference": ["window"],
  "totalPrice": 1920
}
```

**响应：**

```json
{
  "code": 200,
  "message": "订单创建成功",
  "data": {
    "orderId": 10001,
    "orderNo": "ORD202607010001",
    "totalPrice": 1920,
    "status": "待选座"
  }
}
```

**乘客类型价格规则：**

| 类型 | 说明 | 票价比例 |
|------|------|----------|
| adult | 成人 | 100% |
| child | 儿童 (2-12岁) | 50% |
| infant | 婴儿 (<2岁) | 10% |

---

### 3.2 获取航班座位图

```
GET /api/flight/{id}/seats
Authorization: Bearer <token>
```

**响应：**

```json
{
  "code": 200,
  "data": {
    "flightId": 1,
    "cabins": [
      {
        "type": "business",
        "name": "商务舱",
        "rows": [
          {
            "row": 1,
            "seats": [
              { "id": 101, "label": "A", "status": "available", "isWindow": true, "isAisle": false, "price": 3200 },
              { "id": 102, "label": "B", "status": "available", "isWindow": false, "isAisle": true, "price": 3200 },
              { "id": 103, "label": "C", "status": "available", "isWindow": false, "isAisle": true, "price": 3200 },
              { "id": 104, "label": "D", "status": "available", "isWindow": true, "isAisle": false, "price": 3200 }
            ]
          }
        ]
      },
      {
        "type": "economy",
        "name": "经济舱",
        "rows": [
          {
            "row": 15,
            "seats": [
              { "id": 1501, "label": "A", "status": "available", "isWindow": true, "isAisle": false, "price": 1280 },
              { "id": 1502, "label": "B", "status": "sold", "isWindow": false, "isAisle": false, "price": 1280 },
              { "id": 1503, "label": "C", "status": "available", "isWindow": false, "isAisle": true, "price": 1280 },
              { "id": 1504, "label": "D", "status": "available", "isWindow": false, "isAisle": true, "price": 1280 },
              { "id": 1505, "label": "E", "status": "available", "isWindow": false, "isAisle": false, "price": 1280 },
              { "id": 1506, "label": "F", "status": "blocked", "isWindow": true, "isAisle": false, "price": 1280 }
            ]
          }
        ]
      }
    ]
  }
}
```

**座位状态说明：**

| 状态 | 说明 | 前端颜色 |
|------|------|----------|
| available | 可选 | 🟢 绿色 |
| sold | 已售 | 🔴 红色 |
| blocked | 不可选（紧急出口等） | ⬛ 灰色 |
| locked | 临时锁定（并发控制） | 🟡 黄色 |

---

### 3.3 确认座位并完成预订

```
POST /api/orders/confirm-seats
Authorization: Bearer <token>
```

**请求体：**

```json
{
  "orderId": 10001,
  "seats": [
    { "passengerName": "张三", "seatId": 1501 },
    { "passengerName": "张小三", "seatId": 1503 }
  ]
}
```

**响应：**

```json
{
  "code": 200,
  "message": "座位确认成功，预订完成",
  "data": {
    "orderId": 10001,
    "status": "已出票"
  }
}
```

---

### 3.4 加入排队队列

```
POST /api/orders/queue
Authorization: Bearer <token>
```

**请求体：**

```json
{
  "flightId": 1,
  "passengers": [{ "name": "李四", "idType": "idcard", "idNumber": "...", "type": "adult" }],
  "contact": { "name": "李四", "phone": "13900139000" }
}
```

**响应：**

```json
{
  "code": 200,
  "message": "已加入排队队列，您的排队号为 5，预计等待 10 分钟",
  "data": { "queueNumber": 5 }
}
```

---

## 四、订单与退改签模块

### 4.1 我的订单列表

```
GET /api/orders?status=已出票
Authorization: Bearer <token>
```

**响应：**

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "orderNo": "ORD202607010001",
      "flightNo": "CA1234",
      "airline": "中国国际航空",
      "departure": "北京",
      "destination": "上海",
      "departureTime": "2026-07-01 08:00",
      "arrivalTime": "2026-07-01 10:30",
      "passengerName": "张三",
      "seatNo": "15A",
      "price": 1280,
      "status": "已出票",
      "createTime": "2026-06-25 14:30:00"
    }
  ]
}
```

**订单状态：**
`待支付` → `待选座` → `已出票` → `已完成` / `已取消` / `已改签`

---

### 4.2 订单详情

```
GET /api/orders/{id}
Authorization: Bearer <token>
```

---

### 4.3 申请退票

```
POST /api/orders/refund
Authorization: Bearer <token>
```

**请求体：**

```json
{
  "orderId": 10001,
  "reason": "行程变更"
}
```

**响应：**

```json
{
  "code": 200,
  "message": "退票申请成功",
  "data": {
    "orderId": 10001,
    "originalPrice": 1280,
    "refundFee": 128,
    "refundAmount": 1152,
    "status": "已退款"
  }
}
```

**退票手续费规则：**

| 距起飞时间 | 手续费率 |
|-----------|----------|
| > 24 小时 | 10% |
| 2-24 小时 | 20% |
| < 2 小时 | 30% |

---

### 4.4 申请改签

```
POST /api/orders/change
Authorization: Bearer <token>
```

**请求体：**

```json
{
  "orderId": 10001,
  "newFlightId": 5,
  "reason": "行程变更"
}
```

**响应：**

```json
{
  "code": 200,
  "message": "改签成功",
  "data": {
    "orderId": 10001,
    "newOrderId": 10002,
    "changeFee": 64,
    "priceDiff": 200,
    "totalPay": 264
  }
}
```

**改签费用计算：**
`总费用 = 改签手续费（票价的5%）+ 新航班差价（新价 - 原价，负数则退差）`

---

### 4.5 退改签政策查询

```
GET /api/refund-policy/{airlineId}
```

**响应：**

```json
{
  "code": 200,
  "data": {
    "airlineId": 1,
    "airline": "中国国际航空",
    "refundPolicy": [
      { "hoursBeforeDeparture": 24, "feeRate": 10 },
      { "hoursBeforeDeparture": 2, "feeRate": 20 },
      { "hoursBeforeDeparture": 0, "feeRate": 30 }
    ],
    "changeFeeRate": 5,
    "description": "起飞前24小时以上退票收取10%手续费"
  }
}
```

---

## 五、管理后台模块

> 所有管理后台接口需要管理员权限（`role = admin`）

### 5.1 航班管理

#### 新增/更新航班

```
POST /api/admin/flights/save
Authorization: Bearer <admin_token>
```

**请求体：**

```json
{
  "id": null,
  "flightNo": "CA9999",
  "airline": "中国国际航空",
  "departure": "北京",
  "destination": "上海",
  "departureTime": "2026-07-15 08:00",
  "arrivalTime": "2026-07-15 10:30",
  "price": 1500,
  "seatsAvailable": 180,
  "status": "准点",
  "isDirect": true,
  "aircraft": "Boeing 787",
  "baggageAllowance": "23kg"
}
```

> `id` 为 null 时新增，不为 null 时更新

---

#### 下架航班

```
POST /api/admin/flights/offline
Authorization: Bearer <admin_token>
```

**请求体：**

```json
{
  "id": 1
}
```

---

### 5.2 订单管理

#### 所有订单列表

```
GET /api/admin/orders?status=已出票&orderNo=ORD2026
Authorization: Bearer <admin_token>
```

#### 取消订单

```
POST /api/admin/orders/cancel
Authorization: Bearer <admin_token>
```

**请求体：**

```json
{
  "orderId": 10001,
  "reason": "管理员取消"
}
```

---

### 5.3 用户管理

#### 用户列表

```
GET /api/admin/users?username=zhang
Authorization: Bearer <admin_token>
```

**响应：**

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "username": "zhangsan",
      "phone": "13800138000",
      "email": "zhangsan@example.com",
      "role": "user",
      "status": "active",
      "orderCount": 5,
      "createTime": "2026-06-01"
    }
  ]
}
```

#### 启用/禁用用户

```
PUT /api/admin/users/{id}/status
Authorization: Bearer <admin_token>
```

**请求体：**

```json
{
  "status": "disabled"
}
```

> status: `active` / `disabled`

---

### 5.4 数据报表

#### 每日营收

```
GET /api/admin/reports/daily?startDate=2026-06-01&endDate=2026-06-25
Authorization: Bearer <admin_token>
```

**响应：**

```json
{
  "code": 200,
  "data": [
    { "date": "2026-06-01", "orderCount": 120, "revenue": 156000, "avgPrice": 1300 }
  ]
}
```

#### 运营汇总

```
GET /api/admin/reports/summary
Authorization: Bearer <admin_token>
```

**响应：**

```json
{
  "code": 200,
  "data": {
    "totalOrders": 3256,
    "totalRevenue": 4218600,
    "avgPrice": 1295,
    "refundRate": 4.2,
    "changeRate": 6.8,
    "avgOccupancy": 78.5
  }
}
```

#### 热门航线排行

```
GET /api/admin/reports/route-rank?limit=5
Authorization: Bearer <admin_token>
```

**响应：**

```json
{
  "code": 200,
  "data": [
    { "route": "北京-上海", "orderCount": 320, "revenue": 416000 }
  ]
}
```

---

## 附录 A：状态码说明

| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 |
| 401 | 未登录 / Token 过期 |
| 403 | 无权限（非管理员访问管理接口） |
| 409 | 冲突（如并发购票座位被抢） |
| 500 | 服务器内部错误 |

---

## 附录 B：前端对接说明

前端 Axios 已封装 (`utils/request.js`)，使用方式：

```javascript
import request from '@/utils/request'

// GET 请求
const res = await request.get('/orders', { params: { status: '已出票' } })

// POST 请求
const res = await request.post('/flights/query', { departure: '北京', destination: '上海', date: '2026-07-01' })
```

切换真实后端：删除 `src/utils/mock.js`，Vite 代理会自动转发到 `http://localhost:8080/api`。

---

> 文档编写日期：2026-06-25 | 作者：蕾姆（为罗兹瓦尔宅邸的主人效力）
