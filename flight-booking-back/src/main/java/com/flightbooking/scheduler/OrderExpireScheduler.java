package com.flightbooking.scheduler;

import com.flightbooking.entity.Order;
import com.flightbooking.entity.Flight;
import com.flightbooking.entity.FlightSeat;
import com.flightbooking.mapper.OrderMapper;
import com.flightbooking.mapper.FlightMapper;
import com.flightbooking.mapper.FlightSeatMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单过期定时调度器
 * <p>
 * 使用 Spring @Scheduled 注解实现定时任务，每 10 秒执行一次，自动处理各类超时订单。
 * 负责维护订单状态的一致性，防止资源（座位）被长时间占用而不释放。
 *
 * <p>处理的超时场景：
 * <ol>
 *   <li><b>待选座超时</b>：创建超过 5 分钟未选座的订单 → 恢复座位 + 标记"已超时"</li>
 *   <li><b>待支付超时</b>：选座后超过 5 分钟未支付的订单 → 恢复座位 + 标记"已超时"</li>
 *   <li><b>临近起飞超时</b>：距起飞不足 20 分钟仍未支付的订单 → 恢复座位 + 标记"已超时"</li>
 *   <li><b>订单自动完成</b>：已出票/已改签的订单，到达时间已过 → 标记"已完成"</li>
 *   <li><b>航班自动完成</b>：到达时间已过的航班 → 标记"已完成"</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderExpireScheduler {

    private final OrderMapper orderMapper;
    private final FlightMapper flightMapper;
    private final FlightSeatMapper seatMapper;

    /**
     * 检查并处理超时订单
     * <p>fixedRate = 10000ms，每 10 秒执行一次定时检查。
     * 整个方法用 try-catch 包裹，确保单次执行异常不影响后续调度</p>
     */
    @Scheduled(fixedRate = 10000)
    public void checkExpiredOrders() {
        try {
            // ========== 场景1：待选座超时 ==========
            // 创建超过 5 分钟仍然处于"待选座"状态的订单
            // 先查询出来恢复座位，再批量更新状态
            List<Order> pendingSeatOrders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                    .eq(Order::getStatus, "待选座")
                    .lt(Order::getCreateTime, LocalDateTime.now().minus(Duration.ofMinutes(5))));
            for (Order order : pendingSeatOrders) {
                restoreSeat(order);  // 恢复座位和航班座位数
            }
            int updated1 = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                    .eq(Order::getStatus, "待选座")
                    .lt(Order::getCreateTime, LocalDateTime.now().minus(Duration.ofMinutes(5)))
                    .set(Order::getStatus, "已超时"));

            // ========== 场景2：待支付超时 ==========
            // 选座后超过 5 分钟仍未支付的订单
            List<Order> pendingPayOrders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                    .eq(Order::getStatus, "待支付")
                    .lt(Order::getCreateTime, LocalDateTime.now().minus(Duration.ofMinutes(5))));
            for (Order order : pendingPayOrders) {
                restoreSeat(order);  // 释放被锁定的座位
            }
            int updated2 = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                    .eq(Order::getStatus, "待支付")
                    .lt(Order::getCreateTime, LocalDateTime.now().minus(Duration.ofMinutes(5)))
                    .set(Order::getStatus, "已超时"));

            // ========== 场景3：临近起飞未支付 ==========
            // 距离航班起飞不足 20 分钟仍未支付的订单，强制超时
            // 条件：状态为"待支付" 且 起飞时间在当前时间+20分钟内（即在接下来的20分钟内起飞）
            List<Order> nearDepartureOrders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                    .eq(Order::getStatus, "待支付")
                    .ge(Order::getDepartureTime, LocalDateTime.now())                   // 还未起飞
                    .lt(Order::getDepartureTime, LocalDateTime.now().plusMinutes(20))); // 但不足20分钟
            for (Order order : nearDepartureOrders) {
                restoreSeat(order);
            }
            int updated5 = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                    .eq(Order::getStatus, "待支付")
                    .ge(Order::getDepartureTime, LocalDateTime.now())
                    .lt(Order::getDepartureTime, LocalDateTime.now().plusMinutes(20))
                    .set(Order::getStatus, "已超时"));

            // ========== 场景4：订单自动完成 ==========
            // 已出票或已改签的订单，到达时间已过则自动标记为"已完成"
            int updated3 = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                    .in(Order::getStatus, "已出票", "已改签")
                    .lt(Order::getArrivalTime, LocalDateTime.now())  // 到达时间已过
                    .set(Order::getStatus, "已完成"));

            // ========== 场景5：航班自动完成 ==========
            // 到达时间已过但状态未标记为"已完成"的航班
            int updated4 = flightMapper.update(null, new LambdaUpdateWrapper<Flight>()
                    .ne(Flight::getStatus, "已完成")                  // 排除已是完成状态的
                    .lt(Flight::getArrivalTime, LocalDateTime.now())  // 到达时间已过
                    .set(Flight::getStatus, "已完成"));

            // 汇总日志：仅在有实际更新时打印，避免日志噪音
            if (updated1 + updated2 + updated3 + updated4 + updated5 > 0) {
                log.info("订单超时: {}, 支付超时: {}, 订单已完成: {}, 航班已完成: {}, 临近起飞超时: {}",
                        updated1, updated2, updated3, updated4, updated5);
            }
        } catch (Exception e) {
            log.error("检查超时订单失败", e);
        }
    }

    /**
     * 恢复座位和航班可用座位数
     * <p>当一个订单超时或被取消时，需要释放该订单占用的座位资源：
     * <ol>
     *   <li>将已售座位状态恢复为 available（可选状态）</li>
     *   <li>将航班可用座位数 +1</li>
     * </ol>
     * 这样其他用户可以重新选择这些被释放的座位
     *
     * @param order 需要恢复座位的超时订单
     */
    private void restoreSeat(Order order) {
        // 恢复座位状态：已售 → 可选
        if (order.getSeatId() != null) {
            seatMapper.update(null, new LambdaUpdateWrapper<FlightSeat>()
                    .eq(FlightSeat::getId, order.getSeatId())
                    .set(FlightSeat::getStatus, "available"));
        }
        // 恢复航班可用座位数：+1
        if (order.getFlightId() != null) {
            Flight flight = flightMapper.selectById(order.getFlightId());
            if (flight != null) {
                flight.setSeatsAvailable(flight.getSeatsAvailable() + 1);
                flightMapper.updateById(flight);
            }
        }
    }
}
