package com.flightbooking.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.flightbooking.dto.LoginDTO;
import com.flightbooking.dto.RegisterDTO;
import com.flightbooking.entity.User;

import java.util.Map;

/**
 * 用户服务接口
 * <p>
 * 继承 MyBatis-Plus 的 IService，提供基础 CRUD 能力。
 * 扩展了用户认证（登录/注册）和个人信息管理相关的业务方法。
 */
public interface UserService extends IService<User> {

    /**
     * 用户登录
     * <p>验证用户名和密码，生成并返回 JWT Token</p>
     *
     * @param dto 登录请求，包含用户名和密码
     * @return 包含 token 和 userInfo 的 Map
     * @throws RuntimeException 当用户名不存在、密码错误或账号被禁用时抛出
     */
    Map<String, Object> login(LoginDTO dto);

    /**
     * 用户注册
     * <p>检查用户名唯一性，对密码进行 BCrypt 加密后保存新用户</p>
     *
     * @param dto 注册请求，包含用户名、密码、手机号
     * @throws RuntimeException 当用户名已存在时抛出
     */
    void register(RegisterDTO dto);

    /**
     * 获取用户信息
     * <p>根据用户 ID 查询用户详情，返回前对密码字段进行脱敏</p>
     *
     * @param userId 用户主键 ID
     * @return 用户实体（密码字段为 null）
     */
    User getUserInfo(Long userId);
}
