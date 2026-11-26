package com.flightbooking.controller;

import com.flightbooking.common.R;
import com.flightbooking.dto.FlightSearchDTO;
import com.flightbooking.entity.Flight;
import com.flightbooking.service.FlightService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 航班控制器 - 处理航班查询和详情的 HTTP 请求
 * <p>
 * 提供航班搜索（支持多条件筛选）和航班详情查看的 RESTful API，
 * 是用户浏览和选择航班的前端入口。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FlightController {

    private final FlightService flightService;

    /**
     * 航班搜索接口
     * <p>请求路径: POST /api/flights/query</p>
     * <p>功能: 根据出发地、目的地、日期、航空公司、价格范围等条件搜索航班列表</p>
     *
     * @param dto 航班搜索条件封装对象，支持多维度筛选
     * @return 包含航班列表和总数的统一响应
     */
    @PostMapping("/flights/query")
    public R<Map<String, Object>> queryFlights(@RequestBody FlightSearchDTO dto) {
        List<Flight> flights = flightService.searchFlights(dto);
        return R.ok(Map.of("flights", flights, "total", flights.size()));
    }

    /**
     * 航班详情接口
     * <p>请求路径: GET /api/flight/{id}</p>
     * <p>功能: 根据航班 ID 查询单个航班的完整详情，包括价格、座位、天气等</p>
     *
     * @param id 航班主键 ID
     * @return 包含航班详情实体的统一响应
     */
    @GetMapping("/flight/{id}")
    public R<Flight> getFlightDetail(@PathVariable Long id) {
        return R.ok(flightService.getFlightDetail(id));
    }
}
