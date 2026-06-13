package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Role;
import com.comm.demo.mapper.RoleMapper;
import com.comm.demo.service.PermissionService;
import com.comm.demo.service.RoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements RoleService {

    @Autowired
    private PermissionService permissionService;

    @Override
    public Role getRoleWithPermissions(Long roleId) {
        Role role = getById(roleId);
        if (role != null) {
            role.setPermissions(permissionService.getPermissionsByRoleId(roleId));
        }
        return role;
    }
}