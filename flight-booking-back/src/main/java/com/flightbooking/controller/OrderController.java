package com.flightbooking.controller;

import com.flightbooking.common.R;
import com.flightbooking.dto.OrderCreateDTO;
import com.flightbooking.dto.SeatConfirmDTO;
import com.flightbooking.entity.Order;
import com.flightbooking.service.OrderService;
import com.flightbooking.service.SeatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 订单控制器 - 处理订单创建、支付、取消及座位管理相关的 HTTP 请求
 * <p>
 * 作为机票预订系统的核心控制器，管理从下单到完成出票的完整订单生命周期：
 * 创建订单、确认选座、排队候补、支付、取消、状态更新等。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final SeatService seatService;

    /**
     * 创建订单接口
     * <p>请求路径: POST /api/orders/create</p>
     * <p>功能: 为当前用户创建机票订单，生成订单编号并计算价格（含舱位费率和动态定价）</p>
     *
     * @param dto  订单创建请求体，包含航班 ID、乘机人信息、舱位等
     * @param auth 当前认证用户信息
     * @return 包含订单编号、总价等信息的统一响应
     */
    @PostMapping("/orders/create")
    public R<?> createOrder(@Valid @RequestBody OrderCreateDTO dto, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return R.ok("订单创建成功", orderService.createOrder(userId, dto));
    }

    /**
     * 确认选座接口
     * <p>请求路径: POST /api/orders/confirm-seats</p>
     * <p>功能: 确认订单中每个乘机人的座位选择，使用 Redis 分布式锁防止并发抢座</p>
     *
     * @param dto  座位确认请求体，包含订单 ID 和座位分配列表
     * @param auth 当前认证用户信息
     * @return 选座成功的统一响应
     */
    @PostMapping("/orders/confirm-seats")
    public R<?> confirmSeats(@Valid @RequestBody SeatConfirmDTO dto, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        orderService.confirmSeats(userId, dto);
        return R.ok("座位确认成功，预订完成", null);
    }

    /**
     * 加入排队候补接口
     * <p>请求路径: POST /api/orders/queue</p>
     * <p>功能: 当航班座位已满时，用户可加入候补排队队列（存储在 Redis 列表中），
     * 当有其他用户退票后系统可自动为候补用户出票</p>
     *
     * @param dto  包含航班 ID 的排队请求
     * @param auth 当前认证用户信息
     * @return 包含排队序号和等候人数的统一响应
     */
    @PostMapping("/orders/queue")
    public R<?> joinQueue(@RequestBody OrderCreateDTO dto, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return R.ok(orderService.joinQueue(userId, dto.getFlightId(), dto));
    }

    /**
     * 查询我的订单列表
     * <p>请求路径: GET /api/orders</p>
     * <p>功能: 查询当前用户的全部订单，按创建时间倒序排列</p>
     *
     * @param auth 当前认证用户信息
     * @return 包含订单列表的统一响应
     */
    @GetMapping("/orders")
    public R<List<Order>> getMyOrders(Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        List<Order> orders = orderService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order>()
                        .eq(Order::getUserId, userId)
                        .orderByDesc(Order::getCreateTime));
        return R.ok(orders);
    }

    /**
     * 查询订单详情
     * <p>请求路径: GET /api/orders/{id}</p>
     * <p>功能: 根据订单 ID 查询单个订单的完整信息</p>
     *
     * @param id 订单主键 ID
     * @return 包含订单详情的统一响应
     */
    @GetMapping("/orders/{id}")
    public R<Order> getOrderDetail(@PathVariable Long id, Authentication auth) {
        Order order = orderService.getOrderDetail(id);
        if (order == null || !auth.getPrincipal().equals(order.getUserId())) {
            return R.fail("订单不存在");
        }
        return R.ok(order);
    }

    /**
     * 支付订单接口
     * <p>请求路径: POST /api/orders/{id}/pay</p>
     * <p>功能: 模拟支付流程，将订单状态从"待支付"变更为"已出票"</p>
     *
     * @param id   订单主键 ID
     * @param auth 当前认证用户信息
     * @return 支付成功的统一响应
     */
    @PostMapping("/orders/{id}/pay")
    public R<?> payOrder(@PathVariable Long id, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        orderService.payOrder(userId, id);
        return R.ok("支付成功", null);
    }

    /**
     * 取消订单接口
     * <p>请求路径: POST /api/orders/{id}/cancel</p>
     * <p>功能: 取消指定订单，释放已选座位并恢复航班可用座位数</p>
     *
     * @param id   订单主键 ID
     * @param auth 当前认证用户信息
     * @return 取消成功的统一响应
     */
    @PostMapping("/orders/{id}/cancel")
    public R<?> cancelOrder(@PathVariable Long id, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        orderService.cancelOrder(userId, id);
        return R.ok("订单已取消", null);
    }

    /**
     * 更新订单状态接口
     * <p>请求路径: POST /api/orders/{id}/update-status</p>
     * <p>功能: 手动更新指定订单的状态，会将同一订单号下所有子订单同步更新</p>
     *
     * @param id     订单主键 ID
     * @param status 目标状态字符串（如"已出票"、"已取消"、"已完成"）
     * @param auth   当前认证用户信息
     * @return 状态更新成功的统一响应
     */
    @PostMapping("/orders/{id}/update-status")
    public R<?> updateOrderStatus(@PathVariable Long id, @RequestParam String status, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        orderService.updateOrderStatus(userId, id, status);
        return R.ok("状态更新成功", null);
    }

    /**
     * 获取航班座位图接口
     * <p>请求路径: GET /api/flight/{id}/seats</p>
     * <p>功能: 获取指定航班的座位分布图，按舱位（商务舱/超级经济舱/经济舱）分组展示</p>
     *
     * @param id 航班主键 ID
     * @return 包含座位图结构的统一响应，按舱位和排数组织
     */
    @GetMapping("/flight/{id}/seats")
    public R<?> getSeatMap(@PathVariable Long id) {
        return R.ok(seatService.getSeatMap(id));
    }
}
