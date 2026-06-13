package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.OperationLog;
import com.comm.demo.service.OperationLogService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/log")
public class OperationLogController {

    @Autowired
    private OperationLogService operationLogService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @GetMapping("/list")
    public Result<?> getLogList(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            String username) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        Page<OperationLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<OperationLog> queryWrapper = new LambdaQueryWrapper<>();
        if (username != null && !username.isEmpty()) {
            queryWrapper.like(OperationLog::getUsername, username);
        }
        queryWrapper.orderByDesc(OperationLog::getCreateTime);
        return Result.success(operationLogService.page(page, queryWrapper));
    }

    @DeleteMapping("/{id}")
    public Result<?> deleteLog(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        return operationLogService.removeById(id) ? Result.success() : Result.error("删除失败");
    }
}
