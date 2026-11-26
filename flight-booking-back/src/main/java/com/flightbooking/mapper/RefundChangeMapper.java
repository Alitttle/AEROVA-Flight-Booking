package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.RefundChange;
import org.apache.ibatis.annotations.Mapper;

/**
 * 退改签数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 退改签记录涉及退票（REFUND）和改签（CHANGE）两种业务场景，
 * 查询时通常按订单 ID 或操作类型进行筛选。
 *
 * @author flightbooking
 */
@Mapper
public interface RefundChangeMapper extends BaseMapper<RefundChange> {
}
