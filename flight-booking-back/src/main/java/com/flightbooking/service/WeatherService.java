package com.flightbooking.service;

import java.time.LocalDate;

/**
 * 天气服务接口
 * <p>
 * 通过 Open-Meteo 免费天气 API 获取城市天气信息。
 * 支持两级缓存：城市经纬度缓存和天气结果缓存，减少 API 调用次数。
 */
public interface WeatherService {

    /**
     * 根据城市名和日期获取天气
     * <p>处理流程：
     * <ol>
     *   <li>先查本地内存缓存，命中则直接返回</li>
     *   <li>缓存未命中则调用 Open-Meteo Geocoding API 获取城市经纬度</li>
     *   <li>使用经纬度和日期调用 Open-Meteo Forecast API 获取天气数据</li>
     *   <li>将天气码转换为中文天气描述（如"晴 28°C"）</li>
     *   <li>结果写入缓存供后续查询</li>
     * </ol>
     *
     * @param city 城市名（如 "北京"）
     * @param date 航班出发日期
     * @return 天气字符串（如 "晴 28°C"），获取失败返回 "暂无数据"
     */
    String getWeather(String city, LocalDate date);

    /**
     * 强制刷新天气
     * <p>清除指定城市和日期的缓存后重新获取天气数据</p>
     *
     * @param city 城市名
     * @param date 查询日期
     * @return 天气字符串，获取失败返回 "暂无数据"
     */
    String refreshWeather(String city, LocalDate date);
}
