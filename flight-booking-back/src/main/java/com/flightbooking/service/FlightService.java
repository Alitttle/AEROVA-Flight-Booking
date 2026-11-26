package com.flightbooking.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.flightbooking.dto.FlightSearchDTO;
import com.flightbooking.entity.Flight;

import java.util.List;

/**
 * 航班服务接口
 * <p>
 * 继承 MyBatis-Plus 的 IService，提供航班查询相关业务方法。
 * 支持多条件组合搜索（按城市、日期、航空公司、价格、直飞/中转、行李额等）和航班详情查询。
 */
public interface FlightService extends IService<Flight> {

    /**
     * 多条件搜索航班
     * <p>根据出发地、目的地、日期、航空公司、直飞状态、价格范围、时间段等条件搜索可用航班。
     * 自动过滤已取消和已完成的航班，普通用户只能看到起飞前 20 分钟以上的航班</p>
     *
     * @param dto 搜索条件封装对象，包含所有可选筛选参数
     * @return 符合条件的航班列表，按出发时间升序排列
     */
    List<Flight> searchFlights(FlightSearchDTO dto);

    /**
     * 查询航班详情
     *
     * @param id 航班主键 ID
     * @return 航班实体，包含价格、座位、天气等完整信息
     */
    Flight getFlightDetail(Long id);
}
