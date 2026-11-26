package com.flightbooking.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.flightbooking.dto.OrderCreateDTO;
import com.flightbooking.dto.SeatConfirmDTO;
import com.flightbooking.entity.Order;

import java.util.Map;

/**
 * 订单服务接口
 * <p>
 * 继承 MyBatis-Plus 的 IService，管理机票订单的完整生命周期：
 * 创建订单、选座确认、排队候补、支付、取消和状态管理。
 */
public interface OrderService extends IService<Order> {

    /**
     * 创建订单
     * <p>根据航班信息和乘机人列表创建订单，计算价格（含舱位费率调整和动态定价）。
     * 每个乘机人产生一条子订单记录，共享同一个订单号</p>
     *
     * @param userId 下单用户 ID
     * @param dto    订单创建请求，包含航班 ID、乘机人列表、舱位、联系人等
     * @return 包含 orderNo、totalPrice、status 等信息的 Map
     * @throws RuntimeException 当航班不存在、已取消或已售罄时抛出
     */
    Map<String, Object> createOrder(Long userId, OrderCreateDTO dto);

    /**
     * 确认选座
     * <p>使用 Redis 分布式锁和乐观锁机制确保座位分配的并发安全。
     * 校验订单状态和选座超时（5分钟），更新座位状态和订单状态</p>
     *
     * @param userId 操作人用户 ID
     * @param dto    选座确认请求，包含订单 ID 和座位分配列表
     * @throws RuntimeException 当订单不存在、状态异常、超时或座位冲突时抛出
     */
    void confirmSeats(Long userId, SeatConfirmDTO dto);

    /**
     * 加入候补排队
     * <p>当航班座位已售罄时，将用户订单信息序列化后存入 Redis List 中排队等候</p>
     *
     * @param userId   用户 ID
     * @param flightId 航班 ID
     * @param dto      订单创建请求，包含乘机人和联系人信息
     * @return 包含排队序号和等候人数的 Map
     */
    Map<String, Object> joinQueue(Long userId, Long flightId, OrderCreateDTO dto);

    /**
     * 查询订单详情
     *
     * @param orderId 订单主键 ID
     * @return 订单实体
     */
    Order getOrderDetail(Long orderId);

    /**
     * 支付订单
     * <p>模拟支付流程，将订单状态从"待支付"变更为"已出票"，
     * 同一订单号下的所有子订单同步更新</p>
     *
     * @param userId  支付用户 ID
     * @param orderId 订单主键 ID
     * @throws RuntimeException 当订单不存在或状态异常时抛出
     */
    void payOrder(Long userId, Long orderId);

    /**
     * 取消订单
     * <p>释放已选座位的状态（恢复为 available），恢复航班可用座位数，然后删除订单记录</p>
     *
     * @param userId  操作用户 ID
     * @param orderId 订单主键 ID
     */
    void cancelOrder(Long userId, Long orderId);

    /**
     * 更新订单状态
     * <p>手动更新订单状态，同一订单号下所有子订单状态同步变更</p>
     *
     * @param userId  操作用户 ID
     * @param orderId 订单主键 ID
     * @param status  目标状态字符串
     */
    void updateOrderStatus(Long userId, Long orderId, String status);
}
