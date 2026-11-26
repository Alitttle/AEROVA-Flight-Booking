package com.flightbooking.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 元对象字段自动填充处理器
 * <p>
 * 实现 MetaObjectHandler 接口，在插入和更新数据库记录时自动填充时间字段，
 * 无需在每个业务方法中手动设置 createTime 和 updateTime。
 * <p>使用场景：配合实体类中 @TableField(fill = ...) 注解使用，
 * 在 insert 和 update 操作时自动注入当前时间</p>
 */
@Component
public class MetaObjectHandlerConfig implements MetaObjectHandler {

    /**
     * 插入记录时自动填充
     * <p>在向数据库插入新记录时，自动为 createTime 和 updateTime 字段设置当前时间</p>
     *
     * @param metaObject MyBatis-Plus 提供的元对象，用于反射操作实体字段
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        // 严格填充：只有当目标字段为 null 时才填充，避免覆盖已有值
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }

    /**
     * 更新记录时自动填充
     * <p>在更新数据库记录时，自动更新 updateTime 字段为当前时间</p>
     *
     * @param metaObject MyBatis-Plus 提供的元对象
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        // 更新时只填充修改时间，创建时间保持不变
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }
}
