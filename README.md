# AEROVA · 航班查询与预订系统

使用 Vue 3、Spring Boot、MySQL 和 Redis 的航班预订实训项目。演示覆盖查航班、填写乘机人、选座、模拟出票和退票。

## 本地演示

需要 Java 21、Maven、Node.js 22、MySQL，以及本机 Redis 可执行文件。首次运行前，在 `flight-booking-front` 下执行 `npm ci`。默认连接本机 MySQL 的 3306 端口。如果账号和默认配置不同，在启动前设置 `SPRING_DATASOURCE_USERNAME` 和 `SPRING_DATASOURCE_PASSWORD`，账号需能创建和访问演示数据库 `flight_booking_demo`。

在 PowerShell 项目根目录运行：

```powershell
# 如果 redis-server.exe 已在 PATH 中，可以省略下一行。
$env:DEMO_REDIS_SERVER = 'C:\path\to\redis-server.exe'
.\start-demo.ps1
```

打开 [本地演示](http://127.0.0.1:5174/)。演示账号为 `demo`，密码为 `DemoFlight123!`。

1. 首页搜索北京 → 上海的演示航线。演示使用相对日期，默认可查明天的航班。往返和多城市可切换航段，每段独立预订。
2. 选择任意 `DEMO` 航班，使用虚构乘客。证件类型可选护照，证件号填 `DEMO1234`，联系人电话可填 `13800000001`。
3. 确认座位并点「模拟支付并出票」，出票凭证显示订单和座位信息，也可在「我的行程」查看。
4. 从该订单申请退票，核对费用明细、确认弹窗和提交后的退款金额。

演示前端使用 5174，后端使用 8081，独立 Redis 使用 6381。三个端口均绑定 `127.0.0.1`。每次启动补充未来航班，已有演示订单会保留。支付仅更新演示订单状态。

## 回归测试

在项目根目录执行：

```powershell
npm --prefix tests run test:api
npm --prefix tests install
# 如果本机有 Chrome，可以设置 FLIGHT_BROWSER_CHANNEL=chrome 直接使用。
npx --prefix tests playwright install chromium
npm --prefix tests run test:page
```

API 测试检查模拟出票、报价档位、旧金额拒绝和退票后座位释放。页面测试以 390px 视口操作真实前端，核对报价失败重试以及费用明细、确认弹窗和退票回执。更多运行选项见 [回归测试说明](tests/README.md)。

在 `flight-booking-back` 目录运行 `mvn test` 可独立检查 24 小时、2 小时边界及报价与落库的一致性。

后端报价采用同一套规则计算预览和实退金额。以距起飞 3 小时、票价 1,000 元的订单为例，手续费为 200 元，预计和实际退款均为 800 元。报价变化时，服务端拒绝旧金额，页面刷新报价以供再次确认。
