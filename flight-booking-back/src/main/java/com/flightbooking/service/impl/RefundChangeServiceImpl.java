package com.flightbooking.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.flightbooking.entity.*;
import com.flightbooking.mapper.*;
import com.flightbooking.service.RefundChangeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 退票改签服务实现类
 * <p>
 * 实现机票退票和改签的核心业务逻辑：
 * <ul>
 *   <li>退票：按距离起飞时间的阶梯费率计算手续费，退票后触发候补出票</li>
 *   <li>改签：收取固定比例改签费 + 新旧航班差价</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundChangeServiceImpl implements RefundChangeService {

    private final OrderMapper orderMapper;
    private final FlightMapper flightMapper;
    private final FlightSeatMapper flightSeatMapper;
    private final RefundChangeMapper refundChangeMapper;
    private final StringRedisTemplate redisTemplate;

    @Override
    public RefundQuote quoteRefund(Long userId, Long orderId) {
        return calculateQuote(loadOwnedOrder(userId, orderId, false), LocalDateTime.now());
    }

    @Override
    @Transactional
    public Map<String, Object> refund(Long userId, Long orderId, Integer expectedRefundAmount) {
        // 持锁后重新报价，避免重复退票或确认时跨越费率边界。
        Order order = loadOwnedOrder(userId, orderId, true);
        RefundQuote quote = calculateQuote(order, LocalDateTime.now());
        if (expectedRefundAmount != null && expectedRefundAmount != quote.refundAmount()) {
            throw new QuoteChangedException();
        }

        order.setStatus("已取消");
        orderMapper.updateById(order);
        releaseSeat(order);

        RefundChange record = new RefundChange();
        record.setOrderId(orderId);
        record.setType("refund");
        record.setOriginalPrice(quote.originalPrice());
        record.setFee(quote.refundFee());
        record.setRefundAmount(quote.refundAmount());
        record.setStatus("已完成");
        refundChangeMapper.insert(record);

        String queueData = redisTemplate.opsForList().leftPop("flight_queue:" + order.getFlightId());
        if (queueData != null) {
            log.info("退票后为候补用户出票: {}", queueData);
        }

        return Map.of("orderId", orderId, "originalPrice", quote.originalPrice(),
                "feeRate", quote.feeRate(), "refundFee", quote.refundFee(),
                "refundAmount", quote.refundAmount(), "status", "已退款");
    }

    private Order loadOwnedOrder(Long userId, Long orderId, boolean lock) {
        LambdaQueryWrapper<Order> query = new LambdaQueryWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getUserId, userId);
        if (lock) {
            query.last("FOR UPDATE");
        }
        Order order = orderMapper.selectOne(query);
        if (order == null) {
            throw new IllegalArgumentException("订单不存在");
        }
        return order;
    }

    static RefundQuote calculateQuote(Order order, LocalDateTime now) {
        if (!"已出票".equals(order.getStatus())) {
            throw new IllegalArgumentException("当前订单状态：" + order.getStatus() + "，不可退票");
        }
        LocalDateTime departure = order.getDepartureTime();
        Integer price = order.getPrice();
        if (departure == null || price == null || price < 0) {
            throw new IllegalArgumentException("订单信息不完整，无法计算退票报价");
        }
        int rate = 30;
        if (departure.isAfter(now.plusHours(24))) {
            rate = 10;
        } else if (departure.isAfter(now.plusHours(2))) {
            rate = 20;
        }
        int fee = (int) ((long) price * rate / 100);
        return new RefundQuote(order.getId(), price, rate, fee, price - fee);
    }

    private void releaseSeat(Order order) {
        if (order.getSeatId() == null) {
            return;
        }
        int released = flightSeatMapper.update(null, new LambdaUpdateWrapper<FlightSeat>()
                .eq(FlightSeat::getId, order.getSeatId())
                .eq(FlightSeat::getFlightId, order.getFlightId())
                .eq(FlightSeat::getStatus, "sold")
                .set(FlightSeat::getStatus, "available")
                .setSql("version = COALESCE(version, 0) + 1"));
        if (released == 1) {
            flightMapper.update(null, new LambdaUpdateWrapper<Flight>()
                    .eq(Flight::getId, order.getFlightId())
                    .setSql("seats_available = COALESCE(seats_available, 0) + 1"));
        }
    }

    /**
     * 改签处理 - 固定改签费 + 差价计算
     * <p>
     * 费用计算规则：
     * <ul>
     *   <li>改签手续费：原票价的 5%（固定比例）</li>
     *   <li>差价：新航班价格 - 原航班价格（若新航班更贵则补差价，更便宜不退款）</li>
     *   <li>总支付金额 = 改签费 + max(0, 差价)</li>
     * </ul>
     *
     * <p>处理流程：
     * <ol>
     *   <li>校验订单状态（必须为"已出票"）</li>
     *   <li>校验新航班存在且未起飞</li>
     *   <li>计算改签费和差价</li>
     *   <li>更新订单的航班信息（航班号、起降地、起降时间等）</li>
     *   <li>订单状态变更为"已改签"</li>
     *   <li>插入退改签记录</li>
     * </ol>
     *
     * @param userId      改签用户 ID
     * @param orderId     原订单 ID
     * @param newFlightId 新航班 ID
     * @return 包含改签费、差价、总支付金额的 Map
     * @throws RuntimeException 当订单不存在、状态不允许改签或新航班不合法时抛出
     */
    @Override
    @Transactional
    public Map<String, Object> change(Long userId, Long orderId, Long newFlightId) {
        Order order = loadOwnedOrder(userId, orderId, true);
        // 只有已出票的订单才能改签
        if (!"已出票".equals(order.getStatus())) throw new RuntimeException("当前订单状态：" + order.getStatus() + "，不可改签");

        Flight newFlight = flightMapper.selectById(newFlightId);
        if (newFlight == null) throw new RuntimeException("新航班不存在");

        // 检查新航班起飞时间必须在当前时间之后（防止改签到已起飞航班）
        LocalDateTime now = LocalDateTime.now();
        if (newFlight.getDepartureTime() != null && newFlight.getDepartureTime().isBefore(now)) {
            throw new RuntimeException("不能改签到已起飞的航班");
        }

        // 改签费 = 原票价的 5%
        int changeFee = order.getPrice() * 5 / 100;
        // 差价 = 新航班价格 - 原航班价格（正数需补差价，负数不退款）
        int priceDiff = newFlight.getPrice() - order.getPrice();
        // 总支付 = 改签费 + 正差价（max(0, priceDiff) 确保差价为负时不退款）
        int totalPay = changeFee + Math.max(0, priceDiff);

        // 更新订单信息：替换为新航班的各项数据
        order.setStatus("已改签");
        order.setFlightId(newFlightId);
        order.setFlightNo(newFlight.getFlightNo());
        order.setAirlineName(newFlight.getAirlineName());
        order.setDeparture(newFlight.getDeparture());
        order.setDestination(newFlight.getDestination());
        order.setDepartureTime(newFlight.getDepartureTime());
        order.setArrivalTime(newFlight.getArrivalTime());
        orderMapper.updateById(order);

        // 记录改签操作
        RefundChange record = new RefundChange();
        record.setOrderId(orderId);
        record.setType("change");
        record.setOriginalPrice(order.getPrice());
        record.setFee(changeFee);
        record.setPriceDiff(priceDiff);
        record.setTotalPay(totalPay);
        record.setNewFlightId(newFlightId);
        record.setStatus("已完成");
        refundChangeMapper.insert(record);

        return Map.of("changeFee", changeFee, "priceDiff", priceDiff, "totalPay", totalPay);
    }
}
