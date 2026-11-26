package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 价格规则实体类，对应数据库中的 price_rule 表。
 * 用于定义航班定价的折扣策略，支持按舱位等级、日期类型、座位位置等多维度配置。
 * 多条规则通过优先级（priority）字段决定应用顺序，实现灵活的差异化定价。
 *
 * @author flightbooking
 */
@Data
@TableName("price_rule")
public class PriceRule {

    /**
     * 价格规则唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 规则名称，如 "节假日经济舱折扣"、"靠窗座位加价"
     */
    private String ruleName;

    /**
     * 适用舱位等级：ECONOMY（经济舱）、BUSINESS（商务舱）、FIRST（头等舱）、
     * ALL（所有舱位）
     */
    private String cabinClass;

    /**
     * 适用日期类型：HOLIDAY（节假日）、WEEKEND（周末）、WEEKDAY（平日）、
     * ALL（所有日期）
     */
    private String dateType;

    /**
     * 折扣率，使用 BigDecimal 保证精度。
     * 如 0.85 表示打八五折，1.20 表示上浮 20%
     */
    private BigDecimal discountRate;

    /**
     * 适用座位位置：WINDOW（靠窗）、AISLE（过道）、MIDDLE（中间）、
     * ALL（所有位置）
     */
    private String seatPosition;

    /**
     * 规则优先级，数值越小优先级越高。当多条规则同时满足时，按优先级顺序依次应用
     */
    private Integer priority;

    /**
     * 规则是否启用：1表示启用，0表示禁用
     */
    private Integer enabled;

    /**
     * 规则创建时间，插入数据时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
