# 航班预订回归测试

先启动项目的 `demo` 环境，默认通过 `http://127.0.0.1:5174` 访问。测试要求 `/api/flights/demo` 返回演示航线，并找到可预订的 `DEMO` 航班，随后为每次运行注册一个随机的虚构用户。测试会在专用演示库留下测试账号和已取消的订单记录。

在 `tests` 目录运行，使用 Node.js 22 或更新版本：

```powershell
npm run test:api
npm install
npx playwright install chromium
npm run test:page
```

运行 `npm run test:locale` 可单独检查中英文切换。该命令构建演示前端，用隔离的模拟接口在桌面和手机宽度下验证语言记忆、日历、搜索参数及表单校验，无需启动后端。

API 回归覆盖真实选座、模拟出票、分档报价、过时报价拒绝、退款金额一致和座位释放。页面回归覆盖往返与多城市逐段查票，以及 390px 下的首页、登录续订、键盘选座、模拟出票、行程筛选、报价失败重试、退款一致性和资料保存。

如已安装桌面版 Chrome，可设 `$env:FLIGHT_BROWSER_CHANNEL = 'chrome'` 后运行页面测试，跳过 `npx playwright install chromium`。预置 Playwright 包的环境也可用 `PLAYWRIGHT_MODULE` 指定该包的绝对路径。如演示服务使用其他本地端口，通过 `FLIGHT_DEMO_URL` 指定对应地址。
