package com.comm.demo.config;

import com.baomidou.mybatisplus.core.config.GlobalConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 专门用于配置MyBatis-Plus自动填充功能的配置类
 * 确保MetaObjectHandler能够正确工作
 */
@Configuration
public class MyBatisPlusAutoFillConfig {

    @Autowired
    private MyMetaObjectHandler myMetaObjectHandler;

    /**
     * 配置MyBatis-Plus的GlobalConfig，设置自动填充处理器
     * 这是确保自动填充功能正常工作的关键配置
     */
    @Bean
    public GlobalConfig globalConfig() {
        GlobalConfig globalConfig = new GlobalConfig();
        // 设置自动填充处理器
        globalConfig.setMetaObjectHandler(myMetaObjectHandler);
        
        System.out.println("=== MyBatis-Plus自动填充配置已加载 ===");
        System.out.println("MetaObjectHandler已注册: " + myMetaObjectHandler);
        
        return globalConfig;
    }
}