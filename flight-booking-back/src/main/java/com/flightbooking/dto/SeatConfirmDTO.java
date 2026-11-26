package com.flightbooking.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

/**
 * 选座确认请求 DTO（数据传输对象）。
 * 封装前端提交的选座确认数据，将订单与具体的座位号进行绑定。
 * 支持为一个订单中的多位乘客分别分配座位。
 *
 * @author flightbooking
 */
@Data
public class SeatConfirmDTO {

    /**
     * 需要确认座位的订单 ID，不能为空。
     * 该订单必须处于已支付但未选座或可改选座位的状态
     */
    @NotNull
    private Long orderId;

    /**
     * 座位分配列表，每位乘客对应一个 SeatAssign 对象。
     * 系统中的一次选座操作可以为多个乘客同时分配座位
     */
    private List<SeatAssign> seats;

    /**
     * 座位分配信息内部类。
     * 描述一位乘客与其所分配座位的绑定关系。
     */
    @Data
    public static class SeatAssign {

        /**
         * 乘客姓名，用于匹配订单中的乘客信息
         */
        private String passengerName;

        /**
         * 乘客类型：ADULT（成人）、CHILD（儿童）、INFANT（婴儿）
         */
        private String type;

        /**
         * 分配的座位 ID，对应 flight_seat 表主键。
         * 后端会校验该座位是否属于订单关联的航班且状态为可售
         */
        private Long seatId;

        /**
         * 座位标签/编号，如 "12A"（第12排A座），用于前端展示和用户确认
         */
        private String seatLabel;
    }
}
