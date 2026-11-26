package com.flightbooking.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户实体类，对应数据库中的 user 表。
 * 用于存储系统用户的基本信息，包括登录凭证、联系方式、角色和状态等。
 *
 * @author flightbooking
 */
@Data
@TableName("user")
public class User {

    /**
     * 用户唯一标识，主键自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 用户名，用于登录，不可重复
     */
    private String username;

    /**
     * 登录密码，存储加密后的密文
     */
    private String password;

    /**
     * 手机号码，可用于登录和接收通知
     */
    private String phone;

    /**
     * 电子邮箱，可用于找回密码和接收通知
     */
    private String email;

    /**
     * 用户角色：USER（普通用户）、ADMIN（管理员）
     */
    private String role;

    /**
     * 账户状态：ACTIVE（正常）、DISABLED（已禁用）
     */
    private String status;

    /**
     * 记录创建时间，插入数据时由 MyBatis-Plus 自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 记录最后更新时间，插入和更新时由 MyBatis-Plus 自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记：0表示未删除，1表示已删除
     * MyBatis-Plus 的 @TableLogic 注解会自动处理逻辑删除逻辑
     */
    @TableLogic
    private Integer deleted;
}
