package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.Airline;
import org.apache.ibatis.annotations.Mapper;

/**
 * 航空公司数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 航空公司为相对静态的基础数据，通常只涉及查询操作。
 *
 * @author flightbooking
 */
@Mapper
public interface AirlineMapper extends BaseMapper<Airline> {
}
