package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonGetter;
import lombok.Data;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 订单实体类，对应数据库中的 order 表。
 * 由于 "order" 是 SQL 关键字，使用反引号 `` `order` `` 进行转义映射。
 * 存储用户的购票订单信息，包括航班信息、乘客信息、联系方式、支付状态等。
 * 部分字段（如航班号、航空公司名称）为冗余存储，目的是减少连表查询、提升读取性能。
 *
 * @author flightbooking
 */
@Data
@TableName("`order`")
public class Order {

    /**
     * 订单唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 订单编号，通常由时间戳和随机数组成，具有唯一性，用于展示给用户
     */
    private String orderNo;

    /**
     * 下单用户 ID，关联 user 表主键
     */
    private Long userId;

    /**
     * 关联航班 ID，对应 flight 表主键
     */
    private Long flightId;

    /**
     * 航班号（冗余字段，避免查询航班表）
     */
    private String flightNo;

    /**
     * 航空公司名称（冗余字段，方便订单展示）
     */
    private String airlineName;

    /**
     * 出发城市名称（冗余字段）
     */
    private String departure;

    /**
     * 到达城市名称（冗余字段）
     */
    private String destination;

    /**
     * 航班出发时间
     */
    private LocalDateTime departureTime;

    /**
     * 航班到达时间
     */
    private LocalDateTime arrivalTime;

    /**
     * 乘客姓名
     */
    private String passengerName;

    /**
     * 乘客类型：ADULT（成人）、CHILD（儿童）、INFANT（婴儿）
     */
    private String passengerType;

    /**
     * 乘客证件类型：ID_CARD（身份证）、PASSPORT（护照）等
     */
    private String idType;

    /**
     * 乘客证件号码
     */
    private String idNumber;

    /**
     * 关联座位 ID，对应 flight_seat 表主键
     */
    private Long seatId;

    /**
     * 座位号，如 "12A"（第12排A座），方便直观展示
     */
    private String seatNo;

    /**
     * 舱位等级：ECONOMY（经济舱）、BUSINESS（商务舱）、FIRST（头等舱）
     */
    private String cabin;

    /**
     * 实际支付票价，单位为元
     */
    private Integer price;

    /**
     * 订单状态：UNPAID（待支付）、PAID（已支付）、CANCELLED（已取消）、
     * REFUNDED（已退款）、CHANGED（已改签）
     */
    private String status;

    /**
     * 联系人姓名
     */
    private String contactName;

    /**
     * 联系人手机号
     */
    private String contactPhone;

    /**
     * 联系人电子邮箱
     */
    private String contactEmail;

    /**
     * 飞行时长（分钟），存储字段。
     * 优先通过 getDuration() 方法基于起降时间动态计算。
     */
    private Integer duration;

    /**
     * 动态计算飞行时长（分钟）。
     * 优先根据出发时间和到达时间的差值计算，若时间信息不全则回退到存储值。
     *
     * @return 飞行时长，单位为分钟
     */
    @JsonGetter("duration")
    public Integer getDuration() {
        if (departureTime != null && arrivalTime != null) {
            return (int) Duration.between(departureTime, arrivalTime).toMinutes();
        }
        return duration != null ? duration : 0;
    }

    /**
     * 订单创建时间，插入数据时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 订单最后更新时间，插入和更新时自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记：0表示未删除，1表示已删除
     */
    @TableLogic
    private Integer deleted;
}
