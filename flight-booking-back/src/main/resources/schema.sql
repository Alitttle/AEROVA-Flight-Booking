-- =============================================
-- 航班查询与机票预订业务系统 - 数据库建表脚本
-- 在已选定的数据库中执行。重复执行不会清空现有数据。
-- =============================================

-- =============================================
-- 1. 用户表 (user)
-- =============================================
CREATE TABLE IF NOT EXISTS `user` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username`    VARCHAR(50)  NOT NULL                COMMENT '用户名（唯一）',
    `password`    VARCHAR(255) NOT NULL                COMMENT '密码（BCrypt 加密）',
    `phone`       VARCHAR(20)  DEFAULT NULL            COMMENT '手机号',
    `email`       VARCHAR(100) DEFAULT NULL            COMMENT '邮箱',
    `role`        VARCHAR(20)  DEFAULT 'user'          COMMENT '角色：user 普通用户 / admin 管理员',
    `status`      VARCHAR(20)  DEFAULT 'active'        COMMENT '状态：active 正常 / disabled 禁用',
    `create_time` DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT      DEFAULT 0               COMMENT '逻辑删除：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_role` (`role`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- =============================================
-- 2. 航空公司表 (airline)
-- =============================================
CREATE TABLE IF NOT EXISTS `airline` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `airline_name` VARCHAR(50) NOT NULL                COMMENT '航空公司名称',
    `airline_code` VARCHAR(10) DEFAULT NULL            COMMENT '航空公司代码（如 CA、MU、CZ）',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='航空公司表';

-- =============================================
-- 3. 机场/城市表 (airport)
-- =============================================
CREATE TABLE IF NOT EXISTS `airport` (
    `id`        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `city_name` VARCHAR(50) NOT NULL                COMMENT '城市名称',
    `city_code` VARCHAR(10) DEFAULT NULL            COMMENT '城市三字码（如 PEK、SHA）',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='机场城市表';

-- =============================================
-- 4. 航班表 (flight)
-- =============================================
CREATE TABLE IF NOT EXISTS `flight` (
    `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `flight_no`          VARCHAR(20)  NOT NULL                COMMENT '航班号（如 CA1234）',
    `airline_id`         BIGINT       DEFAULT NULL            COMMENT '航空公司ID',
    `airline_name`       VARCHAR(50)  DEFAULT NULL            COMMENT '航空公司名称（冗余）',
    `departure`          VARCHAR(50)  NOT NULL                COMMENT '出发城市',
    `destination`        VARCHAR(50)  NOT NULL                COMMENT '到达城市',
    `departure_time`     DATETIME     NOT NULL                COMMENT '出发时间',
    `arrival_time`       DATETIME     NOT NULL                COMMENT '到达时间',
    `duration`           INT          DEFAULT 0               COMMENT '飞行时长（分钟）',
    `aircraft`           VARCHAR(50)  DEFAULT NULL            COMMENT '机型（如 Boeing 737）',
    `is_direct`          TINYINT      DEFAULT 1               COMMENT '是否直飞：1 直飞 / 0 中转',
    `baggage_allowance`  VARCHAR(50)  DEFAULT '20kg'          COMMENT '行李额度',
    `price`              INT          NOT NULL DEFAULT 0      COMMENT '基础票价（元）',
    `seats_available`    INT          DEFAULT 180             COMMENT '剩余可选座位数',
    `total_seats`        INT          DEFAULT 180             COMMENT '总座位数',
    `status`             VARCHAR(20)  DEFAULT '准点'           COMMENT '航班状态：准点 / 延误 / 取消',
    `on_time_rate`       INT          DEFAULT 95              COMMENT '历史准点率（百分比）',
    `departure_weather`  VARCHAR(100) DEFAULT NULL            COMMENT '出发城市天气',
    `destination_weather` VARCHAR(100) DEFAULT NULL           COMMENT '到达城市天气',
    `create_time`        DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`            TINYINT      DEFAULT 0               COMMENT '逻辑删除：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_flight_no` (`flight_no`),
    KEY `idx_departure` (`departure`),
    KEY `idx_destination` (`destination`),
    KEY `idx_departure_time` (`departure_time`),
    KEY `idx_airline_id` (`airline_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='航班表';

-- =============================================
-- 5. 座位表 (flight_seat)
-- =============================================
CREATE TABLE IF NOT EXISTS `flight_seat` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `flight_id`   BIGINT      NOT NULL                COMMENT '航班ID',
    `seat_row`    INT         NOT NULL                COMMENT '排号（1-30）',
    `seat_col`    VARCHAR(2)  NOT NULL                COMMENT '列号（A-F）',
    `cabin_class` VARCHAR(20) DEFAULT 'economy'       COMMENT '舱位：economy 经济舱 / premium 超级经济舱 / business 商务舱',
    `price`       INT         DEFAULT 0               COMMENT '该座位票价（元）',
    `status`      VARCHAR(20) DEFAULT 'available'     COMMENT '状态：available 可选 / sold 已售 / blocked 锁定',
    `is_window`   TINYINT     DEFAULT 0               COMMENT '是否靠窗：1 是 / 0 否',
    `is_aisle`    TINYINT     DEFAULT 0               COMMENT '是否过道：1 是 / 0 否',
    `version`     INT         DEFAULT 0               COMMENT '乐观锁版本号',
    PRIMARY KEY (`id`),
    KEY `idx_flight_id` (`flight_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='航班座位表';

-- =============================================
-- 6. 订单表 (order)
-- =============================================
CREATE TABLE IF NOT EXISTS `order` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `order_no`        VARCHAR(32)  NOT NULL                COMMENT '订单编号（UUID 生成）',
    `user_id`         BIGINT       NOT NULL                COMMENT '用户ID',
    `flight_id`       BIGINT       NOT NULL                COMMENT '航班ID',
    `flight_no`       VARCHAR(20)  DEFAULT NULL            COMMENT '航班号',
    `airline_name`    VARCHAR(50)  DEFAULT NULL            COMMENT '航空公司名称',
    `departure`       VARCHAR(50)  DEFAULT NULL            COMMENT '出发城市',
    `destination`     VARCHAR(50)  DEFAULT NULL            COMMENT '到达城市',
    `departure_time`  DATETIME     DEFAULT NULL            COMMENT '出发时间',
    `arrival_time`    DATETIME     DEFAULT NULL            COMMENT '到达时间',
    `passenger_name`  VARCHAR(50)  DEFAULT NULL            COMMENT '乘机人姓名',
    `passenger_type`  VARCHAR(10)  DEFAULT 'adult'         COMMENT '乘机人类型：adult 成人 / child 儿童 / infant 婴儿',
    `id_type`         VARCHAR(20)  DEFAULT NULL            COMMENT '证件类型',
    `id_number`       VARCHAR(30)  DEFAULT NULL            COMMENT '证件号码',
    `seat_id`         BIGINT       DEFAULT NULL            COMMENT '座位ID',
    `seat_no`         VARCHAR(10)  DEFAULT NULL            COMMENT '座位号（如 12A）',
    `cabin`           VARCHAR(20)  DEFAULT NULL            COMMENT '舱位类型',
    `price`           INT          DEFAULT 0               COMMENT '实付票价（元）',
    `status`          VARCHAR(20)  DEFAULT '待选座'         COMMENT '订单状态：待选座 / 待支付 / 已出票 / 已取消 / 已改签',
    `contact_name`    VARCHAR(50)  DEFAULT NULL            COMMENT '联系人姓名',
    `contact_phone`   VARCHAR(20)  DEFAULT NULL            COMMENT '联系人电话',
    `contact_email`   VARCHAR(100) DEFAULT NULL            COMMENT '联系人邮箱',
    `duration`        INT          DEFAULT NULL            COMMENT '飞行时长（分钟）',
    `create_time`     DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`         TINYINT      DEFAULT 0               COMMENT '逻辑删除：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    KEY `idx_order_no` (`order_no`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_flight_id` (`flight_id`),
    KEY `idx_status` (`status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='订单表';

-- =============================================
-- 7. 退改签记录表 (refund_change)
-- =============================================
CREATE TABLE IF NOT EXISTS `refund_change` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `order_id`      BIGINT      NOT NULL                COMMENT '关联订单ID',
    `type`          VARCHAR(20) NOT NULL                COMMENT '类型：refund 退票 / change 改签',
    `original_price` INT        DEFAULT 0               COMMENT '原订单票价（元）',
    `fee`           INT         DEFAULT 0               COMMENT '手续费（元）',
    `refund_amount` INT         DEFAULT 0               COMMENT '退款金额（元）退票时有效',
    `new_flight_id` BIGINT      DEFAULT NULL            COMMENT '新航班ID（改签时有效）',
    `new_order_id`  BIGINT      DEFAULT NULL            COMMENT '新订单ID（改签时有效）',
    `price_diff`    INT         DEFAULT 0               COMMENT '票价差额（改签时有效）',
    `total_pay`     INT         DEFAULT 0               COMMENT '合计应付（改签时有效）',
    `status`        VARCHAR(20) DEFAULT '处理中'          COMMENT '状态：处理中 / 已完成',
    `reason`        VARCHAR(500) DEFAULT NULL            COMMENT '退改原因',
    `create_time`   DATETIME    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_order_id` (`order_id`),
    KEY `idx_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='退改签记录表';

-- =============================================
-- 8. 价格规则表 (price_rule)
-- =============================================
CREATE TABLE IF NOT EXISTS `price_rule` (
    `id`            BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `rule_name`     VARCHAR(50)    NOT NULL                COMMENT '规则名称',
    `cabin_class`   VARCHAR(20)    DEFAULT NULL            COMMENT '适用舱位：economy / premium / business',
    `date_type`     VARCHAR(20)    DEFAULT NULL            COMMENT '日期类型：weekday 平日 / weekend 周末 / holiday 节假日',
    `discount_rate` DECIMAL(5, 2)  DEFAULT 1.00            COMMENT '折扣率（1.00=全价，0.50=半价，1.50=溢价）',
    `seat_position` VARCHAR(20)    DEFAULT NULL            COMMENT '座位位置：window 靠窗 / aisle 过道 / middle 中间',
    `priority`      INT            DEFAULT 0               COMMENT '优先级（数字越大越优先）',
    `enabled`       TINYINT        DEFAULT 1               COMMENT '是否启用：1 启用 / 0 禁用',
    `create_time`   DATETIME       DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_cabin_class` (`cabin_class`),
    KEY `idx_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='动态价格规则表';

-- =============================================
-- 初始化数据：管理员账号
-- 用户名：admin  密码：admin123（BCrypt 加密）
-- 实际加密后的密码由 Java 应用启动时通过 DataInitializer 自动创建
-- =============================================
