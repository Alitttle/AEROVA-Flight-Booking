package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.FlightSeat;
import org.apache.ibatis.annotations.Mapper;

/**
 * 航班座位数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 座位查询通常基于航班 ID（flightId）进行过滤，并支持按舱位等级、座位状态等条件筛选。
 * 座位状态的更新依赖乐观锁（@Version）防止并发冲突。
 *
 * @author flightbooking
 */
@Mapper
public interface FlightSeatMapper extends BaseMapper<FlightSeat> {
}
