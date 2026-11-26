package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 退改签记录实体类，对应数据库中的 refund_change 表。
 * 记录用户的退票和改签操作，包括原订单信息、手续费、退款金额以及改签后的新订单信息。
 * 该表同时支持退票（REFUND）和改签（CHANGE）两种业务场景。
 *
 * @author flightbooking
 */
@Data
@TableName("refund_change")
public class RefundChange {

    /**
     * 退改签记录唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联的原始订单 ID，对应 order 表主键
     */
    private Long orderId;

    /**
     * 操作类型：REFUND（退票）、CHANGE（改签）
     */
    private String type;

    /**
     * 原始订单票价，单位为元，用于计算手续费和退款金额
     */
    private Integer originalPrice;

    /**
     * 退改签手续费，单位为元
     */
    private Integer fee;

    /**
     * 实际退款金额，单位为元。
     * 退票场景下 = originalPrice - fee；
     * 改签场景下可能为 0（若只改签不退差价）
     */
    private Integer refundAmount;

    /**
     * 改签场景下的新航班 ID，对应 flight 表主键。
     * 退票场景下该字段为空
     */
    private Long newFlightId;

    /**
     * 改签场景下生成的新订单 ID，对应 order 表主键。
     * 退票场景下该字段为空
     */
    private Long newOrderId;

    /**
     * 改签场景下的票价差额，正数表示需补差价，负数表示应退款
     */
    private Integer priceDiff;

    /**
     * 改签场景下用户合计需支付的金额（差价 + 手续费）
     */
    private Integer totalPay;

    /**
     * 退改签状态：PROCESSING（处理中）、COMPLETED（已完成）、REJECTED（已拒绝）
     */
    private String status;

    /**
     * 用户提交的退改签原因说明
     */
    private String reason;

    /**
     * 退改签申请创建时间，插入数据时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
