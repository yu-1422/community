package com.comm.demo.filter;

import com.comm.demo.util.JwtUtil;
import com.comm.demo.util.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * JWT认证过滤器
 * 用于拦截所有请求，验证JWT令牌，并设置认证信息
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;
    
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    /**
     * 排除的URL路径，不需要认证
     * 注意：这里不需要包含context-path(/api)，因为我们在isExcludedUrl方法中会使用请求的原始URI
     */
    private static final String[] EXCLUDE_URLS = {
            "/auth/login",
            "/auth/register",
            "/upload/**",
            "/swagger-resources/**",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/webjars/**",
            "/error",
        };

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String requestUri = null; // 在外部声明以确保在catch块中可访问
        try {
            requestUri = request.getRequestURI();
            log.debug("处理请求: URI={}, method={}", requestUri, request.getMethod());

            // 检查是否是需要排除的URL
            if (isExcludedUrl(requestUri, request.getMethod())) {
                log.debug("URL在排除列表中，跳过认证");
                try {
                    String optionalToken = extractTokenFromRequest(request);
                    if (optionalToken != null) {
                        try {
                            authenticate(optionalToken);
                        } catch (Exception e) {
                            log.debug("排除URL解析JWT失败，继续放行: {}", e.getMessage());
                        }
                    }
                    log.debug("准备继续执行过滤器链(排除URL)");
                    filterChain.doFilter(request, response);
                    log.debug("过滤器链执行完成(排除URL)");
                } catch (Exception e) {
                    log.error("排除URL的过滤器链执行异常: {}", e.getMessage(), e);
                    sendErrorResponse(response, HttpStatus.INTERNAL_SERVER_ERROR.value(), "服务器内部错误");
                }
                return;
            }

            // 从请求头中获取JWT令牌
            log.debug("开始从请求头提取JWT令牌");
            String token = extractTokenFromRequest(request);
            log.debug("令牌提取结果: {}", (token != null ? "存在" : "不存在"));

            // 如果令牌为空，返回未授权错误
            if (token == null) {
                log.debug("未提供有效的JWT令牌，返回未授权响应");
                sendUnauthorizedResponse(response);
                return;
            }

            try {
                log.debug("开始验证JWT令牌有效性");
                if (!authenticate(token)) {
                    log.debug("JWT令牌验证失败: 令牌无效或已过期");
                    sendUnauthorizedResponse(response);
                    return;
                }
            } catch (Exception e) {
                // 令牌解析异常
                log.error("JWT令牌验证异常: {}", e.getMessage(), e);
                sendUnauthorizedResponse(response);
                return;
            }

            // 继续过滤器链
            log.debug("准备继续执行过滤器链");
            filterChain.doFilter(request, response);
            log.debug("过滤器链执行完成");
        } catch (Exception e) {
            // 处理其他异常，返回内部错误
            log.error("认证过滤过程中发生异常: {}", e.getMessage(), e);
            sendErrorResponse(response, HttpStatus.INTERNAL_SERVER_ERROR.value(), "服务器内部错误");
        }
    }

    /**
     * 从请求头中提取JWT令牌
     */
    private String extractTokenFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }

    private boolean authenticate(String token) {
        if (!jwtUtil.validateToken(token)) {
            return false;
        }

        String username = jwtUtil.getUsernameFromToken(token);
        String role = jwtUtil.getRoleFromToken(token);
        log.debug("从令牌中提取用户名: {}, 角色: {}", username, role);

        if (role != null) {
            log.debug("用户 {} 的完整角色信息: {}, 角色长度: {}, 是否包含ROLE_前缀: {}",
                    username, role, role.length(), role.startsWith("ROLE_"));
        } else {
            log.debug("用户 {} 未分配任何角色", username);
        }

        if (username != null) {
            log.debug("准备设置认证信息到SecurityContext");
            List<GrantedAuthority> authorities = new ArrayList<>();
            if (role != null && !role.isEmpty()) {
                String formattedRole = role.startsWith("ROLE_") ? role : "ROLE_" + role;
                authorities.add(new SimpleGrantedAuthority(formattedRole));
                log.debug("为用户 {} 添加角色权限: {}, 权限对象内容: {}",
                        username, formattedRole, new SimpleGrantedAuthority(formattedRole));
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(username, null, authorities);

            SecurityContextHolder.getContext().setAuthentication(authentication);
            log.debug("用户 {} 认证成功，已设置到SecurityContext，权限列表: {}",
                    username, authorities);
        }

        return true;
    }

    /**
     * 检查URL是否在排除列表中
     * 简化实现，直接匹配相对路径
     */
    private boolean isExcludedUrl(String url, String method) {
        log.debug("检查URL [{}] 是否在排除列表中", url);
        
        // 去掉context-path，使用相对路径进行匹配
        String contextPath = "/api";
        String relativeUrl = url;
        if (url.startsWith(contextPath)) {
            relativeUrl = url.substring(contextPath.length());
            log.debug("将完整URL [{}] 转换为相对URL [{}]", url, relativeUrl);
        }

        if (relativeUrl.startsWith("/upload/")) {
            return "GET".equalsIgnoreCase(method);
        }

        if (relativeUrl.startsWith("/service-info/")) {
            return "GET".equalsIgnoreCase(method);
        }

        if (relativeUrl.startsWith("/user/house-options/")) {
            return "GET".equalsIgnoreCase(method);
        }
        
        // 继续使用排除列表进行匹配
        for (String excludeUrl : EXCLUDE_URLS) {
            if (pathMatcher.match(excludeUrl, relativeUrl)) {
                log.debug("相对URL [{}] 匹配排除规则 [{}]", relativeUrl, excludeUrl);
                return true;
            }
        }
        
        log.debug("URL [{}] 不在排除列表中", url);
        return false;
    }

    /**
     * 发送未授权响应
     */
    private void sendUnauthorizedResponse(HttpServletResponse response) throws IOException {
        sendErrorResponse(response, HttpStatus.UNAUTHORIZED.value(), "未授权访问");
    }

    /**
     * 发送错误响应
     */
    private void sendErrorResponse(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(code);
        response.setContentType("application/json;charset=UTF-8");
        Result<?> result = Result.error(code, message);
        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
}
