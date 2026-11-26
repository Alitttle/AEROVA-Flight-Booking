package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.PriceRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 价格规则数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法。
 * 价格规则用于实现灵活的差异化定价，查询时通常按启用状态（enabled=1）
 * 和优先级（priority 升序）进行筛选。
 *
 * @author flightbooking
 */
@Mapper
public interface PriceRuleMapper extends BaseMapper<PriceRule> {
}
