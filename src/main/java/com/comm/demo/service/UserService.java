package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.User;

public interface UserService extends IService<User> {
    // 自定义业务方法
    User getByUsername(String username);
    boolean updatePassword(Long id, String oldPassword, String newPassword);
    boolean updateUserInfo(User user);
    // 登录方法
    User login(String username, String password);
    // 注册方法
    boolean register(User user);
}