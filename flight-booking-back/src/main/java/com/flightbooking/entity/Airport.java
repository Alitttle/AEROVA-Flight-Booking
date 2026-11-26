package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/**
 * 机场/城市实体类，对应数据库中的 airport 表。
 * 记录通航城市的名称和三字代码，用于航班搜索时出发地和目的地的选择。
 * 城市代码通常遵循 IATA 三字码标准，如 PEK（北京）、SHA（上海）。
 *
 * @author flightbooking
 */
@Data
@TableName("airport")
public class Airport {

    /**
     * 机场/城市唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 城市名称，如 "北京"、"上海"、"广州"
     */
    private String cityName;

    /**
     * 城市/机场三字代码（IATA 编码），如 "PEK"、"SHA"、"CAN"
     */
    private String cityCode;
}
