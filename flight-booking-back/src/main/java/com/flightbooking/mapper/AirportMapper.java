package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.Airport;
import org.apache.ibatis.annotations.Mapper;

/**
 * 机场/城市数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 城市数据为相对静态的基础数据，主要用于前台搜索下拉框的数据源。
 *
 * @author flightbooking
 */
@Mapper
public interface AirportMapper extends BaseMapper<Airport> {
}
