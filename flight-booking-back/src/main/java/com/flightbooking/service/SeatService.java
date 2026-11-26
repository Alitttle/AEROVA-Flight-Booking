package com.flightbooking.service;

import java.util.Map;

/**
 * 座位服务接口
 * <p>
 * 管理航班座位的生成和查询，支持按舱位（商务舱、超级经济舱、经济舱）划分座位布局，
 * 并提供座位图的格式化展示功能。
 */
public interface SeatService {

    /**
     * 获取航班座位图
     * <p>按舱位（商务舱/超级经济舱/经济舱）和排数分组返回座位布局，
     * 如果座位数据不存在则自动生成 180 座的默认布局</p>
     *
     * @param flightId 航班主键 ID
     * @return 包含 flightId 和 cabins（按舱位分组的座位数据）的 Map
     */
    Map<String, Object> getSeatMap(Long flightId);

    /**
     * 自动生成座位布局
     * <p>按标准客机布局生成座位：
     * <ul>
     *   <li>商务舱（1-2排，2-2布局，共8座）</li>
     *   <li>超级经济舱（3-6排，3-3布局，共24座）</li>
     *   <li>经济舱（7-30排，3-3布局，共144座）</li>
     * </ul>
     * 随机标记约 15% 的座位为已售状态，紧急出口排靠窗座位标记为封锁
     *
     * @param flightId   航班主键 ID
     * @param totalSeats 总座位数（默认 180）
     */
    void generateSeats(Long flightId, Integer totalSeats);
}
