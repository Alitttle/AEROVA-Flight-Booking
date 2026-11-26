package com.flightbooking.common;

import lombok.Data;

/**
 * 统一响应结果封装类（泛型）。
 * 用于规范化后端接口的返回格式，所有 Controller 方法的返回值都应该包装为 R 对象。
 * 包含三个属性：状态码（code）、提示消息（message）、业务数据（data）。
 *
 * <p>使用示例：
 * <pre>
 *   // 成功返回数据
 *   return R.ok(data);
 *   // 成功返回自定义消息和数据
 *   return R.ok("操作成功", data);
 *   // 业务失败
 *   return R.fail("用户名已存在");
 *   // 指定错误码的失败
 *   return R.fail(401, "未登录");
 * </pre>
 *
 * @param <T> 业务数据的类型，可以是任意对象、集合或 null
 * @author flightbooking
 */
@Data
public class R<T> {

    /**
     * 状态码：200 表示成功，400 表示客户端错误，500 表示服务器错误，
     * 也可自定义其他业务状态码
     */
    private int code;

    /**
     * 提示消息，描述操作结果或错误原因
     */
    private String message;

    /**
     * 响应数据，泛型类型，成功时携带业务数据，失败时为 null
     */
    private T data;

    /**
     * 私有构造函数，强制通过静态工厂方法创建实例。
     *
     * @param code    状态码
     * @param message 提示消息
     * @param data    响应数据
     */
    private R(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /**
     * 创建成功响应（状态码 200），携带业务数据。
     *
     * @param data 业务数据，可为 null
     * @param <T>  业务数据类型
     * @return 包含成功状态和数据的新 R 实例
     */
    public static <T> R<T> ok(T data) {
        return new R<>(200, "success", data);
    }

    /**
     * 创建成功响应（状态码 200），携带自定义消息和业务数据。
     *
     * @param message 自定义成功提示消息
     * @param data    业务数据，可为 null
     * @param <T>     业务数据类型
     * @return 包含成功状态、自定义消息和数据的新 R 实例
     */
    public static <T> R<T> ok(String message, T data) {
        return new R<>(200, message, data);
    }

    /**
     * 创建失败响应，携带自定义状态码和错误消息，数据为 null。
     *
     * @param code    错误状态码
     * @param message 错误提示消息
     * @param <T>     业务数据类型
     * @return 包含失败状态和错误消息的新 R 实例（data 为 null）
     */
    public static <T> R<T> fail(int code, String message) {
        return new R<>(code, message, null);
    }

    /**
     * 创建失败响应（默认状态码 400），携带错误消息，数据为 null。
     * 适用于参数校验失败、业务逻辑不通过等客户端错误场景。
     *
     * @param message 错误提示消息
     * @param <T>     业务数据类型
     * @return 包含失败状态和错误消息的新 R 实例（data 为 null）
     */
    public static <T> R<T> fail(String message) {
        return new R<>(400, message, null);
    }
}
