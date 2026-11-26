package com.flightbooking.controller;

import com.flightbooking.common.R;
import com.flightbooking.service.RefundChangeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 退票改签控制器 - 处理退票和改签的 HTTP 请求
 * <p>
 * 提供用户退票和改签功能，支持按时间梯度计算退票手续费和改签费用差价。
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class RefundChangeController {

    private final RefundChangeService refundChangeService;

    public record RefundRequest(
            @NotNull @Positive Long orderId,
            @PositiveOrZero Integer expectedRefundAmount) {}

    @GetMapping("/{orderId}/refund-quote")
    public R<RefundChangeService.RefundQuote> quoteRefund(@PathVariable Long orderId, Authentication auth) {
        return R.ok(refundChangeService.quoteRefund((Long) auth.getPrincipal(), orderId));
    }

    @PostMapping("/refund")
    public R<?> refund(@Valid @RequestBody RefundRequest body, Authentication auth) {
        try {
            return R.ok("退票成功", refundChangeService.refund(
                    (Long) auth.getPrincipal(), body.orderId(), body.expectedRefundAmount()));
        } catch (RefundChangeService.QuoteChangedException e) {
            return R.fail(409, e.getMessage());
        }
    }

    /**
     * 改签接口
     * <p>请求路径: POST /api/orders/change</p>
     * <p>功能: 将已出票的订单改签到另一个航班，收取 5% 改签费加上新旧航班差价</p>
     *
     * @param body 请求体，必须包含 orderId（原订单 ID）和 newFlightId（新航班 ID）
     * @param auth 当前认证用户信息
     * @return 包含改签费、差价、总支付金额的统一响应
     */
    @PostMapping("/change")
    public R<?> change(@RequestBody Map<String, Object> body, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        Long orderId = ((Number) body.get("orderId")).longValue();
        Long newFlightId = ((Number) body.get("newFlightId")).longValue();
        return R.ok("改签成功", refundChangeService.change(userId, orderId, newFlightId));
    }
}
