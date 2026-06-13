package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Permission;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.PermissionMapper;
import com.comm.demo.service.PermissionService;
import com.comm.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class PermissionServiceImpl extends ServiceImpl<PermissionMapper, Permission> implements PermissionService {

    @Autowired
    private UserService userService;

    @Override
    public List<Permission> getPermissionsByRoleId(Long roleId) {
        // 这里简单实现，实际应该从用户角色权限关联表中查询
        return list();
    }

    @Override
    public List<Permission> getPermissionsByUserId(Long userId) {
        User user = userService.getById(userId);
        if (user == null) {
            return null;
        }
        return getPermissionsByRoleId(Long.valueOf(user.getRole()));
    }
}