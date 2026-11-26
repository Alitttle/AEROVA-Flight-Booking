package com.flightbooking.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户登录请求 DTO（数据传输对象）。
 * 封装前端提交的登录表单数据，包含用户名和密码两个必填字段。
 * 使用 Jakarta Validation 注解确保参数不为空，在 Controller 层自动校验。
 *
 * @author flightbooking
 */
@Data
public class LoginDTO {

    /**
     * 登录用户名，不能为空
     */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /**
     * 登录密码，不能为空。
     * 密码在传输时应经过前端初步加密，后端再进行验证
     */
    @NotBlank(message = "密码不能为空")
    private String password;
}
