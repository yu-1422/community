package com.comm.demo.aspect;

import com.comm.demo.annotation.Log;
import com.comm.demo.entity.OperationLog;
import com.comm.demo.entity.User;
import com.comm.demo.service.OperationLogService;
import com.comm.demo.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Arrays;

import java.util.Map;

@Aspect
@Component
public class LogAspect {

    @Autowired
    private OperationLogService operationLogService;

    @Autowired
    private JwtUtil jwtUtil;

    @Pointcut("@annotation(com.comm.demo.annotation.Log)")
    public void logPointCut() {}

    @Around("logPointCut()")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        long beginTime = System.currentTimeMillis();
        // 执行方法
        Object result = point.proceed();
        // 执行时长(毫秒)
        long time = System.currentTimeMillis() - beginTime;
        // 保存日志
        saveLog(point, time);
        return result;
    }

    private void saveLog(ProceedingJoinPoint joinPoint, long time) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();

        OperationLog logEntity = new OperationLog();
        Log logAnnotation = method.getAnnotation(Log.class);
        if (logAnnotation != null) {
            // 注解上的描述
            logEntity.setOperation(logAnnotation.value());
        }

        // 请求的方法名
        String className = joinPoint.getTarget().getClass().getName();
        String methodName = signature.getName();
        logEntity.setMethod(className + "." + methodName + "()");

        // 请求的参数
        Object[] args = joinPoint.getArgs();
        try {
            logEntity.setParams(Arrays.toString(args));
        } catch (Exception e) {
            logEntity.setParams("解析失败");
        }

        // 获取request
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            // 设置IP地址
            logEntity.setIp(request.getRemoteAddr());
            
            // 获取用户名
            String username = null;
            String token = request.getHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
                try {
                    username = jwtUtil.getUsernameFromToken(token);
                } catch (Exception e) {
                    // token无效或过期
                }
            }
            
            // 如果从token没取到用户名，尝试从参数中获取（用于登录、注册等场景）
            if (username == null && args != null && args.length > 0) {
                // 登录接口参数通常是Map
                if (args[0] instanceof Map) {
                    Map<?, ?> map = (Map<?, ?>) args[0];
                    if (map.containsKey("username")) {
                        Object usernameObj = map.get("username");
                        if (usernameObj != null) {
                            username = usernameObj.toString();
                        }
                    }
                }
                // 注册接口参数通常是User对象
                else if (args[0] instanceof User) {
                    User user = (User) args[0];
                    username = user.getUsername();
                }
            }
            
            // 如果还是没有，默认为游客或未知
            logEntity.setUsername(username != null ? username : "游客/系统");
        }

        logEntity.setTime(time);
        logEntity.setCreateTime(LocalDateTime.now());
        // 保存系统日志
        operationLogService.save(logEntity);
    }
}
