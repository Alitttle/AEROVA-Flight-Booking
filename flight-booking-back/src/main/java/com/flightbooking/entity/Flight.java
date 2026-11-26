package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonGetter;
import lombok.Data;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 航班实体类，对应数据库中的 flight 表。
 * 存储航班的核心信息，包括航线、时间、价格、座位和天气等数据。
 * 飞行时长（duration）通过起降时间动态计算，保证数据准确性。
 *
 * @author flightbooking
 */
@Data
@TableName("flight")
public class Flight {

    /**
     * 航班唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 航班号，如 CA1234、MU5678 等
     */
    private String flightNo;

    /**
     * 关联的航空公司 ID，对应 airline 表主键
     */
    private Long airlineId;

    /**
     * 航空公司名称（冗余字段，避免连表查询）
     */
    private String airlineName;

    /**
     * 出发城市名称
     */
    private String departure;

    /**
     * 到达城市名称
     */
    private String destination;

    /**
     * 航班计划出发时间，JSON 序列化格式为 "yyyy-MM-dd HH:mm:ss"
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime departureTime;

    /**
     * 航班计划到达时间，JSON 序列化格式为 "yyyy-MM-dd HH:mm:ss"
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime arrivalTime;

    /**
     * 飞行时长（分钟），存储字段。
     * 优先通过 getDuration() 方法动态计算，若起降时间不完整则取该字段值。
     */
    private Integer duration;

    /**
     * 动态计算飞行时长（分钟）。
     * 如果出发时间和到达时间都存在，则根据两者差值实时计算；
     * 否则回退到直接存储的 duration 字段值。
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
     * 执飞机型，如 "Boeing 737-800"、"Airbus A320"
     */
    private String aircraft;

    /**
     * 是否直飞：1表示直飞，0表示经停或转机
     */
    private Integer isDirect;

    /**
     * 行李额度说明，如 "20kg"、"2件23kg"
     */
    private String baggageAllowance;

    /**
     * 基础票价，单位为元
     */
    private Integer price;

    /**
     * 当前可售座位数量
     */
    private Integer seatsAvailable;

    /**
     * 航班总座位数
     */
    private Integer totalSeats;

    /**
     * 航班状态：SCHEDULED（计划中）、BOARDING（登机中）、DEPARTED（已起飞）、
     * ARRIVED（已到达）、CANCELLED（已取消）、DELAYED（延误）
     */
    private String status;

    /**
     * 历史准点率，百分比数值，如 95 表示 95% 的准点率
     */
    private Integer onTimeRate;

    /**
     * 出发地当前天气状况描述
     */
    private String departureWeather;

    /**
     * 目的地当前天气状况描述
     */
    private String destinationWeather;

    /**
     * 记录创建时间，插入数据时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 记录最后更新时间，插入和更新时自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记：0表示未删除，1表示已删除
     */
    @TableLogic
    private Integer deleted;
}
