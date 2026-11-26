package com.flightbooking.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flightbooking.entity.Flight;
import com.flightbooking.mapper.FlightMapper;
import com.flightbooking.service.AiService;
import com.flightbooking.service.WeatherService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 助手服务实现类
 * <p>
 * 基于 DeepSeek 大模型实现智能航班查询助手，核心功能包括：
 * <ul>
 *   <li><b>意图识别</b>：判断用户输入是航班查询、天气查询还是闲聊</li>
 *   <li><b>AI 解析</b>：调用 DeepSeek API 从自然语言中提取出发地、目的地、日期、偏好</li>
 *   <li><b>本地降级</b>：当 AI 调用失败时，使用正则表达式和城市词典进行本地意图解析</li>
 *   <li><b>航班推荐</b>：根据解析结果查询航班并按偏好排序（价格低、直飞优先）</li>
 *   <li><b>天气查询</b>：识别天气查询意图并调用 WeatherService 获取天气</li>
 *   <li><b>多轮对话</b>：通过 Redis 缓存维护用户上下文，支持上下文补全缺失信息</li>
 *   <li><b>自然回复</b>：生成友好的中文回复文案</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiServiceImpl implements AiService {

    private final FlightMapper flightMapper;
    private final WeatherService weatherService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** DeepSeek API Key，优先读配置文件 deepseek.api-key，其次读环境变量 DEEPSEEK_API_KEY */
    @Value("${deepseek.api-key:${DEEPSEEK_API_KEY:}}")
    private String apiKey;

    /** DeepSeek Chat API 地址 */
    private static final String DEEPSEEK_URL = "https://api.deepseek.com/v1/chat/completions";

    /**
     * AI 对话入口 - 智能识别意图并返回对应结果
     * <p>
     * 处理流程（按优先级）：
     * <ol>
     *   <li>闲聊检测：识别问候、感谢、告别、功能询问等意图，直接返回预设回复</li>
     *   <li>天气查询检测：识别天气相关关键词，调用天气服务获取结果</li>
     *   <li>航班查询处理：调用 AI 解析意图 → 查询航班 → 排序推荐 → 生成回复</li>
     * </ol>
     *
     * <p>上下文管理：每次查询后保存出发地、目的地、日期到 Redis（2小时过期），
     * 下次查询时可以自动补全缺失的信息，实现多轮对话效果</p>
     *
     * @param userId      用户标识
     * @param userMessage 用户自然语言消息
     * @return 包含 reply（AI 回复）、flights（航班列表）、parsed（解析参数）的 Map
     */
    @Override
    public Map<String, Object> chat(String userId, String userMessage) {
        // 加载 Redis 中的用户上下文（之前的查询参数）
        Map<String, String> context = loadContext(userId);

        // 判断是否是闲聊问题（问候、感谢、功能询问等）
        if (isChatting(userMessage)) {
            return Map.of("reply", getChatResponse(userMessage), "flights", new ArrayList<>(), "parsed", new HashMap<>());
        }

        // 判断是否是天气查询
        if (isWeatherQuery(userMessage, context)) {
            return getWeatherResponse(userMessage, context, userId);
        }

        // ========== 航班查询处理 ==========

        // 第1步：调用 DeepSeek AI 解析用户意图，提取出行参数
        Map<String, String> parsed = parseWithAI(userMessage, context);

        // 第2步：从解析结果中提取出行参数
        String departure = parsed.getOrDefault("departure", "");
        String destination = parsed.getOrDefault("destination", "");
        String date = parsed.getOrDefault("date", "");
        String preference = parsed.getOrDefault("preference", "");

        // 第3步：从 Redis 上下文中补充缺失信息（多轮对话支持）
        if (departure.isEmpty()) departure = context.getOrDefault("departure", "");
        if (destination.isEmpty()) destination = context.getOrDefault("destination", "");
        if (date.isEmpty()) date = context.getOrDefault("date", "");

        // 第4步：如果 AI 和上下文都没有日期，使用本地规则补充
        if (date.isEmpty()) {
            date = localParseDate(userMessage);
        }

        // 第5步：构建查询条件
        List<Flight> flights = new ArrayList<>();
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Flight> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(Flight::getDeleted, 0);  // 排除已逻辑删除的航班

        // 只查询未起飞的航班（出发时间 >= 当前时间）
        wrapper.ge(Flight::getDepartureTime, LocalDateTime.now());

        // 根据解析出的城市进行筛选：优先精确匹配出发地和目的地都有的情况
        if (!departure.isEmpty() && !destination.isEmpty()) {
            wrapper.eq(Flight::getDeparture, departure)
                   .eq(Flight::getDestination, destination);
        } else if (!departure.isEmpty()) {
            wrapper.eq(Flight::getDeparture, departure);
        } else if (!destination.isEmpty()) {
            wrapper.eq(Flight::getDestination, destination);
        } else {
            // 没有提取到任何城市，返回友好提示
            return Map.of("reply", "请告诉我您想查询哪个城市的航班？比如：北京飞上海", "flights", new ArrayList<>(), "parsed", parsed);
        }

        // 第6步：日期过滤（支持具体日期和整月范围）
        if (!date.isEmpty()) {
            try {
                if (date.length() == 7) {
                    // 仅月份格式（如"2026-07"）：查询整月航班
                    String start = date + "-01 00:00:00";
                    int m = Integer.parseInt(date.substring(5));
                    int lastDay = java.time.YearMonth.of(2026, m).lengthOfMonth();
                    String end = date + "-" + String.format("%02d", lastDay) + " 23:59:59";
                    wrapper.between(Flight::getDepartureTime,
                            java.time.LocalDateTime.parse(start, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                            java.time.LocalDateTime.parse(end, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                } else {
                    // 具体日期格式（如"2026-07-15"）：查询当天航班
                    java.time.LocalDate d = java.time.LocalDate.parse(date);
                    wrapper.between(Flight::getDepartureTime,
                            d.atStartOfDay(), d.atTime(java.time.LocalTime.MAX));
                }
            } catch (Exception ignored) {}
        }

        wrapper.orderByAsc(Flight::getDepartureTime);
        flights = flightMapper.selectList(wrapper);

        // 第7步：按用户偏好排序
        if ("价格低".equals(preference) || "便宜".equals(preference)) {
            // 按价格从低到高排序
            flights.sort(Comparator.comparingInt(Flight::getPrice));
        } else if ("直飞".equals(preference)) {
            // 过滤只保留直飞航班（isDirect=1）
            flights = flights.stream().filter(f -> f.getIsDirect() == 1).collect(Collectors.toList());
        }

        // 第8步：取前 3 个推荐航班
        List<Flight> top3 = flights.stream().limit(3).collect(Collectors.toList());

        // 第9步：生成自然语言回复
        StringBuilder reply = new StringBuilder();
        String route = departure.isEmpty() && destination.isEmpty() ? "全部"
                : departure.isEmpty() ? "→" + destination
                : destination.isEmpty() ? departure + "出发"
                : departure + "→" + destination;
        if (top3.isEmpty()) {
            reply.append("抱歉，未找到 ").append(route).append(" 的航班，请换个条件试试~");
        } else {
            reply.append("为您找到 ").append(top3.size()).append(" 个符合条件的航班：\n\n");
            for (int i = 0; i < top3.size(); i++) {
                Flight f = top3.get(i);
                reply.append(i + 1).append(". ").append(f.getFlightNo()).append(" ")
                        .append(f.getAirlineName()).append("\n")
                        .append("   ").append(f.getDepartureTime()).append(" → ").append(f.getArrivalTime()).append("\n")
                        .append("   ¥").append(f.getPrice()).append(" | ")
                        .append(f.getSeatsAvailable()).append("座 | ")
                        .append(f.getIsDirect() == 1 ? "直飞" : "中转").append("\n\n");
            }
        }

        // 第10步：保存上下文（供下一轮对话使用）
        saveContext(userId, departure, destination, date);

        return Map.of("reply", reply.toString(), "flights", top3,
                "parsed", parsed);
    }

    /**
     * 调用 DeepSeek AI 解析用户意图
     * <p>通过精心设计的 system prompt，让大模型以 JSON 格式返回提取的参数。
     * 支持从上下文中补充缺失信息（多轮对话）</p>
     *
     * <p>降级策略：当 DeepSeek API 调用失败时（如网络问题、API Key 失效），
     * 自动降级到本地正则表达式解析（localParse），保证服务可用性</p>
     *
     * <p>System Prompt 设计要点：
     * <ul>
     *   <li>明确角色定位：航班查询助手</li>
     *   <li>规定输出格式：纯 JSON，减少解析难度</li>
     *   <li>低 temperature（0.1）：提高输出一致性</li>
     *   <li>max_tokens=200：控制响应长度，降低成本</li>
     * </ul>
     *
     * @param userMessage 用户原始消息
     * @param context     历史上下文（上一轮的出发地、目的地、日期）
     * @return 解析参数 Map（departure, destination, date, preference）
     */
    private Map<String, String> parseWithAI(String userMessage, Map<String, String> context) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            // 构建上下文提示：将历史查询参数注入 system prompt
            String contextInfo = "";
            if (context != null && !context.isEmpty()) {
                contextInfo = "\n\n上下文信息（用户之前查询过的）：出发城市=" + context.getOrDefault("departure", "") +
                        ", 目的城市=" + context.getOrDefault("destination", "") +
                        ", 日期=" + context.getOrDefault("date", "") +
                        "。如果用户的问题缺少这些信息，可以从上下文中补充。";
            }

            // System Prompt：角色设定 + 输出格式要求 + 上下文信息
            String systemPrompt = "你是一个航班查询助手。请从用户消息中提取出发城市、目的城市、日期、偏好，以JSON格式返回。只返回JSON，不要其他内容。格式：{\"departure\":\"\",\"destination\":\"\",\"date\":\"\",\"preference\":\"\"}。如果没有提取到，字段留空。偏好可选值：价格低、时间早、直飞。" + contextInfo;

            // 构建请求体
            Map<String, Object> body = Map.of(
                    "model", "deepseek-chat",
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userMessage)
                    ),
                    "max_tokens", 200,
                    "temperature", 0.1   // 低温度提高输出确定性
            );

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            ResponseEntity<Map> response = restTemplate.postForEntity(DEEPSEEK_URL, request, Map.class);

            if (response.getBody() != null) {
                List<Map> choices = (List<Map>) response.getBody().get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map message = (Map) choices.get(0).get("message");
                    String content = (String) message.get("content");
                    // 清理可能的 markdown 代码块包裹（DeepSeek 有时会包裹在 ```json 中）
                    content = content.replace("```json", "").replace("```", "").trim();
                    return objectMapper.readValue(content, Map.class);
                }
            }
        } catch (Exception e) {
            log.error("AI 解析失败，使用本地规则", e);
        }
        // 降级：AI 调用失败时使用本地规则匹配
        return localParse(userMessage, context);
    }

    /**
     * 本地日期解析 - 从消息中提取日期（不依赖 AI）
     * <p>支持多种中文日期表达：
     * <ul>
     *   <li>相对日期：今天、明天、后天 → 转换为具体日期</li>
     *   <li>中文月份：一月~十二月 → 1~12月</li>
     *   <li>具体日期：X月X号/X日、X号/X日（默认当月）</li>
     *   <li>单独月份：X月份/X月 → 查询整月</li>
     * </ul>
     *
     * @param msg 用户输入消息
     * @return 日期字符串（yyyy-MM-dd 或 yyyy-MM），未匹配到则返回空字符串
     */
    private String localParseDate(String msg) {
        // 相对日期处理
        if (msg.contains("今天")) return LocalDate.now().toString();
        if (msg.contains("明天")) return LocalDate.now().plusDays(1).toString();
        if (msg.contains("后天")) return LocalDate.now().plusDays(2).toString();

        // 中文数字月份 → 阿拉伯数字统一处理
        String msg2 = msg.replace("一月","1月").replace("二月","2月").replace("三月","3月")
                .replace("四月","4月").replace("五月","5月").replace("六月","6月")
                .replace("七月","7月").replace("八月","8月").replace("九月","9月")
                .replace("十月","10月").replace("十一月","11月").replace("十二月","12月");

        // 匹配 X月X号/X日 → "2026-MM-DD"
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})月(\\d{1,2})[号日]?").matcher(msg2);
        if (m.find()) {
            String month = String.format("%02d", Integer.parseInt(m.group(1)));
            String day = String.format("%02d", Integer.parseInt(m.group(2)));
            return "2026-" + month + "-" + day;
        }

        // 匹配单独的日期：X号/X日（默认当前月份）→ "2026-MM-DD"
        m = java.util.regex.Pattern.compile("(\\d{1,2})[号日]").matcher(msg2);
        if (m.find()) {
            String day = String.format("%02d", Integer.parseInt(m.group(1)));
            String month = String.format("%02d", LocalDate.now().getMonthValue());
            return "2026-" + month + "-" + day;
        }

        // 只匹配月份：X月份/X月 → "2026-MM"（整月查询）
        m = java.util.regex.Pattern.compile("(\\d{1,2})月[份]?").matcher(msg2);
        if (m.find()) {
            String month = String.format("%02d", Integer.parseInt(m.group(1)));
            return "2026-" + month;
        }

        return "";
    }

    /**
     * 本地意图解析 - 使用正则和城市词典从消息中提取出行参数
     * <p>这是 AI 解析的降级方案，当 DeepSeek API 不可用时使用。
     * 支持 42 个主要中国城市的识别</p>
     *
     * <p>城市方向判断策略（当只有一个城市时）：
     * <ul>
     *   <li>"X出发"/"从X"/"X起飞" → 标记为出发地</li>
     *   <li>"飞X"/"去X"/"到X"/"飞往X" → 标记为目的地</li>
     *   <li>"X飞"/"X到"/"X去" → 标记为出发地</li>
     *   <li>无法判断时默认作为出发地</li>
     * </ul>
     *
     * <p>偏好识别：便宜/低价/经济 → 价格低，直飞/直达 → 直飞，早/上午 → 时间早</p>
     *
     * @param msg     用户输入消息
     * @param context 历史上下文
     * @return 解析参数 Map
     */
    private Map<String, String> localParse(String msg, Map<String, String> context) {
        Map<String, String> result = new HashMap<>();
        // 42 个主要中国城市词典
        String[] cities = {"北京","上海","广州","深圳","成都","杭州","武汉","西安","南京","重庆","厦门","长沙","青岛","大连",
                          "佛山","东莞","苏州","无锡","宁波","温州","福州","济南","郑州","合肥","昆明","贵阳","南宁","海口",
                          "天津","沈阳","哈尔滨","长春","石家庄","太原","兰州","西宁","银川","呼和浩特","拉萨","乌鲁木齐"};

        // 提取日期（复用 localParseDate 的逻辑）
        if (msg.contains("今天")) result.put("date", LocalDate.now().toString());
        else if (msg.contains("明天")) result.put("date", LocalDate.now().plusDays(1).toString());
        else if (msg.contains("后天")) result.put("date", LocalDate.now().plusDays(2).toString());
        else {
            // 中文数字月份统一转换
            String msg2 = msg.replace("一月","1月").replace("二月","2月").replace("三月","3月")
                    .replace("四月","4月").replace("五月","5月").replace("六月","6月")
                    .replace("七月","7月").replace("八月","8月").replace("九月","9月")
                    .replace("十月","10月").replace("十一月","11月").replace("十二月","12月");
            // 匹配 X月X号/X日
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})月(\\d{1,2})[号日]?").matcher(msg2);
            if (m.find()) {
                String month = String.format("%02d", Integer.parseInt(m.group(1)));
                String day = String.format("%02d", Integer.parseInt(m.group(2)));
                result.put("date", "2026-" + month + "-" + day);
            } else {
                // 匹配单独的日期：X号/X日（默认当前月份）
                m = java.util.regex.Pattern.compile("(\\d{1,2})[号日]").matcher(msg2);
                if (m.find()) {
                    String day = String.format("%02d", Integer.parseInt(m.group(1)));
                    String month = String.format("%02d", LocalDate.now().getMonthValue());
                    result.put("date", "2026-" + month + "-" + day);
                } else {
                    // 只匹配月份：X月份、六月
                    m = java.util.regex.Pattern.compile("(\\d{1,2})月[份]?").matcher(msg2);
                    if (m.find()) {
                        String month = String.format("%02d", Integer.parseInt(m.group(1)));
                        result.put("date", "2026-" + month);
                    }
                }
            }
        }

        // 提取城市：在消息中匹配所有出现的城市名
        List<String> foundCities = new ArrayList<>();
        for (String city : cities) {
            if (msg.contains(city)) foundCities.add(city);
        }

        // 根据城市数量和位置判断出发地和目的地
        if (foundCities.size() >= 2) {
            // 两个或以上城市：按出现顺序确定出发地和目的地
            int pos1 = msg.indexOf(foundCities.get(0));
            int pos2 = msg.indexOf(foundCities.get(1));
            if (pos1 < pos2) {
                result.put("departure", foundCities.get(0));
                result.put("destination", foundCities.get(1));
            } else {
                result.put("departure", foundCities.get(1));
                result.put("destination", foundCities.get(0));
            }
        } else if (foundCities.size() == 1) {
            // 只有一个城市：通过方向词判断是出发地还是目的地
            String city = foundCities.get(0);
            if (msg.contains(city + "出发") || msg.contains("从" + city) || msg.contains(city + "起飞")) {
                result.put("departure", city);
            } else if (msg.contains("飞" + city) || msg.contains("去" + city) || msg.contains("到" + city) || msg.contains("飞往" + city)) {
                result.put("destination", city);
            } else if (msg.contains(city + "飞") || msg.contains(city + "到") || msg.contains(city + "去")) {
                result.put("departure", city);
            } else {
                // 无法判断方向，默认作为出发地
                result.put("departure", city);
            }
        } else if (context != null) {
            // 没有找到城市：从上下文获取
            if (!context.getOrDefault("departure", "").isEmpty()) {
                result.put("departure", context.get("departure"));
            }
            if (!context.getOrDefault("destination", "").isEmpty()) {
                result.put("destination", context.get("destination"));
            }
        }

        // 提取偏好
        if (msg.contains("便宜") || msg.contains("低价") || msg.contains("经济")) result.put("preference", "价格低");
        else if (msg.contains("直飞") || msg.contains("直达")) result.put("preference", "直飞");
        else if (msg.contains("早") || msg.contains("上午")) result.put("preference", "时间早");

        return result;
    }

    /**
     * 闲聊意图检测
     * <p>识别问候、感谢、告别、功能询问等非航班查询的消息，
     * 这些消息不需要调用 AI 或查询数据库，直接返回预设回复</p>
     *
     * @param msg 用户消息
     * @return true 表示是闲聊消息
     */
    private boolean isChatting(String msg) {
        return msg.contains("你是谁") || msg.contains("你叫什么") || msg.contains("介绍") ||
               msg.contains("hello") || msg.contains("hi") || msg.contains("Hello") || msg.contains("Hi") ||
               msg.contains("你好") || msg.contains("您好") ||
               msg.contains("谢谢") || msg.contains("感谢") || msg.contains("谢谢了") ||
               msg.contains("再见") || msg.contains("bye") || msg.contains("goodbye") || msg.contains("Bye") || msg.contains("Goodbye") ||
               msg.contains("在吗") || msg.contains("干嘛") || msg.contains("做什么") || msg.contains("能干嘛") ||
               msg.contains("功能") || msg.contains("能力") || msg.contains("帮助") || msg.contains("怎么用");
    }

    /**
     * 闲聊回复生成
     * <p>根据不同的闲聊意图返回对应的预设回复文案</p>
     *
     * @param msg 用户消息
     * @return 对应场景的友好回复文本
     */
    private String getChatResponse(String msg) {
        if (msg.contains("你是谁") || msg.contains("你叫什么") || msg.contains("介绍")) {
            return "您好！我是AI购票助手，专门帮您查询航班信息和天气。\n\n您可以这样问我：\n- \"北京飞上海\"\n- \"7月1号广州飞成都\"\n- \"便宜的直飞航班\"\n- \"北京今天天气怎么样\"\n\n请问您想查询什么？";
        } else if (msg.contains("hello") || msg.contains("hi") || msg.contains("Hello") || msg.contains("Hi") || msg.contains("你好") || msg.contains("您好")) {
            return "您好！我是AI购票助手，可以帮您查询航班和天气。请问您想查询什么？";
        } else if (msg.contains("谢谢") || msg.contains("感谢") || msg.contains("谢谢了")) {
            return "不客气！如果您还有其他需求，随时告诉我~";
        } else if (msg.contains("再见") || msg.contains("bye") || msg.contains("goodbye") || msg.contains("Bye") || msg.contains("Goodbye")) {
            return "再见！祝您旅途愉快~";
        } else if (msg.contains("在吗") || msg.contains("干嘛") || msg.contains("做什么") || msg.contains("能干嘛")) {
            return "我在呢！我是AI购票助手，可以帮您查询航班和天气。请问您想查询什么？";
        } else if (msg.contains("功能") || msg.contains("能力") || msg.contains("帮助") || msg.contains("怎么用")) {
            return "我可以帮您：\n\n1. 查询航班：告诉我出发城市和目的城市，比如：北京飞上海\n2. 查询天气：告诉我城市和日期，比如：北京今天天气怎么样\n3. 设置偏好：比如便宜、直飞、早班机\n\n请问您想查询什么？";
        }
        return "您好！我是AI购票助手，可以帮您查询航班和天气。请问您想查询什么？";
    }

    /**
     * 天气查询意图检测
     * <p>判断用户是否在询问天气。优先判断航班查询意图（避免误判），
     * 然后根据天气关键词和上下文状态综合判断</p>
     *
     * <p>判断逻辑：
     * <ul>
     *   <li>如果消息包含航班相关词汇（"飞"/"航班"/"机票"等），优先判断为航班查询</li>
     *   <li>如果上下文中记录了 weatherCity，且消息是简短的时间询问（"明天呢"/"后天呢"），视为天气查询</li>
     *   <li>否则检测天气关键词（"天气"/"气温"/"温度"/"下雨"等）</li>
     * </ul>
     *
     * @param msg     用户消息
     * @param context 上下文（可能包含之前查询的天气城市）
     * @return true 表示是天气查询
     */
    private boolean isWeatherQuery(String msg, Map<String, String> context) {
        // 如果消息包含航班相关词汇，优先判断为航班查询（避免"飞"和天气关键词同时出现时误判）
        if (msg.contains("飞") || msg.contains("航班") || msg.contains("机票") ||
            msg.contains("订") || msg.contains("购票") || msg.contains("机票") ||
            msg.contains("到") && msg.length() > 4) {
            return false;
        }

        // 如果上下文有天气城市，且消息是简短的时间询问或城市+呢，也当作天气查询
        if (context != null && !context.getOrDefault("weatherCity", "").isEmpty()) {
            if (msg.contains("明天") || msg.contains("后天") || msg.contains("大后天") ||
                msg.contains("今天") || msg.contains("天气") || msg.contains("温度") ||
                msg.contains("气温") || msg.contains("预报") || msg.contains("呢")) {
                return true;
            }
        }
        return msg.contains("天气") || msg.contains("气温") || msg.contains("温度") ||
               msg.contains("下雨") || msg.contains("晴天") || msg.contains("阴天") ||
               msg.contains("预报") || msg.contains("雾霾") || msg.contains("刮风");
    }

    /**
     * 处理天气查询请求
     * <p>从消息中提取城市和日期，调用 WeatherService 获取天气并生成回复。
     * 支持多轮对话：如果用户在天气查询后追问"明天呢"或"北京呢"，
     * 会从上下文中补全城市信息</p>
     *
     * @param msg     用户消息
     * @param context 历史上下文
     * @param userId  用户标识
     * @return 包含天气回复的 Map
     */
    private Map<String, Object> getWeatherResponse(String msg, Map<String, String> context, String userId) {
        // 与 localParse 相同的城市词典
        String[] cities = {"北京","上海","广州","深圳","成都","杭州","武汉","西安","南京","重庆","厦门","长沙","青岛","大连",
                          "佛山","东莞","苏州","无锡","宁波","温州","福州","济南","郑州","合肥","昆明","贵阳","南宁","海口",
                          "天津","沈阳","哈尔滨","长春","石家庄","太原","兰州","西宁","银川","呼和浩特","拉萨","乌鲁木齐"};

        // 在消息中匹配城市名
        String foundCity = "";
        for (String city : cities) {
            if (msg.contains(city)) {
                foundCity = city;
                break;
            }
        }

        // 处理"城市呢"格式（如"北京呢"→ 提取"北京"）
        if (foundCity.isEmpty()) {
            for (String city : cities) {
                if (msg.contains(city + "呢")) {
                    foundCity = city;
                    break;
                }
            }
        }

        // 没有在消息中找到城市，从上下文获取
        if (foundCity.isEmpty() && context != null) {
            foundCity = context.getOrDefault("weatherCity", "");
            // 如果天气城市也没有，尝试用出发城市
            if (foundCity.isEmpty()) {
                foundCity = context.getOrDefault("departure", "");
            }
        }

        // 解析日期
        LocalDate date = LocalDate.now();
        if (msg.contains("明天")) {
            date = date.plusDays(1);
        } else if (msg.contains("后天")) {
            date = date.plusDays(2);
        } else if (msg.contains("大后天")) {
            date = date.plusDays(3);
        } else {
            // 尝试匹配具体日期 X月X号/X日
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})月(\\d{1,2})[号日]?").matcher(msg);
            if (m.find()) {
                int month = Integer.parseInt(m.group(1));
                int day = Integer.parseInt(m.group(2));
                date = LocalDate.of(2026, month, day);
            }
        }

        // 没有城市，返回提示
        if (foundCity.isEmpty()) {
            return Map.of("reply", "请告诉我您想查询哪个城市的天气？比如：北京今天天气怎么样", "flights", new ArrayList<>(), "parsed", new HashMap<>());
        }

        // 调用天气服务获取数据
        String weather = weatherService.getWeather(foundCity, date);
        String dateStr = date.format(DateTimeFormatter.ofPattern("yyyy年MM月dd日"));

        // 保存天气查询的城市到上下文（支持追问）
        Map<String, String> newContext = new HashMap<>();
        if (context != null) {
            newContext.putAll(context);
        }
        newContext.put("weatherCity", foundCity);
        saveContext(userId, newContext);

        return Map.of("reply", foundCity + dateStr + "的天气：" + weather, "flights", new ArrayList<>(), "parsed", new HashMap<>());
    }

    /**
     * 从 Redis 加载用户上下文
     * <p>每个用户在 Redis 中维护一个上下文 Map（2小时过期），
     * 记录上一次查询的出发地、目的地、日期和天气城市</p>
     *
     * @param userId 用户标识
     * @return 上下文 Map，新用户返回空 Map
     */
    private Map<String, String> loadContext(String userId) {
        try {
            String key = "ai_context:" + userId;
            Object obj = redisTemplate.opsForValue().get(key);
            if (obj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, String> context = (Map<String, String>) obj;
                return context;
            }
        } catch (Exception e) {
            log.warn("Failed to load context from Redis", e);
        }
        return new HashMap<>();
    }

    /**
     * 保存用户上下文（三个字段版本）
     * <p>将出发地、目的地、日期保存到 Redis，用于下一轮对话补全缺失参数</p>
     *
     * @param userId      用户标识
     * @param departure   出发城市
     * @param destination 目的城市
     * @param date        查询日期
     */
    private void saveContext(String userId, String departure, String destination, String date) {
        Map<String, String> context = new HashMap<>();
        if (departure != null && !departure.isEmpty()) {
            context.put("departure", departure);
        }
        if (destination != null && !destination.isEmpty()) {
            context.put("destination", destination);
        }
        if (date != null && !date.isEmpty()) {
            context.put("date", date);
        }
        saveContext(userId, context);
    }

    /**
     * 保存用户上下文（通用 Map 版本）
     * <p>写入 Redis 并设置 2 小时过期时间，避免内存无限增长</p>
     *
     * @param userId  用户标识
     * @param context 要保存的上下文键值对
     */
    private void saveContext(String userId, Map<String, String> context) {
        try {
            String key = "ai_context:" + userId;
            redisTemplate.opsForValue().set(key, context, java.time.Duration.ofHours(2));
        } catch (Exception e) {
            log.warn("Failed to save context to Redis", e);
        }
    }
}
