package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/**
 * 航班座位实体类，对应数据库中的 flight_seat 表。
 * 记录每个航班的所有座位信息，包括座位位置、舱位等级、价格和状态。
 * 使用乐观锁（@Version）防止高并发场景下的座位超卖问题。
 *
 * @author flightbooking
 */
@Data
@TableName("flight_seat")
public class FlightSeat {

    /**
     * 座位唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联航班 ID，对应 flight 表主键
     */
    private Long flightId;

    /**
     * 座位所在排号，如 1、2、3...
     */
    private Integer seatRow;

    /**
     * 座位所在列号，使用字母表示，如 "A"、"B"、"C"...
     */
    private String seatCol;

    /**
     * 舱位等级：ECONOMY（经济舱）、BUSINESS（商务舱）、FIRST（头等舱）
     */
    private String cabinClass;

    /**
     * 该座位的具体价格，可能因选座策略与航班基础票价不同
     */
    private Integer price;

    /**
     * 座位状态：AVAILABLE（可售）、LOCKED（锁定中）、SOLD（已售出）
     */
    private String status;

    /**
     * 是否靠窗座位：1表示靠窗，0表示不靠窗
     */
    private Integer isWindow;

    /**
     * 是否靠过道座位：1表示靠过道，0表示不靠过道
     */
    private Integer isAisle;

    /**
     * 乐观锁版本号。
     * 每次更新座位状态时版本号递增，防止并发更新导致的数据不一致（如座位超卖）。
     */
    @Version
    private Integer version;
}
