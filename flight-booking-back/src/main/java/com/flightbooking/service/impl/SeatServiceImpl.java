package com.flightbooking.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.flightbooking.entity.FlightSeat;
import com.flightbooking.mapper.FlightSeatMapper;
import com.flightbooking.service.SeatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 座位服务实现类
 * <p>
 * 管理航班座位布局的生成和查询，支持标准客机三舱布局：
 * <ul>
 *   <li>商务舱（Business）：1-2排，2-2布局，共8座</li>
 *   <li>超级经济舱（Premium）：3-6排，3-3布局，共24座</li>
 *   <li>经济舱（Economy）：7-30排，3-3布局，共144座</li>
 * </ul>
 * 合计 180 座，座位状态包括：available（可选）、sold（已售）、blocked（封锁）。
 */
@Service
@RequiredArgsConstructor
public class SeatServiceImpl implements SeatService {

    private final FlightSeatMapper seatMapper;

    /**
     * 获取航班座位图 - 按舱位和排数分组返回可视化座位数据
     * <p>如果航班还没有座位数据，自动调用 generateSeats 生成默认 180 座布局</p>
     *
     * <p>数据结构：
     * <pre>
     * {
     *   "flightId": 1,
     *   "cabins": [
     *     {
     *       "type": "business",
     *       "name": "商务舱",
     *       "rows": [{"row": 1, "seats": [...]}, ...]
     *     },
     *     ...
     *   ]
     * }
     * </pre>
     *
     * @param flightId 航班主键 ID
     * @return 包含 flightId 和 cabins 分组数据的 Map
     */
    @Override
    public Map<String, Object> getSeatMap(Long flightId) {
        List<FlightSeat> seats = seatMapper.selectList(
                new LambdaQueryWrapper<FlightSeat>()
                        .eq(FlightSeat::getFlightId, flightId));

        // 如果没有座位数据，自动生成默认布局
        if (seats.isEmpty()) {
            generateSeats(flightId, 180);
            seats = seatMapper.selectList(
                    new LambdaQueryWrapper<FlightSeat>()
                            .eq(FlightSeat::getFlightId, flightId));
        }

        // 第一步：按舱位分组
        Map<String, List<FlightSeat>> byCabin = new LinkedHashMap<>();
        for (FlightSeat seat : seats) {
            byCabin.computeIfAbsent(seat.getCabinClass(), k -> new ArrayList<>()).add(seat);
        }

        // 第二步：每个舱位内按排号分组，构造成前端友好的格式
        List<Map<String, Object>> cabins = new ArrayList<>();
        for (Map.Entry<String, List<FlightSeat>> entry : byCabin.entrySet()) {
            // 按排号（seatRow）分组，使用 TreeMap 保证排号有序
            Map<Integer, List<FlightSeat>> byRow = new TreeMap<>();
            for (FlightSeat seat : entry.getValue()) {
                byRow.computeIfAbsent(seat.getSeatRow(), k -> new ArrayList<>()).add(seat);
            }

            // 构造成排列表格式
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Map.Entry<Integer, List<FlightSeat>> rowEntry : byRow.entrySet()) {
                rows.add(Map.of("row", rowEntry.getKey(), "seats", rowEntry.getValue()));
            }

            // 舱位类型转换为中文名称
            String cabinName = switch (entry.getKey()) {
                case "business" -> "商务舱";
                case "premium" -> "超级经济舱";
                default -> "经济舱";
            };
            cabins.add(Map.of("type", entry.getKey(), "name", cabinName, "rows", rows));
        }

        return Map.of("flightId", flightId, "cabins", cabins);
    }

    /**
     * 自动生成航班座位布局
     * <p>按标准客机三舱布局生成座位，并随机模拟部分座位已售和紧急出口排封锁：
     *
     * <p>布局详情：
     * <ul>
     *   <li>商务舱（business）：1-2排，A-D列（2-2布局），8座，价格为基准价2倍</li>
     *   <li>超级经济舱（premium）：3-6排，A-F列（3-3布局），24座，价格为基准价1.5倍</li>
     *   <li>经济舱（economy）：7-30排，A-F列（3-3布局），144座，基准价</li>
     * </ul>
     *
     * <p>靠窗/靠过道判断：
     * <ul>
     *   <li>2-2布局：A和D靠窗，B和C靠过道</li>
     *   <li>3-3布局：A和F靠窗，C和D靠过道</li>
     * </ul>
     *
     * <p>座位状态模拟：
     * <ul>
     *   <li>随机 15% 的座位标记为已售（sold），增加真实感</li>
     *   <li>第 18 排和第 26 排（紧急出口排）的 A、F 靠窗座位标记为封锁（blocked）</li>
     * </ul>
     * 使用 flightId 作为随机种子，保证同一航班每次生成的随机结果一致。
     *
     * @param flightId   航班主键 ID
     * @param totalSeats 总座位数（默认应为 180）
     */
    @Override
    public void generateSeats(Long flightId, Integer totalSeats) {
        List<FlightSeat> seats = new ArrayList<>();
        int basePrice = 1280; // 默认经济舱基准价格

        // 商务舱：1-2排，2-2布局（共8座）
        for (int row = 1; row <= 2; row++) {
            for (char col = 'A'; col <= 'D'; col++) {
                seats.add(buildSeat(flightId, row, String.valueOf(col), "business",
                        basePrice * 2, col == 'A' || col == 'D', col == 'B' || col == 'C'));
            }
        }

        // 超级经济舱：3-6排，3-3布局（共24座）
        for (int row = 3; row <= 6; row++) {
            for (char col = 'A'; col <= 'F'; col++) {
                seats.add(buildSeat(flightId, row, String.valueOf(col), "premium",
                        (int)(basePrice * 1.5), col == 'A' || col == 'F', col == 'C' || col == 'D'));
            }
        }

        // 经济舱：7-30排，3-3布局（共144座）
        for (int row = 7; row <= 30; row++) {
            for (char col = 'A'; col <= 'F'; col++) {
                seats.add(buildSeat(flightId, row, String.valueOf(col), "economy",
                        basePrice, col == 'A' || col == 'F', col == 'C' || col == 'D'));
            }
        }

        // 模拟已售和封锁座位：使用 flightId 作为种子保证可重复性
        Random rand = new Random(flightId);
        for (FlightSeat seat : seats) {
            int r = rand.nextInt(100);
            if (r < 15) {
                // 约 15% 的座位随机标记为已售
                seat.setStatus("sold");
            } else if ((seat.getSeatRow() == 18 || seat.getSeatRow() == 26) &&
                    (seat.getSeatCol().equals("A") || seat.getSeatCol().equals("F"))) {
                // 紧急出口排（第 18 排和第 26 排）的靠窗座位标记为封锁（安全考虑）
                seat.setStatus("blocked");
            }
        }

        // 批量插入：每批 50 条，避免单次插入数据量过大
        for (int i = 0; i < seats.size(); i += 50) {
            int end = Math.min(i + 50, seats.size());
            seatMapper.insert(seats.subList(i, end));
        }
    }

    /**
     * 构建单个座位实体
     *
     * @param flightId 航班 ID
     * @param row      排号
     * @param col      列号（A-F）
     * @param cabin    舱位等级
     * @param price    座位价格
     * @param window   是否靠窗
     * @param aisle    是否靠过道
     * @return 构建好的座位实体，初始状态为 available
     */
    private FlightSeat buildSeat(Long flightId, int row, String col, String cabin, int price, boolean window, boolean aisle) {
        FlightSeat seat = new FlightSeat();
        seat.setFlightId(flightId);
        seat.setSeatRow(row);
        seat.setSeatCol(col);
        seat.setCabinClass(cabin);
        seat.setPrice(price);
        seat.setStatus("available");           // 初始状态：可选
        seat.setIsWindow(window ? 1 : 0);       // 1=靠窗 0=不靠窗
        seat.setIsAisle(aisle ? 1 : 0);         // 1=靠过道 0=不靠过道
        seat.setVersion(0);                      // 乐观锁版本号初始为 0
        return seat;
    }
}
