package com.flightbooking.dto;

import lombok.Data;

/**
 * 航班搜索请求 DTO（数据传输对象）。
 * 封装前端提交的航班搜索条件，支持基础搜索（出发地、目的地、日期）
 * 和高级筛选（航空公司、时间段、价格区间、是否直飞等）。
 * 通过 admin 字段区分普通用户搜索和管理员搜索（管理员可查看所有状态航班）。
 *
 * @author flightbooking
 */
@Data
public class FlightSearchDTO {

    /**
     * 出发城市名称，必填
     */
    private String departure;

    /**
     * 目的地城市名称，必填
     */
    private String destination;

    /**
     * 航班号（精确搜索），选填
     */
    private String flightNo;

    /**
     * 出发日期，格式为 "yyyy-MM-dd"
     */
    private String date;

    // ==================== 高级筛选条件 ====================

    /**
     * 航空公司名称，用于按航空公司筛选
     */
    private String airline;

    /**
     * 时间段筛选：MORNING（上午 6:00-12:00）、AFTERNOON（下午 12:00-18:00）、
     * EVENING（晚上 18:00-次日 6:00）
     */
    private String timeRange;

    /**
     * 最低票价（单位为元），筛选价格区间的下限
     */
    private Integer priceMin;

    /**
     * 最高票价（单位为元），筛选价格区间的上限
     */
    private Integer priceMax;

    /**
     * 是否仅显示直飞航班：true 表示仅直飞，false 或 null 表示不限
     */
    private Boolean isDirect;

    /**
     * 行李额度要求，如 "20kg"、"2件"
     */
    private String baggage;

    // ==================== 管理员查询标识 ====================

    /**
     * 是否管理员查询模式。
     * 为 true 时管理员可以看到所有状态的航班（包括已取消的），
     * 普通用户只能看到可预订的航班
     */
    private Boolean admin;
}
