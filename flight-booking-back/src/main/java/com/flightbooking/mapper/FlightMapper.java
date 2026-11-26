package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.Flight;
import org.apache.ibatis.annotations.Mapper;

/**
 * 航班数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 航班查询涉及多条件筛选（出发地、目的地、日期、价格区间等），
 * 通常需要配合 MyBatis-Plus 的 QueryWrapper 或自定义 XML SQL 实现复杂查询。
 *
 * @author flightbooking
 */
@Mapper
public interface FlightMapper extends BaseMapper<Flight> {
}
