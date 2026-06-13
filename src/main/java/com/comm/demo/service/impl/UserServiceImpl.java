package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.UserMapper;
import com.comm.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    @Cacheable(cacheNames = "user:byUsername:v3", key = "'username:' + #username", unless = "#result == null")
    public User getByUsername(String username) {
        // 禁用逻辑删除功能，直接查询用户
        return getBaseMapper().selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
    }

    @Override
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean updatePassword(Long id, String oldPassword, String newPassword) {
        User user = getById(id);
        if (user == null) {
            return false;
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            return false;
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        return updateById(user);
    }

    @Override
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean updateUserInfo(User user) {
        // 只允许更新部分字段
        User oldUser = getById(user.getId());
        if (oldUser == null) {
            return false;
        }
        
        // 检查用户名是否已被其他用户使用
        if (user.getUsername() != null && !user.getUsername().equals(oldUser.getUsername())) {
            User existingUser = getByUsername(user.getUsername());
            if (existingUser != null && !existingUser.getId().equals(user.getId())) {
                // 用户名已被其他用户使用
                return false;
            }
        }
        
        if (user.getUsername() != null) {
            oldUser.setUsername(user.getUsername());
        }
        if (user.getNickname() != null) {
            oldUser.setNickname(user.getNickname());
        }
        if (user.getPhone() != null) {
            oldUser.setPhone(user.getPhone());
        }
        if (user.getEmail() != null) {
            oldUser.setEmail(user.getEmail());
        }
        if (user.getAvatar() != null) {
            oldUser.setAvatar(user.getAvatar());
        }
        // 强制地址为默认值
        oldUser.setAddress("邻里汇小区");
        if (user.getBuilding() != null) {
            oldUser.setBuilding(user.getBuilding());
        }
        if (user.getUnit() != null) {
            oldUser.setUnit(user.getUnit());
        }
        if (user.getHouseNumber() != null) {
            oldUser.setHouseNumber(user.getHouseNumber());
        }
        if (user.getStatus() != null) {
            oldUser.setStatus(user.getStatus()); // 添加状态更新
        }
        if (user.getRole() != null) {
            oldUser.setRole(user.getRole()); // 添加角色更新
        }
        return updateById(oldUser);
    }

    @Override
    public User login(String username, String password) {
        User user = getByUsername(username);
        
        if (user != null) {
            String storedPassword = user.getPassword();
            if (storedPassword != null) {
                boolean matches = passwordEncoder.matches(password, storedPassword);
                if (!matches) {
                    boolean looksLikeBcrypt = storedPassword.startsWith("$2a$")
                            || storedPassword.startsWith("$2b$")
                            || storedPassword.startsWith("$2y$");
                    if (!looksLikeBcrypt && storedPassword.equals(password)) {
                        user.setPassword(passwordEncoder.encode(password));
                        updateById(user);
                        matches = true;
                    }
                }

                if (matches) {
                    user.setPassword(null);
                    return user;
                }
            }
        }
        return null;
    }

    @Override
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean register(User user) {
        // 检查用户名是否已存在
        if (getByUsername(user.getUsername()) != null) {
            return false;
        }
        // 加密密码
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        // 设置默认值
        user.setStatus(0);
        user.setBalance(BigDecimal.ZERO);
        user.setAddress("邻里汇小区");
        
        // 如果用户没有指定角色或角色无效，设置为普通用户
        if (user.getRole() == null || (user.getRole() != 0 && user.getRole() != 1 && user.getRole() != 2)) {
            user.setRole(0); // 默认普通用户
        }
        
        // 保存用户
        return save(user);
    }
}
