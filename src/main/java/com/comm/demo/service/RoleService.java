package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Role;

public interface RoleService extends IService<Role> {
    // 自定义业务方法
    Role getRoleWithPermissions(Long roleId);
}