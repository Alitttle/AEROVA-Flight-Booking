package com.flightbooking.service;

import java.util.Map;

/**
 * 退票改签服务接口
 * <p>
 * 提供机票退票和改签功能，支持阶梯手续费计算和候补出票机制。
 */
public interface RefundChangeService {

    record RefundQuote(Long orderId, int originalPrice, int feeRate, int refundFee, int refundAmount) {}

    class QuoteChangedException extends RuntimeException {
        public QuoteChangedException() {
            super("退票报价已变化，请查看最新金额后重新确认");
        }
    }

    RefundQuote quoteRefund(Long userId, Long orderId);

    /**
     * 退票处理
     * <p>根据距离起飞时间计算阶梯手续费：
     * <ul>
     *   <li>起飞前超过 24 小时：手续费 10%</li>
     *   <li>起飞前超过 2 小时且不超过 24 小时：手续费 20%</li>
     *   <li>起飞前 2 小时及以内：手续费 30%</li>
     * </ul>
     * 退票后自动恢复座位数，并检查候补队列尝试为候补用户出票</p>
     *
     * @param userId  退票用户 ID
     * @param orderId 待退票的订单 ID
     * @param expectedRefundAmount 用户确认的实退金额，旧调用方可省略
     * @return 包含原价、手续费、退款金额的 Map
     * @throws RuntimeException 当订单不存在或状态不允许退票时抛出
     */
    Map<String, Object> refund(Long userId, Long orderId, Integer expectedRefundAmount);

    /**
     * 改签处理
     * <p>将订单改签到新航班，费用计算规则：
     * <ul>
     *   <li>改签手续费：原票价的 5%</li>
     *   <li>差价：新航班价格 - 原航班价格（若新航班更贵则补差价，更便宜不退款）</li>
     *   <li>总支付：改签费 + 正差价</li>
     * </ul>
     *
     * @param userId      改签用户 ID
     * @param orderId     原订单 ID
     * @param newFlightId 新航班 ID
     * @return 包含改签费、差价、总支付金额的 Map
     * @throws RuntimeException 当订单不存在、状态不允许改签或新航班不存在时抛出
     */
    Map<String, Object> change(Long userId, Long orderId, Long newFlightId);
}
