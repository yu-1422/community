package com.comm.demo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName("role")
public class Role {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String roleName;
    private String description;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;

    // 角色关联的权限列表（非数据库字段）
    @TableField(exist = false)
    private List<Permission> permissions;

    // Manual setter method (temporary fix for Lombok issue)
    public void setPermissions(List<Permission> permissions) {
        this.permissions = permissions;
    }
}