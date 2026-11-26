package com.flightbooking;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 航班预订系统 Spring Boot 启动类。
 *
 * <p>作为整个应用程序的入口点，通过 {@link SpringApplication#run(Class, String...)}
 * 方法启动内嵌的 Tomcat 服务器并加载 Spring 容器。
 *
 * <p>关键注解说明：
 * <ul>
 *   <li>{@code @SpringBootApplication}：组合注解，包含以下三个注解的功能：
 *     <ul>
 *       <li>{@code @SpringBootConfiguration}：标识当前类为 Spring Boot 配置类</li>
 *       <li>{@code @EnableAutoConfiguration}：启用 Spring Boot 自动配置机制，
 *           根据 classpath 中的依赖自动配置项目</li>
 *       <li>{@code @ComponentScan}：自动扫描当前包及其子包中的 @Component、
 *           @Service、@Controller、@Repository 等注解的类并注册为 Bean</li>
 *     </ul>
 *   </li>
 *   <li>{@code @MapperScan("com.flightbooking.mapper")}：指定 MyBatis-Plus Mapper 接口的扫描路径，
 *       自动为路径下的所有 Mapper 接口创建代理实现并注册到 Spring 容器</li>
 *   <li>{@code @EnableScheduling}：启用 Spring 的定时任务功能，允许使用
 *       @Scheduled 注解定义定时执行的方法（如航班状态更新、订单超时取消等）</li>
 * </ul>
 *
 * @author flightbooking
 */
@SpringBootApplication
@MapperScan("com.flightbooking.mapper")
@EnableScheduling
public class FlightBookingApplication {

    /**
     * 应用程序主入口方法。
     * 启动 Spring Boot 应用，初始化 IoC 容器，加载所有 Bean，
     * 并启动内嵌的 Web 服务器（默认 Tomcat）。
     *
     * @param args 命令行参数，可传递给 SpringApplication 进行额外配置
     */
    public static void main(String[] args) {
        SpringApplication.run(FlightBookingApplication.class, args);
    }
}
