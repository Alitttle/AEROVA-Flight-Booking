package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.Order;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 订单查询通常涉及按用户 ID 查询历史订单、按订单状态筛选等场景，
 * 配合 MyBatis-Plus 的 QueryWrapper 或自定义 SQL 实现复杂业务查询。
 *
 * @author flightbooking
 */
@Mapper
public interface OrderMapper extends BaseMapper<Order> {
}
