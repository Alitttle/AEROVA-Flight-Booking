package com.flightbooking.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

/**
 * 订单创建请求 DTO（数据传输对象）。
 * 封装前端提交的订单创建数据，包括航班信息、乘客列表、联系人信息和座位偏好。
 * 包含两个内部静态类：PassengerDTO（乘客信息）和 ContactDTO（联系人信息）。
 *
 * @author flightbooking
 */
@Data
public class OrderCreateDTO {

    /**
     * 预订的航班 ID，不能为空
     */
    @NotNull
    private Long flightId;

    /**
     * 选择的舱位等级：ECONOMY（经济舱）、BUSINESS（商务舱）、FIRST（头等舱）
     */
    private String cabin;

    /**
     * 乘客信息列表，至少包含一位乘客，不能为空
     */
    @NotEmpty
    private List<PassengerDTO> passengers;

    /**
     * 订单联系人信息，用于接收订单通知
     */
    private ContactDTO contact;

    /**
     * 座位偏好列表，如 ["靠窗", "靠过道"]。
     * 系统将根据偏好自动分配座位
     */
    private List<String> seatPreference;

    /**
     * 前端计算的总票价，后端会重新计算以校验价格一致性
     */
    private Integer totalPrice;

    /**
     * 乘客信息内部类。
     * 描述每位乘机人的基本信息，包括姓名、证件类型、证件号码和乘客类型。
     */
    @Data
    public static class PassengerDTO {

        /**
         * 乘客姓名，与证件上的姓名保持一致
         */
        private String name;

        /**
         * 证件类型：ID_CARD（身份证）、PASSPORT（护照）等
         */
        private String idType;

        /**
         * 证件号码
         */
        private String idNumber;

        /**
         * 乘客类型：ADULT（成人）、CHILD（儿童）、INFANT（婴儿）
         */
        private String type;

        /**
         * 乘客出生日期，用于年龄校验和儿童票/婴儿票判断
         */
        private String birthday;

        /**
         * 关联成人乘客的索引（从 0 开始）。
         * 儿童和婴儿票需要绑定一位成人乘客，该字段指向成人乘客在 passengers 列表中的位置。
         * 成人乘客该字段为 null
         */
        private Integer linkedAdultIndex;
    }

    /**
     * 联系人信息内部类。
     * 订单的联系人可能与乘客不同，用于接收订单确认短信和邮件。
     */
    @Data
    public static class ContactDTO {

        /**
         * 联系人姓名
         */
        private String name;

        /**
         * 联系人手机号，用于接收短信通知
         */
        private String phone;

        /**
         * 联系人电子邮箱，用于接收订单确认邮件
         */
        private String email;
    }
}
