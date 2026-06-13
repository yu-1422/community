package com.comm.demo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${file.upload-dir:./uploads/}")
    private String uploadDir;

    @Value("${file.access-url:/api/upload/}")
    private String accessUrl;

    /**
     * 配置跨域请求
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
            .allowedOriginPatterns("*")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);
    }

    /**
     * 配置静态资源映射
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 将访问URL映射到本地文件系统路径
        // 注意：虽然accessUrl配置为 /api/upload/ (用于前端访问)，
        // 但在Spring MVC内部，资源处理器的路径模式应该是相对于context-path的，即 /upload/**
        String pathPattern = "/upload/**";
        
        // uploadDir通常是 d:/.../uploads/，需要加上 file: 前缀
        String resourceLocations = uploadDir.startsWith("file:") ? uploadDir : "file:" + uploadDir;
        
        registry.addResourceHandler(pathPattern)
                .addResourceLocations(resourceLocations);
    }
}