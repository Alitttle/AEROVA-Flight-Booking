package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/**
 * 航空公司实体类，对应数据库中的 airline 表。
 * 存储航空公司的基础信息，包括名称和唯一代码。
 * 航空公司代码通常遵循 IATA 标准，如 CA（中国国航）、MU（东方航空）。
 *
 * @author flightbooking
 */
@Data
@TableName("airline")
public class Airline {

    /**
     * 航空公司唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 航空公司全称，如 "中国国际航空"、"中国东方航空"
     */
    private String airlineName;

    /**
     * 航空公司二字代码（IATA 编码），如 "CA"、"MU"、"CZ"等
     */
    private String airlineCode;
}
