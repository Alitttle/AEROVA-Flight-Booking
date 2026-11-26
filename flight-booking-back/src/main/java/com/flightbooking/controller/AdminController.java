package com.flightbooking.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.flightbooking.common.R;
import com.flightbooking.entity.*;
import com.flightbooking.mapper.*;
import com.flightbooking.service.WeatherService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 管理员控制器 - 处理管理员后台管理相关的 HTTP 请求
 * <p>
 * 提供航班管理（新增/编辑/下架）、订单管理、用户管理和数据报表等功能，
 * 所有接口需要 admin 权限才能访问。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final FlightMapper flightMapper;
    private final OrderMapper orderMapper;
    private final UserMapper userMapper;
    private final WeatherService weatherService;

    /**
     * 保存航班信息（新增或编辑）
     * <p>请求路径: POST /api/admin/flights/save</p>
     * <p>功能: 新增或编辑航班，自动获取出发地和目的地的天气数据，对日期合法性进行校验</p>
     * <p>关键逻辑:
     * <ul>
     *   <li>新增航班时自动调用 Open-Meteo API 获取出发地和目的地天气</li>
     *   <li>编辑航班时智能判断城市/日期是否变化，仅在变化时重新获取天气</li>
     *   <li>校验到达时间必须晚于出发时间</li>
     * </ul>
     *
     * @param body 包含航班所有字段的请求体
     * @return 保存结果的统一响应，包含航班 ID
     */
    @PostMapping("/flights/save")
    public R<?> saveFlight(@RequestBody Map<String, Object> body) {
        Flight flight = new Flight();
        // 如果请求体中有 id 字段则为编辑操作
        if (body.get("id") != null) flight.setId(((Number) body.get("id")).longValue());
        flight.setFlightNo((String) body.get("flightNo"));
        String airlineName = (String) body.getOrDefault("airlineName", body.get("airline"));
        flight.setAirlineName(airlineName != null ? airlineName : "未知航空");
        flight.setAirlineId(1L);
        flight.setDeparture((String) body.get("departure"));
        flight.setDestination((String) body.get("destination"));
        flight.setDuration(body.get("duration") != null ? ((Number) body.get("duration")).intValue() : 0);
        flight.setPrice(body.get("price") != null ? ((Number) body.get("price")).intValue() : 0);
        flight.setSeatsAvailable(body.get("seatsAvailable") != null ? ((Number) body.get("seatsAvailable")).intValue() : 0);
        flight.setTotalSeats(body.get("totalSeats") != null ? ((Number) body.get("totalSeats")).intValue() : 180);
        flight.setStatus((String) body.getOrDefault("status", "准点"));
        Object isDirectObj = body.get("isDirect");
        flight.setIsDirect(isDirectObj instanceof Boolean ? (((Boolean) isDirectObj) ? 1 : 0)
                : isDirectObj instanceof Number ? ((Number) isDirectObj).intValue() : 1);
        flight.setBaggageAllowance((String) body.getOrDefault("baggageAllowance", "20kg"));
        flight.setAircraft((String) body.get("aircraft"));

        // 手动解析日期时间：将前端传入的字符串转换为 LocalDateTime
        String depTime = (String) body.get("departureTime");
        String arrTime = (String) body.get("arrivalTime");
        try {
            flight.setDepartureTime(java.time.LocalDateTime.parse(depTime.replace(" ", "T")));
            flight.setArrivalTime(java.time.LocalDateTime.parse(arrTime.replace(" ", "T")));
        } catch (Exception e) {
            return R.fail("日期格式错误，请使用 yyyy-MM-dd HH:mm 或 yyyy-MM-dd HH:mm:ss");
        }

        // 校验：到达时间必须在出发时间之后
        if (flight.getArrivalTime().isBefore(flight.getDepartureTime())) {
            return R.fail("到达时间不能在出发时间之前");
        }

        // 天气数据：根据城市和航班日期调用 Open-Meteo API 获取真实天气
        String newDeparture = (String) body.get("departure");
        String newDestination = (String) body.get("destination");
        java.time.LocalDate flightDate = flight.getDepartureTime().toLocalDate();

        if (flight.getId() == null) {
            // 新增航班：实时获取出发地和目的地天气
            flight.setDepartureWeather(weatherService.getWeather(newDeparture, flightDate));
            flight.setDestinationWeather(weatherService.getWeather(newDestination, flightDate));
        } else {
            // 编辑航班：检测出发地/目的地/日期是否变化，有变化则重新获取天气
            // 如果旧天气数据为空或"暂无数据"，也重新获取
            Flight oldFlight = flightMapper.selectById(flight.getId());
            boolean depChanged = !java.util.Objects.equals(oldFlight.getDeparture(), newDeparture);
            boolean destChanged = !java.util.Objects.equals(oldFlight.getDestination(), newDestination);
            boolean dateChanged = oldFlight.getDepartureTime() != null
                    && !oldFlight.getDepartureTime().toLocalDate().equals(flightDate);
            boolean depWeatherInvalid = isWeatherInvalid(oldFlight.getDepartureWeather());
            boolean destWeatherInvalid = isWeatherInvalid(oldFlight.getDestinationWeather());

            flight.setDepartureWeather(depChanged || dateChanged || depWeatherInvalid
                    ? weatherService.getWeather(newDeparture, flightDate)
                    : oldFlight.getDepartureWeather());
            flight.setDestinationWeather(destChanged || dateChanged || destWeatherInvalid
                    ? weatherService.getWeather(newDestination, flightDate)
                    : oldFlight.getDestinationWeather());
        }

        if (flight.getId() != null) {
            flightMapper.updateById(flight);
            return R.ok("航班更新成功", Map.of("id", flight.getId()));
        }
        flightMapper.insert(flight);
        return R.ok("航班新增成功", Map.of("id", flight.getId()));
    }

    /**
     * 判断天气数据是否无效（为空或获取失败）
     *
     * @param weather 天气字符串
     * @return true 表示天气数据无效，需要重新获取
     */
    private boolean isWeatherInvalid(String weather) {
        return weather == null || weather.isBlank() || "暂无数据".equals(weather);
    }

    /**
     * 航班下架接口
     * <p>请求路径: POST /api/admin/flights/offline</p>
     * <p>功能: 将指定航班状态设为"取消"，使其不再对普通用户可见</p>
     *
     * @param body 包含航班 ID 的请求体
     * @return 操作结果的统一响应
     */
    @PostMapping("/flights/offline")
    public R<?> offlineFlight(@RequestBody Map<String, Object> body) {
        Flight flight = flightMapper.selectById(((Number) body.get("id")).longValue());
        if (flight != null) {
            flight.setStatus("取消");
            flightMapper.updateById(flight);
        }
        return R.ok("航班已下架", null);
    }

    /**
     * 获取所有订单列表
     * <p>请求路径: GET /api/admin/orders</p>
     * <p>功能: 查询系统中全部订单，按创建时间倒序排列</p>
     *
     * @return 包含全部订单列表的统一响应
     */
    @GetMapping("/orders")
    public R<List<Order>> getAllOrders() {
        return R.ok(orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .orderByDesc(Order::getCreateTime)));
    }

    /**
     * 管理员取消订单接口
     * <p>请求路径: POST /api/admin/orders/cancel</p>
     * <p>功能: 管理员强制取消指定订单</p>
     *
     * @param body 包含 orderId 的请求体
     * @return 操作结果的统一响应
     */
    @PostMapping("/orders/cancel")
    public R<?> cancelOrder(@RequestBody Map<String, Object> body) {
        Order order = orderMapper.selectById(((Number) body.get("orderId")).longValue());
        if (order != null) {
            order.setStatus("已取消");
            orderMapper.updateById(order);
        }
        return R.ok("订单已取消", null);
    }

    /**
     * 获取用户列表
     * <p>请求路径: GET /api/admin/users</p>
     * <p>功能: 查询全部注册用户，返回前对密码字段进行脱敏处理</p>
     *
     * @return 包含用户列表的统一响应（密码已脱敏）
     */
    @GetMapping("/users")
    public R<List<User>> getUsers() {
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .orderByDesc(User::getCreateTime));
        // 脱敏：移除密码字段，防止敏感信息泄露
        users.forEach(u -> u.setPassword(null));
        return R.ok(users);
    }

    /**
     * 修改用户状态（启用/禁用）
     * <p>请求路径: PUT /api/admin/users/{id}/status</p>
     * <p>功能: 管理员可启用或禁用指定用户账号</p>
     *
     * @param id   用户 ID
     * @param body 包含目标状态的请求体
     * @return 操作结果的统一响应
     */
    @PutMapping("/users/{id}/status")
    public R<?> toggleUserStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        User user = userMapper.selectById(id);
        if (user != null) {
            user.setStatus(body.get("status"));
            userMapper.updateById(user);
        }
        return R.ok("更新成功", null);
    }

    /**
     * 每日营收报表
     * <p>请求路径: GET /api/admin/reports/daily</p>
     * <p>功能: 按日期分组统计每日营收和订单数量，以 TreeMap 保证日期有序</p>
     *
     * @return 包含每日营收和订单数的列表
     */
    @GetMapping("/reports/daily")
    public R<?> dailyReport() {
        List<Order> orders = orderMapper.selectList(null);
        Map<String, Integer> dailyRevenue = new TreeMap<>();
        for (Order o : orders) {
            String date = o.getCreateTime().toLocalDate().toString();
            dailyRevenue.merge(date, o.getPrice(), Integer::sum);
        }
        List<Map<String, Object>> result = dailyRevenue.entrySet().stream()
                .map(e -> Map.<String, Object>of("date", e.getKey(), "revenue", e.getValue(),
                        "orderCount", orders.stream().filter(o -> o.getCreateTime().toLocalDate().toString().equals(e.getKey())).count()))
                .collect(Collectors.toList());
        return R.ok(result);
    }

    /**
     * 汇总统计报表
     * <p>请求路径: GET /api/admin/reports/summary</p>
     * <p>功能: 统计总订单数、总收入、平均价格、退票率、改签率等核心指标</p>
     *
     * @return 包含各项统计指标的统一响应
     */
    @GetMapping("/reports/summary")
    public R<?> summary() {
        List<Order> orders = orderMapper.selectList(null);
        int total = orders.size();
        int totalRevenue = orders.stream().mapToInt(Order::getPrice).sum();
        int avgPrice = total > 0 ? totalRevenue / total : 0;
        long refundCount = orders.stream().filter(o -> "已取消".equals(o.getStatus())).count();
        long changeCount = orders.stream().filter(o -> "已改签".equals(o.getStatus())).count();
        return R.ok(Map.of("totalOrders", total, "totalRevenue", totalRevenue,
                "avgPrice", avgPrice, "refundRate", total > 0 ? refundCount * 100.0 / total : 0,
                "changeRate", total > 0 ? changeCount * 100.0 / total : 0));
    }

    /**
     * 热门航线排行榜
     * <p>请求路径: GET /api/admin/reports/route-rank</p>
     * <p>功能: 按订单数量统计热门航线 TOP 5，按订单数从高到低排序</p>
     *
     * @return 包含 TOP 5 热门航线及其订单数的列表
     */
    @GetMapping("/reports/route-rank")
    public R<?> routeRank() {
        List<Order> orders = orderMapper.selectList(null);
        Map<String, Long> routeCount = orders.stream()
                .collect(Collectors.groupingBy(o -> o.getDeparture() + "-" + o.getDestination(), Collectors.counting()));
        return R.ok(routeCount.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5)
                .map(e -> Map.of("route", e.getKey(), "orderCount", e.getValue()))
                .collect(Collectors.toList()));
    }
}
