package com.flightbooking.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.flightbooking.dto.LoginDTO;
import com.flightbooking.dto.RegisterDTO;
import com.flightbooking.entity.User;
import com.flightbooking.mapper.UserMapper;
import com.flightbooking.service.UserService;
import com.flightbooking.utils.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 用户服务实现类
 * <p>
 * 继承 MyBatis-Plus 的 ServiceImpl，实现 UserService 接口。
 * 提供用户登录认证（JWT Token 签发）、注册和基本信息查询的核心业务逻辑。
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 用户登录 - 验证身份并签发 JWT Token
     * <p>处理流程：
     * <ol>
     *   <li>根据用户名查询用户记录</li>
     *   <li>检查账号是否被禁用</li>
     *   <li>使用 BCrypt 比对密码哈希值</li>
     *   <li>生成 JWT Token（包含用户 ID、用户名、角色）</li>
     *   <li>组装用户信息并脱敏（移除密码和删除标记字段）</li>
     * </ol>
     *
     * @param dto 登录请求，包含用户名和密码
     * @return 包含 token 和 userInfo 的 Map
     * @throws RuntimeException 当用户名不存在、密码错误或账号被禁用时抛出
     */
    @Override
    public Map<String, Object> login(LoginDTO dto) {
        // 步骤1：根据用户名查询用户
        User user = this.getOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));
        if (user == null) {
            throw new RuntimeException("用户名或密码错误");
        }
        // 步骤2：检查账号状态
        if ("disabled".equals(user.getStatus())) {
            throw new RuntimeException("账号已被禁用");
        }
        // 步骤3：BCrypt 密码比对——使用散列值匹配而非明文比较
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new RuntimeException("用户名或密码错误");
        }
        // 步骤4：生成 JWT Token，Claims 中包含用户 ID、用户名和角色
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        // 步骤5：序列化用户信息并脱敏
        Map<String, Object> userInfo = BeanUtil.beanToMap(user);
        userInfo.remove("password");  // 移除敏感字段
        userInfo.remove("deleted");   // 移除逻辑删除标记
        return Map.of("token", token, "userInfo", userInfo);
    }

    /**
     * 用户注册 - 创建新用户账号
     * <p>校验用户名唯一性，对密码进行 BCrypt 加密后保存</p>
     *
     * @param dto 注册请求，包含用户名、密码、手机号
     * @throws RuntimeException 当用户名已存在时抛出
     */
    @Override
    public void register(RegisterDTO dto) {
        // 检查用户名是否已被占用
        long count = this.count(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));
        if (count > 0) {
            throw new RuntimeException("用户名已存在");
        }
        // 构建新用户对象
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));  // BCrypt 加密存储
        user.setPhone(dto.getPhone());
        user.setRole("user");       // 默认注册为普通用户
        user.setStatus("active");   // 默认账号状态为启用
        this.save(user);
    }

    /**
     * 获取用户信息 - 查询并脱敏
     * <p>根据用户 ID 查询，返回前将密码字段置空以保证安全</p>
     *
     * @param userId 用户主键 ID
     * @return 用户实体（密码字段已脱敏）
     */
    @Override
    public User getUserInfo(Long userId) {
        User user = this.getById(userId);
        if (user != null) {
            user.setPassword(null);  // 安全脱敏：不向前端返回密码
        }
        return user;
    }
}
