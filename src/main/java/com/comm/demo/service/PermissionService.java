package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Permission;
import java.util.List;

public interface PermissionService extends IService<Permission> {
    // 自定义业务方法
    List<Permission> getPermissionsByRoleId(Long roleId);
    List<Permission> getPermissionsByUserId(Long userId);
}