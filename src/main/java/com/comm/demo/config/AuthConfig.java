package com.comm.demo.config;

import com.comm.demo.util.JwtUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 认证相关配置类
 * 显式定义认证相关的Bean，确保Spring能够正确识别和注入
 */
@Configuration
public class AuthConfig {

    /**
     * 显式声明JwtUtil为Spring Bean
     */
    @Bean
    public JwtUtil jwtUtil() {
        return new JwtUtil();
    }

    // 注意：PasswordEncoder Bean已在SecurityConfig中定义，避免Bean冲突
}