package com.flightbooking.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flightbooking.service.WeatherService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 天气服务实现类
 * <p>
 * 通过调用 Open-Meteo 免费天气 API 获取城市天气信息。
 * 采用两级缓存策略减少外部 API 调用频率：
 * <ul>
 *   <li>第一级：城市经纬度缓存（coordCache）—— 城市经纬度很少变化，缓存可大幅减少地理编码请求</li>
 *   <li>第二级：天气结果缓存（weatherCache）—— 同一城市+日期的天气结果缓存，避免重复请求</li>
 * </ul>
 *
 * <p>API 调用流程：
 * <ol>
 *   <li>调用 Geocoding API（geocoding-api.open-meteo.com）将城市名转换为经纬度</li>
 *   <li>调用 Forecast API（api.open-meteo.com）根据经纬度和日期获取天气数据</li>
 *   <li>将天气码（weathercode）映射为中文描述（如 0→"晴"）</li>
 * </ol>
 *
 * <p>使用 Java 11 内置的 HttpClient 发送 HTTP 请求，无需额外依赖</p>
 */
@Slf4j
@Service
public class WeatherServiceImpl implements WeatherService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** 城市经纬度缓存，Key 为城市名，Value 为 [latitude, longitude] */
    private final Map<String, double[]> coordCache = new ConcurrentHashMap<>();

    /** 天气结果缓存，Key 为 "城市:日期"，Value 为天气描述字符串 */
    private final Map<String, String> weatherCache = new ConcurrentHashMap<>();

    /**
     * Open-Meteo 天气码（weathercode）到中文天气描述映射表
     * 参考 WMO 天气码标准：https://open-meteo.com/en/docs
     * 0=晴天, 1-2=多云, 3=阴天, 45-48=雾, 51-57=小雨/冻雨, 61-67=大雨/冻雨,
     * 71-77=雪, 80-86=阵雨/阵雪, 95-99=雷阵雨
     */
    private static final Map<Integer, String> WEATHER_MAP = Map.ofEntries(
            Map.entry(0, "晴"), Map.entry(1, "晴"), Map.entry(2, "多云"),
            Map.entry(3, "阴"), Map.entry(45, "雾"), Map.entry(48, "雾"),
            Map.entry(51, "小雨"), Map.entry(53, "小雨"), Map.entry(55, "小雨"),
            Map.entry(56, "冻雨"), Map.entry(57, "冻雨"),
            Map.entry(61, "大雨"), Map.entry(63, "大雨"), Map.entry(65, "大雨"),
            Map.entry(66, "冻雨"), Map.entry(67, "冻雨"),
            Map.entry(71, "小雪"), Map.entry(73, "雪"), Map.entry(75, "大雪"),
            Map.entry(77, "雪"),
            Map.entry(80, "阵雨"), Map.entry(81, "阵雨"), Map.entry(82, "阵雨"),
            Map.entry(85, "阵雪"), Map.entry(86, "阵雪"),
            Map.entry(95, "雷阵雨"), Map.entry(96, "雷阵雨"), Map.entry(99, "雷阵雨")
    );

    /**
     * 获取天气（带缓存）
     * <p>优先从内存缓存中读取，缓存命中且有有效数据则直接返回；
     * 缓存未命中则调用远程 API 获取并写入缓存</p>
     *
     * @param city 城市名
     * @param date 查询日期
     * @return 天气描述字符串（如"晴 28°C"），失败返回"暂无数据"
     */
    @Override
    public String getWeather(String city, LocalDate date) {
        // 组装缓存 Key："城市:日期"
        String cacheKey = city + ":" + date.toString();
        String cached = weatherCache.get(cacheKey);
        // 如果有缓存且不是失败标记"暂无数据"，直接返回
        if (cached != null && !"暂无数据".equals(cached)) {
            return cached;
        }
        // 缓存未命中，调用远程 API
        String weather = fetchWeather(city, date);
        weatherCache.put(cacheKey, weather);
        return weather;
    }

    /**
     * 强制刷新天气（清除缓存后重新获取）
     * <p>适用于管理员编辑航班时检测到城市或日期变化后的天气更新</p>
     *
     * @param city 城市名
     * @param date 查询日期
     * @return 重新获取的天气描述字符串
     */
    @Override
    public String refreshWeather(String city, LocalDate date) {
        String cacheKey = city + ":" + date.toString();
        weatherCache.remove(cacheKey);  // 清除旧缓存
        String weather = fetchWeather(city, date);
        weatherCache.put(cacheKey, weather);
        return weather;
    }

    /**
     * 实际远程获取天气数据
     * <p>两步 API 调用：
     * <ol>
     *   <li>调用 Geocoding API 获取城市经纬度（带缓存）</li>
     *   <li>调用 Forecast API 获取指定日期的天气码和最高温度</li>
     *   <li>将天气码映射为中文描述，拼接温度信息</li>
     * </ol>
     *
     * @param city 城市名
     * @param date 查询日期
     * @return 天气描述字符串（如"晴 28°C"）
     */
    @SuppressWarnings("unchecked")
    private String fetchWeather(String city, LocalDate date) {
        try {
            // 步骤1：城市名 → 经纬度（优先使用缓存）
            double[] coords = getCoordinates(city);
            if (coords == null) {
                log.warn("无法获取城市经纬度: {}", city);
                return "暂无数据";
            }

            // 步骤2：经纬度 + 日期 → 天气数据
            // Open-Meteo Forecast API：传入经纬度和日期，获取每日最高温度和天气码
            String url = String.format(
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                            "&daily=temperature_2m_max,weathercode" +
                            "&start_date=%s&end_date=%s&timezone=Asia/Shanghai",
                    coords[0], coords[1], date.toString(), date.toString());

            log.info("请求天气: {}", url);
            String json = httpGet(url);

            // 解析 JSON 响应
            Map<String, Object> result = objectMapper.readValue(json, Map.class);
            Map<String, Object> daily = (Map<String, Object>) result.get("daily");
            if (daily == null) return "暂无数据";

            List<Integer> codes = (List<Integer>) daily.get("weathercode");
            List<Double> temps = (List<Double>) daily.get("temperature_2m_max");
            if (codes == null || codes.isEmpty() || temps == null || temps.isEmpty()) {
                return "暂无数据";
            }

            // 步骤3：天气码 → 中文天气描述
            int code = codes.get(0);                        // 取第一个（指定日期）的天气码
            double temp = temps.get(0);                     // 取第一个最高温度
            String weatherText = WEATHER_MAP.getOrDefault(code, "未知");  // 天气码映射为中文
            String weather = weatherText + " " + (int) temp + "°C";     // 拼接："晴天 28°C"
            log.info("天气结果: {} {} → {}", city, date, weather);
            return weather;

        } catch (Exception e) {
            log.error("获取天气失败: city={}, date={}", city, date, e);
            return "暂无数据";
        }
    }

    /**
     * 获取城市经纬度（带缓存）
     * <p>调用 Open-Meteo Geocoding API 将城市名转换为经纬度坐标，
     * 结果缓存到 coordCache 中供后续查询复用</p>
     *
     * @param city 城市名（中文）
     * @return double[]{latitude, longitude}，失败返回 null
     */
    @SuppressWarnings("unchecked")
    private double[] getCoordinates(String city) {
        // 先查缓存
        double[] cached = coordCache.get(city);
        if (cached != null) return cached;

        try {
            // URL 编码城市名（中文需要编码为 UTF-8）
            String encodedName = URLEncoder.encode(city, StandardCharsets.UTF_8);
            String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                    + encodedName + "&count=1&language=zh";   // count=1 只取第一个结果

            log.info("地理编码请求: {}", url);
            String json = httpGet(url);

            Map<String, Object> result = objectMapper.readValue(json, Map.class);
            List<Map<String, Object>> results = (List<Map<String, Object>>) result.get("results");
            if (results == null || results.isEmpty()) {
                log.warn("未找到城市: {}, 返回: {}", city, json);
                return null;
            }

            // 提取经度和纬度
            double lat = ((Number) results.get(0).get("latitude")).doubleValue();
            double lon = ((Number) results.get(0).get("longitude")).doubleValue();
            double[] coords = new double[]{lat, lon};

            // 写入缓存，后续相同城市查询直接返回
            coordCache.put(city, coords);
            log.info("城市 {} → 经纬度: {}, {}", city, lat, lon);
            return coords;

        } catch (Exception e) {
            log.error("地理编码失败: city={}", city, e);
            return null;
        }
    }

    /**
     * 使用 Java 11+ HttpClient 发送 GET 请求
     * <p>设置 User-Agent 头以提高 API 兼容性，超时时间为 10 秒</p>
     *
     * @param url 请求地址
     * @return 响应体字符串
     * @throws Exception 网络异常或超时
     */
    private String httpGet(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "FlightBookingApp/1.0")  // 标识请求来源
                .timeout(Duration.ofSeconds(10))                 // 10秒超时
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }
}
