package com.flightbooking.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.flightbooking.dto.FlightSearchDTO;
import com.flightbooking.entity.Flight;
import com.flightbooking.mapper.FlightMapper;
import com.flightbooking.service.FlightService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 航班服务实现类
 * <p>
 * 实现航班的多条件动态搜索功能，支持按航班号、城市、日期、航空公司、
 * 直飞状态、价格范围、时间段等维度组合查询。
 * 自动过滤无效航班并为普通用户隐藏临近起飞的航班。
 */
@Service
public class FlightServiceImpl extends ServiceImpl<FlightMapper, Flight> implements FlightService {

    /**
     * 多条件动态组合搜索航班
     * <p>构建动态 LambdaQueryWrapper，只有非空筛选条件才会加入查询条件：
     * <ul>
     *   <li>航班号精确匹配</li>
     *   <li>出发地和目的地城市匹配</li>
     *   <li>日期范围过滤（当天 00:00:00 到 23:59:59）</li>
     *   <li>航空公司名称匹配</li>
     *   <li>直飞/中转筛选</li>
     *   <li>行李额度匹配</li>
     *   <li>价格区间过滤（最低价和最高价）</li>
     *   <li>时间段过滤（早间6-12点、下午12-18点、晚间18-24点）</li>
     *   <li>过滤已取消和已完成航班</li>
     *   <li>普通用户仅显示起飞前 20 分钟以上的航班</li>
     * </ul>
     *
     * @param dto 搜索条件封装对象
     * @return 符合条件的航班列表，按出发时间升序排列
     */
    @Override
    public List<Flight> searchFlights(FlightSearchDTO dto) {
        LambdaQueryWrapper<Flight> wrapper = new LambdaQueryWrapper<>();

        // 按航班号查询（精确匹配）
        if (StringUtils.hasText(dto.getFlightNo())) {
            wrapper.eq(Flight::getFlightNo, dto.getFlightNo());
        }

        // 按出发城市查询
        if (StringUtils.hasText(dto.getDeparture())) {
            wrapper.eq(Flight::getDeparture, dto.getDeparture());
        }
        // 按目的城市查询
        if (StringUtils.hasText(dto.getDestination())) {
            wrapper.eq(Flight::getDestination, dto.getDestination());
        }

        // 日期过滤：将指定日期转换为当天的起止时间范围
        if (StringUtils.hasText(dto.getDate())) {
            LocalDate date = LocalDate.parse(dto.getDate());
            wrapper.between(Flight::getDepartureTime,
                    date.atStartOfDay(),          // 当天 00:00:00
                    date.atTime(LocalTime.MAX));  // 当天 23:59:59.999999999
        }

        // 高级筛选条件

        // 航空公司过滤
        if (StringUtils.hasText(dto.getAirline())) {
            wrapper.eq(Flight::getAirlineName, dto.getAirline());
        }
        // 直飞/中转过滤（数据库存储 1=直飞, 0=中转）
        if (dto.getIsDirect() != null) {
            wrapper.eq(Flight::getIsDirect, dto.getIsDirect() ? 1 : 0);
        }
        // 行李额度过滤
        if (StringUtils.hasText(dto.getBaggage())) {
            wrapper.eq(Flight::getBaggageAllowance, dto.getBaggage());
        }
        // 最低价格过滤（价格 >= 指定值）
        if (dto.getPriceMin() != null) {
            wrapper.ge(Flight::getPrice, dto.getPriceMin());
        }
        // 最高价格过滤（价格 <= 指定值）
        if (dto.getPriceMax() != null) {
            wrapper.le(Flight::getPrice, dto.getPriceMax());
        }
        // 时间段过滤：根据 departure_time 字段的小时部分进行筛选
        if (StringUtils.hasText(dto.getTimeRange())) {
            int startHour, endHour;
            switch (dto.getTimeRange()) {
                case "morning":
                    startHour = 6; endHour = 12; break;   // 早间 6:00-11:59
                case "afternoon":
                    startHour = 12; endHour = 18; break;  // 下午 12:00-17:59
                case "night":
                    startHour = 18; endHour = 24; break;  // 晚间 18:00-23:59
                default:
                    startHour = 0; endHour = 24;
            }
            // 使用原生 SQL 函数 HOUR() 提取时间的小时部分进行范围过滤
            wrapper.apply("HOUR(departure_time) >= {0} AND HOUR(departure_time) < {1}", startHour, endHour);
        }

        // 只查有效航班：未逻辑删除的
        wrapper.eq(Flight::getDeleted, 0);
        // 普通用户看不到已取消和已完成的航班，且只能看到起飞前 20 分钟以上的
        if (!Boolean.TRUE.equals(dto.getAdmin())) {
            wrapper.ne(Flight::getStatus, "取消");
            wrapper.ne(Flight::getStatus, "已完成");
            wrapper.ge(Flight::getDepartureTime, LocalDateTime.now().plusMinutes(20));
        }
        // 按出发时间升序排列
        wrapper.orderByAsc(Flight::getDepartureTime);

        return this.list(wrapper);
    }

    /**
     * 查询航班详情（按主键 ID）
     *
     * @param id 航班主键 ID
     * @return 航班实体
     */
    @Override
    public Flight getFlightDetail(Long id) {
        return this.getById(id);
    }
}
