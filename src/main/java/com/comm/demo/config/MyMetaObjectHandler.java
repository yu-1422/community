package com.comm.demo.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus自动填充处理器
 * 用于自动填充create_time和update_time等字段
 */
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {

    private static final Logger logger = LoggerFactory.getLogger(MyMetaObjectHandler.class);

    /**
     * 插入操作时自动填充
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        logger.info("=== 执行插入自动填充 ===");
        logger.info("当前对象类型: {}", metaObject.getOriginalObject().getClass().getName());
        
        // 检查字段是否存在
        boolean hasCreateTime = metaObject.hasSetter("createTime");
        boolean hasUpdateTime = metaObject.hasSetter("updateTime");
        
        logger.info("createTime字段是否存在: {}", hasCreateTime);
        logger.info("updateTime字段是否存在: {}", hasUpdateTime);
        
        LocalDateTime now = LocalDateTime.now();
        logger.info("当前时间: {}", now);
        
        // 先尝试非严格模式填充，这是最可靠的方式
        if (hasCreateTime && getFieldValByName("createTime", metaObject) == null) {
            setFieldValByName("createTime", now, metaObject);
            logger.info("使用非严格模式填充createTime字段");
        }
        
        if (hasUpdateTime && getFieldValByName("updateTime", metaObject) == null) {
            setFieldValByName("updateTime", now, metaObject);
            logger.info("使用非严格模式填充updateTime字段");
        }
        
        // 再尝试使用严格模式作为补充
        if (hasCreateTime) {
            try {
                this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
                logger.info("createTime字段已填充（严格模式）");
            } catch (Exception e) {
                logger.debug("严格模式填充createTime失败: {}", e.getMessage());
            }
        }
        
        if (hasUpdateTime) {
            try {
                this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
                logger.info("updateTime字段已填充（严格模式）");
            } catch (Exception e) {
                logger.debug("严格模式填充updateTime失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 更新操作时自动填充
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        logger.info("=== 执行更新自动填充 ===");
        
        LocalDateTime now = LocalDateTime.now();
        logger.info("当前时间: {}", now);
        
        // 检查字段是否存在
        boolean hasUpdateTime = metaObject.hasSetter("updateTime");
        logger.info("updateTime字段是否存在: {}", hasUpdateTime);
        
        // 填充update_time字段
        if (hasUpdateTime) {
            this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, now);
            logger.info("updateTime字段已填充");
        }
        
        // 尝试使用非严格模式填充，作为后备方案
        if (hasUpdateTime && getFieldValByName("updateTime", metaObject) == null) {
            setFieldValByName("updateTime", now, metaObject);
            logger.info("使用非严格模式填充updateTime字段");
        }
    }
}