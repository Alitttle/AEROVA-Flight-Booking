package com.flightbooking.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flightbooking.dto.OrderCreateDTO;
import com.flightbooking.dto.SeatConfirmDTO;
import com.flightbooking.entity.Flight;
import com.flightbooking.entity.FlightSeat;
import com.flightbooking.entity.Order;
import com.flightbooking.entity.PriceRule;
import com.flightbooking.mapper.FlightMapper;
import com.flightbooking.mapper.FlightSeatMapper;
import com.flightbooking.mapper.OrderMapper;
import com.flightbooking.mapper.PriceRuleMapper;
import com.flightbooking.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单服务实现类
 * <p>
 * 实现机票订单的完整业务流程，包括：
 * <ul>
 *   <li>订单创建与动态定价（舱位费率 + 乘客类型折扣）</li>
 *   <li>座位确认（Redis 分布式锁 + 数据库乐观锁双重并发控制）</li>
 *   <li>候补排队（基于 Redis List 的 FIFO 队列）</li>
 *   <li>支付、取消和状态管理</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements OrderService {

    private final FlightMapper flightMapper;
    private final FlightSeatMapper seatMapper;
    private final PriceRuleMapper priceRuleMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 创建订单 - 生成订单编号、计算动态价格、为每个乘机人创建子订单
     * <p>使用 @Transactional 保证原子性，一个订单号下有多个子订单（每人一条记录）</p>
     *
     * <p>价格计算算法：
     * <ol>
     *   <li>获取航班基础价格（basePrice）</li>
     *   <li>根据舱位等级查找定价规则中的费率（如商务舱 2.0x、经济舱 1.0x）</li>
     *   <li>基础价格乘以舱位费率得到调整价格（adjustedPrice）</li>
     *   <li>根据乘机人类型应用折扣：儿童 5 折、婴儿 1 折、成人全价</li>
     *   <li>所有乘机人价格求和得到订单总价</li>
     * </ol>
     *
     * @param userId 下单用户 ID
     * @param dto    订单创建请求
     * @return 包含 orderNo、totalPrice、status 的 Map
     * @throws RuntimeException 当航班不存在、已取消或已售罄时抛出
     */
    @Override
    @Transactional
    public Map<String, Object> createOrder(Long userId, OrderCreateDTO dto) {
        // 校验航班状态
        Flight flight = flightMapper.selectById(dto.getFlightId());
        if (flight == null) throw new RuntimeException("航班不存在");
        if ("取消".equals(flight.getStatus())) throw new RuntimeException("该航班已取消，无法预订");
        if (flight.getSeatsAvailable() <= 0) throw new RuntimeException("该航班已售罄，请尝试加入排队");

        // 生成唯一订单号：ORD + 时间戳 + 随机短串
        String orderNo = "ORD" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + IdUtil.fastSimpleUUID().substring(0, 6);

        // ========== 价格计算 ==========
        int basePrice = flight.getPrice();                            // 航班基础票价
        String cabin = dto.getCabin() != null ? dto.getCabin() : "economy";  // 默认经济舱

        // 动态定价：从数据库查询启用的价格规则，按优先级排序
        List<PriceRule> rules = priceRuleMapper.selectList(
                new LambdaQueryWrapper<PriceRule>()
                        .eq(PriceRule::getEnabled, 1)           // 只取启用的规则
                        .orderByDesc(PriceRule::getPriority));   // 按优先级从高到低
        double cabinRate = getCabinRate(rules, cabin);           // 匹配舱位费率（默认 1.0）
        int adjustedPrice = (int) (basePrice * cabinRate);       // 应用费率后的调整价格

        // 为每个乘机人创建子订单
        List<OrderCreateDTO.PassengerDTO> passengers = dto.getPassengers();
        int totalPrice = 0;
        for (OrderCreateDTO.PassengerDTO p : passengers) {
            Order order = new Order();
            order.setOrderNo(orderNo);
            order.setUserId(userId);
            order.setFlightId(flight.getId());
            order.setFlightNo(flight.getFlightNo());
            order.setAirlineName(flight.getAirlineName());
            order.setDeparture(flight.getDeparture());
            order.setDestination(flight.getDestination());
            order.setDepartureTime(flight.getDepartureTime());
            order.setArrivalTime(flight.getArrivalTime());
            // 计算航程时长（分钟），优先使用数据库中已有的 duration，否则计算时间差
            order.setDuration(flight.getDuration() != null ? flight.getDuration() :
                    (int) Duration.between(flight.getDepartureTime(), flight.getArrivalTime()).toMinutes());
            order.setPassengerName(p.getName());
            order.setPassengerType(p.getType() != null ? p.getType() : "adult");   // 默认成人
            order.setIdType(p.getIdType() != null ? p.getIdType() : "idcard");     // 默认身份证
            order.setIdNumber(p.getIdNumber());
            order.setCabin(cabin);

            // 根据乘机人类型应用价格折扣
            int passengerPrice = adjustedPrice;
            if ("child".equals(p.getType())) passengerPrice = (int) (adjustedPrice * 0.5);   // 儿童 5 折
            if ("infant".equals(p.getType())) passengerPrice = (int) (adjustedPrice * 0.1);  // 婴儿 1 折
            order.setPrice(passengerPrice);
            totalPrice += passengerPrice;

            order.setStatus("待选座");     // 初始状态：等待用户选座
            order.setContactName(dto.getContact() != null ? dto.getContact().getName() : "");
            order.setContactPhone(dto.getContact() != null ? dto.getContact().getPhone() : "");
            order.setContactEmail(dto.getContact() != null ? dto.getContact().getEmail() : "");
            this.save(order);
        }

        return Map.of("orderId", this.list(new LambdaQueryWrapper<Order>()
                        .eq(Order::getOrderNo, orderNo)).stream().findFirst().map(Order::getId).orElse(0L),
                "orderNo", orderNo, "totalPrice", totalPrice, "status", "待选座");
    }

    /**
     * 确认选座 - 使用双重并发控制（Redis 分布式锁 + 乐观锁）保证座位不超卖
     * <p>
     * 并发控制策略：
     * <ol>
     *   <li>Redis 分布式锁（setIfAbsent + 30 秒超时）：防止同一座位被多个用户同时选择</li>
     *   <li>数据库乐观锁（version 字段）：防止 Redis 锁失效后的并发更新</li>
     * </ol>
     * 双层保护确保高并发场景下的座位分配正确性。
     *
     * <p>业务校验：
     * <ul>
     *   <li>订单状态必须为"待选座"或"待支付"</li>
     *   <li>订单创建时间在 5 分钟内（防止超时选座）</li>
     *   <li>座位必须处于 available 状态</li>
     * </ul>
     *
     * @param userId 操作人用户 ID
     * @param dto    选座确认请求
     */
    @Override
    @Transactional
    public void confirmSeats(Long userId, SeatConfirmDTO dto) {
        Order order = this.getById(dto.getOrderId());
        if (order == null) throw new RuntimeException("订单不存在");

        // 校验订单状态：只有待选座和待支付的订单可以确认座位
        if (!"待选座".equals(order.getStatus()) && !"待支付".equals(order.getStatus())) {
            throw new RuntimeException("订单状态异常，当前状态：" + order.getStatus());
        }

        // 选座超时检查：超过 5 分钟的订单自动标记为超时
        if (order.getCreateTime() != null &&
                Duration.between(order.getCreateTime(), LocalDateTime.now()).toMinutes() > 5) {
            this.update(null, new LambdaUpdateWrapper<Order>()
                    .eq(Order::getOrderNo, order.getOrderNo())
                    .set(Order::getStatus, "已超时"));
            throw new RuntimeException("订单已超时，请重新预订");
        }

        // 逐个处理座位分配
        for (SeatConfirmDTO.SeatAssign assign : dto.getSeats()) {
            // ===== 第一层：Redis 分布式锁 =====
            String lockKey = "seat_lock:" + assign.getSeatId();
            // SETNX + 30秒过期：原子性地获取锁
            Boolean locked = redisTemplate.opsForValue()
                    .setIfAbsent(lockKey, String.valueOf(userId), Duration.ofSeconds(30));

            if (!Boolean.TRUE.equals(locked)) {
                throw new RuntimeException("座位 " + assign.getSeatLabel() + " 正在被其他人选择，请重新选择");
            }

            try {
                // ===== 第二层：乐观锁 =====
                FlightSeat seat = seatMapper.selectById(assign.getSeatId());
                if (seat == null || !"available".equals(seat.getStatus())) {
                    throw new RuntimeException("座位 " + assign.getSeatLabel() + " 已被抢走");
                }

                // 乐观锁更新：WHERE 条件中包含 version，只有版本号匹配才更新成功
                // 如果有并发请求先更新了该座位，version 会递增，当前更新将影响 0 行
                int updated = seatMapper.update(null,
                        new LambdaUpdateWrapper<FlightSeat>()
                                .eq(FlightSeat::getId, assign.getSeatId())
                                .eq(FlightSeat::getVersion, seat.getVersion())     // 乐观锁条件：版本号匹配
                                .eq(FlightSeat::getStatus, "available")            // 双重确认座位可用
                                .set(FlightSeat::getStatus, "sold")                // 标记为已售
                                .set(FlightSeat::getVersion, seat.getVersion() + 1));  // 版本号递增

                if (updated == 0) {
                    throw new RuntimeException("座位 " + assign.getSeatLabel() + " 并发冲突，请重试");
                }

                // 更新对应乘机人子订单的座位信息和状态
                Order passengerOrder = this.getOne(new LambdaQueryWrapper<Order>()
                        .eq(Order::getOrderNo, order.getOrderNo())
                        .eq(Order::getPassengerName, assign.getPassengerName()));
                if (passengerOrder != null) {
                    passengerOrder.setSeatId(assign.getSeatId());
                    passengerOrder.setSeatNo(assign.getSeatLabel());
                    passengerOrder.setStatus("待支付");   // 选座完成后状态变为待支付
                    this.updateById(passengerOrder);
                }
            } finally {
                // 无论成功与否，最终都要释放 Redis 锁
                redisTemplate.delete(lockKey);
            }
        }

        // 扣减航班可用座位数
        Flight flight = flightMapper.selectById(order.getFlightId());
        if (flight != null) {
            int seatsReduced = dto.getSeats().size();
            flight.setSeatsAvailable(Math.max(0, flight.getSeatsAvailable() - seatsReduced));
            flightMapper.updateById(flight);

            // 如果座位已满，后续订票者会看到排队提示
            if (flight.getSeatsAvailable() <= 0) {
                log.info("航班 {} 座位已售罄", flight.getFlightNo());
            }
        }
    }

    /**
     * 加入候补排队
     * <p>将用户订单信息序列化为 JSON 后存入 Redis List（右侧入队），
     * 退票时从 List 左侧出队（FIFO 先到先得）为候补用户补票</p>
     *
     * @param userId   用户 ID
     * @param flightId 航班 ID
     * @param dto      订单创建请求
     * @return 包含排队序号和等候提示的 Map
     */
    @Override
    public Map<String, Object> joinQueue(Long userId, Long flightId, OrderCreateDTO dto) {
        Flight flight = flightMapper.selectById(flightId);
        if (flight == null) throw new RuntimeException("航班不存在");

        String queueKey = "flight_queue:" + flightId;
        try {
            // 构建排队数据
            Map<String, Object> queueData = new HashMap<>();
            queueData.put("userId", userId);
            queueData.put("flightId", flightId);
            queueData.put("passengers", dto.getPassengers());
            queueData.put("contact", dto.getContact());
            queueData.put("joinTime", LocalDateTime.now().toString());

            // 序列化后推入 Redis List 右侧
            String json = objectMapper.writeValueAsString(queueData);
            redisTemplate.opsForList().rightPush(queueKey, json);
            Long queueSize = redisTemplate.opsForList().size(queueKey);

            return Map.of("queueNumber", queueSize, "message",
                    "已加入排队队列，您前面还有 " + (queueSize - 1) + " 人");
        } catch (Exception e) {
            throw new RuntimeException("加入排队失败: " + e.getMessage());
        }
    }

    /**
     * 查询订单详情
     *
     * @param orderId 订单主键 ID
     * @return 订单实体
     */
    @Override
    public Order getOrderDetail(Long orderId) {
        return this.getById(orderId);
    }

    /**
     * 支付订单 - 模拟支付流程
     * <p>校验订单状态为"待支付"后，将同一订单号下所有子订单状态更新为"已出票"</p>
     *
     * @param userId  支付用户 ID
     * @param orderId 订单主键 ID
     * @throws RuntimeException 当订单不存在或状态不匹配时抛出
     */
    @Override
    public void payOrder(Long userId, Long orderId) {
        Order order = this.getById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!"待支付".equals(order.getStatus())) {
            throw new RuntimeException("订单状态异常，当前状态：" + order.getStatus());
        }
        // 模拟支付成功，更新订单状态为已出票
        order.setStatus("已出票");
        // 批量更新同一订单号下所有子订单的状态
        this.update(new LambdaUpdateWrapper<Order>()
                .eq(Order::getOrderNo, order.getOrderNo())
                .set(Order::getStatus, "已出票"));
    }

    /**
     * 取消订单 - 释放座位并删除订单
     * <p>处理流程：
     * <ol>
     *   <li>获取同一订单号下的所有子订单</li>
     *   <li>遍历恢复每个已选座位的状态为 available</li>
     *   <li>恢复航班可用座位数</li>
     *   <li>删除所有子订单记录</li>
     * </ol>
     *
     * @param userId  操作用户 ID
     * @param orderId 订单主键 ID
     */
    @Override
    public void cancelOrder(Long userId, Long orderId) {
        Order order = this.getById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 获取该订单号下的所有订单（一个订单号可能对应多个乘机人子订单）
        List<Order> orders = this.list(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, order.getOrderNo()));

        // 恢复座位状态：将已售座位重新标记为 available
        for (Order o : orders) {
            if (o.getSeatId() != null) {
                seatMapper.update(null, new LambdaUpdateWrapper<FlightSeat>()
                        .eq(FlightSeat::getId, o.getSeatId())
                        .set(FlightSeat::getStatus, "available"));
            }
        }

        // 恢复航班可用座位数（加上被取消的订单数量）
        if (order.getFlightId() != null) {
            Flight flight = flightMapper.selectById(order.getFlightId());
            if (flight != null) {
                flight.setSeatsAvailable(flight.getSeatsAvailable() + orders.size());
                flightMapper.updateById(flight);
            }
        }

        // 删除订单（物理删除，用户取消视为放弃订单）
        this.remove(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, order.getOrderNo()));
    }

    /**
     * 更新订单状态
     * <p>批量更新同一订单号下所有子订单的状态</p>
     *
     * @param userId  操作用户 ID
     * @param orderId 订单主键 ID
     * @param status  目标状态字符串
     */
    @Override
    public void updateOrderStatus(Long userId, Long orderId, String status) {
        Order order = this.getById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        // 批量更新同订单号的所有子订单
        this.update(new LambdaUpdateWrapper<Order>()
                .eq(Order::getOrderNo, order.getOrderNo())
                .set(Order::getStatus, status));
    }

    /**
     * 从定价规则列表中匹配舱位费率
     * <p>遍历规则列表，匹配舱位等级、座位位置和日期类型的通用规则（all-all-all）</p>
     *
     * @param rules 启用的定价规则列表（已按优先级排序）
     * @param cabin 舱位等级（business/premium/economy）
     * @return 匹配到的折扣费率，默认返回 1.0（即不调整）
     */
    private double getCabinRate(List<PriceRule> rules, String cabin) {
        for (PriceRule rule : rules) {
            // 匹配通用规则：指定舱位且适用于所有座位和所有日期
            if (rule.getCabinClass().equals(cabin) &&
                    "all".equals(rule.getSeatPosition()) &&
                    "all".equals(rule.getDateType())) {
                return rule.getDiscountRate().doubleValue();
            }
        }
        return 1.0;  // 无匹配规则时默认不调整价格
    }
}
