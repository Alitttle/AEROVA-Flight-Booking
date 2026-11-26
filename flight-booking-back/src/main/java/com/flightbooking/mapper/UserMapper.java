package com.flightbooking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flightbooking.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户数据访问层 Mapper 接口。
 * 继承 MyBatis-Plus 的 BaseMapper，自动获得基本的 CRUD 操作方法
 * （如 insert、deleteById、updateById、selectById、selectList 等）。
 * 可通过在 XML 映射文件或注解中定义自定义 SQL 来扩展查询能力。
 *
 * @author flightbooking
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
