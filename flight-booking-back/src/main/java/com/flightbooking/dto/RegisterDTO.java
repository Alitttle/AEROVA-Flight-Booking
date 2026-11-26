package com.flightbooking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 用户注册请求 DTO（数据传输对象）。
 * 封装前端提交的注册表单数据，包含用户名、密码和手机号。
 * 使用 Jakarta Validation 注解进行格式校验：
 * - 用户名和密码不能为空
 * - 手机号必须符合中国大陆手机号格式（11位，1开头，第二位为3-9）
 *
 * @author flightbooking
 */
@Data
public class RegisterDTO {

    /**
     * 注册用户名，不能为空。
     * 系统会检测用户名是否已存在，若重复则返回错误提示
     */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /**
     * 登录密码，不能为空。
     * 建议前端进行 MD5 或 BCrypt 加密后再传输，后端存储加密后的密文
     */
    @NotBlank(message = "密码不能为空")
    private String password;

    /**
     * 手机号码，必须符合中国大陆手机号格式。
     * 正则 ^1[3-9]\\d{9}$ 表示：1开头 + 第二位3-9 + 9位数字
     */
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;
}
