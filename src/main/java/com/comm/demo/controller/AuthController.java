package com.comm.demo.controller;

import com.comm.demo.annotation.Log;
import com.comm.demo.entity.User;
import com.comm.demo.service.UserService;
import com.comm.demo.util.JwtUtil;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 用户登录
     * @param params 包含用户名和密码的请求参数
     * @return 登录结果，成功返回JWT令牌和用户信息
     */
    @Log("用户登录")
    @PostMapping("/login")
    public Result<?> login(@RequestBody Map<String, String> params) {
        System.out.println("收到登录请求，参数: " + params);
        
        String username = params.get("username");
        String password = params.get("password");

        if (username == null || password == null) {
            System.out.println("登录失败: 用户名或密码为空");
            return Result.error("用户名或密码不能为空");
        }

        System.out.println("尝试登录用户: " + username);
        
        // 调用登录服务
        User user = userService.login(username, password);
        if (user != null) {
            System.out.println("登录验证成功，用户ID: " + user.getId());

            if (user.getStatus() == null || user.getStatus() != 1) {
                return Result.error("账号待审核，请联系管理员");
            }
            
            Map<String, Object> result = new HashMap<>();
            result.put("user", user);
            
            try {
                // 尝试生成JWT令牌
                System.out.println("开始生成JWT令牌...");
                // 根据数据库中的role字段分配角色
                String role;
                if (user.getRole() == 1) {
                    role = "ROLE_ADMIN";
                } else if (user.getRole() == 2) {
                    role = "ROLE_REPAIRMAN";
                } else {
                    role = "ROLE_USER";
                }
                System.out.println("用户角色: " + role);
                String token = jwtUtil.generateToken(user.getUsername(), user.getId(), role);
                System.out.println("JWT令牌生成成功: " + token);
                result.put("token", token);
            } catch (Exception e) {
                // 令牌生成失败，但登录验证仍然成功
                // 记录异常但不影响登录结果
                System.err.println("JWT令牌生成失败: " + e.getMessage());
                e.printStackTrace();
            }
            
            return Result.success(result);
        } else {
            System.out.println("登录失败: 用户名或密码错误");
            return Result.error("用户名或密码错误");
        }
    }

    /**
     * 用户注册
     * @param user 包含用户信息的请求体
     * @return 注册结果
     */
    @Log("用户注册")
    @PostMapping("/register")
    public Result<?> register(@RequestBody User user) {
        if (user.getUsername() == null || user.getPassword() == null) {
            return Result.error("用户名或密码不能为空");
        }
        if (user.getRegistrationImage() == null || user.getRegistrationImage().isBlank()) {
            return Result.error("注册审核图片不能为空");
        }

        boolean success = userService.register(user);
        if (success) {
            // 注册成功后获取用户信息
            User registeredUser = userService.getByUsername(user.getUsername());
            registeredUser.setPassword(null);
            Map<String, Object> result = new HashMap<>();
            result.put("user", registeredUser);
            
            try {
                // 尝试生成JWT令牌
                // 根据数据库中的role字段分配角色
                String role;
                if (registeredUser.getRole() == 1) {
                    role = "ROLE_ADMIN";
                } else if (registeredUser.getRole() == 2) {
                    role = "ROLE_REPAIRMAN";
                } else {
                    role = "ROLE_USER";
                }
                String token = jwtUtil.generateToken(registeredUser.getUsername(), registeredUser.getId(), role);
                result.put("token", token);
            } catch (Exception e) {
                // 令牌生成失败，但注册仍然成功
                // 记录异常但不影响注册结果
                System.err.println("JWT令牌生成失败: " + e.getMessage());
            }
            
            return Result.success(result);
        } else {
            return Result.error("用户名已存在");
        }
    }

    /**
     * 获取当前登录用户信息
     * @param token JWT令牌（通过请求头传递）
     * @return 当前登录用户信息
     */
    @GetMapping("/me")
    public Result<?> getCurrentUser(@RequestHeader(value = "Authorization", required = false) String token) {
        if (token == null) {
            return Result.unauthorized();
        }

        try {
            // 从令牌中提取用户ID
            Long userId = jwtUtil.getUserIdFromToken(token.replace("Bearer ", ""));
            if (userId != null) {
                User user = userService.getById(userId);
                if (user != null) {
                    user.setPassword(null);
                    return Result.success(user);
                }
            }
            return Result.unauthorized();
        } catch (Exception e) {
            return Result.unauthorized();
        }
    }
}
