package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.User;
import com.comm.demo.service.NotificationService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/notification")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserService userService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private Long getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return null;
        }
        String username = auth.getName();
        if (username == null || username.isBlank()) {
            return null;
        }
        User user = userService.getByUsername(username);
        return user != null ? user.getId() : null;
    }

    // 获取用户的消息通知列表 - 兼容前端分页需求
    @GetMapping("/list")
    public Result<?> getNotificationList(@RequestParam Long userId,
                                                @RequestParam(required = false) Integer readStatus,
                                                @RequestParam(required = false) Integer notificationType,
                                                @RequestParam(required = false) Boolean excludeNotice,
                                                @RequestParam(required = false) Boolean requireTarget,
                                                @RequestParam(required = false, defaultValue = "1") Integer page,
                                                @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        Long safeUserId = userId;
        if (!isAdmin()) {
            safeUserId = getCurrentUserId();
            if (safeUserId == null) {
                return Result.unauthorized();
            }
        }
        int safePage = page != null && page > 0 ? page : 1;
        int safePageSize = pageSize != null && pageSize > 0 ? pageSize : 10;
        Page<Notification> pageInfo = new Page<>(safePage, safePageSize);
        LambdaQueryWrapper<Notification> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Notification::getUserId, safeUserId);
        if (readStatus != null) {
            queryWrapper.eq(Notification::getReadStatus, readStatus);
        }
        if (notificationType != null) {
            queryWrapper.eq(Notification::getType, notificationType);
        } else if (Boolean.TRUE.equals(excludeNotice)) {
            queryWrapper.and(wrapper -> wrapper.isNull(Notification::getType).or().ne(Notification::getType, 2));
        }
        if (Boolean.TRUE.equals(requireTarget)) {
            queryWrapper.isNotNull(Notification::getTargetId);
        }
        queryWrapper.orderByDesc(Notification::getCreateTime);
        Page<Notification> resultPage = notificationService.page(pageInfo, queryWrapper);
        
        // 构建符合前端期望的分页数据结构
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("items", resultPage.getRecords());
        resultMap.put("totalCount", resultPage.getTotal());
        resultMap.put("pageSize", safePageSize);
        resultMap.put("currentPage", safePage);
        resultMap.put("totalPages", resultPage.getPages());
        
        return Result.success(resultMap);
    }

    // 获取消息通知详情
    @GetMapping("/{id}")
    public Result<?> getNotificationById(@PathVariable Long id, @RequestParam Long userId) {
        Long safeUserId = userId;
        if (!isAdmin()) {
            safeUserId = getCurrentUserId();
            if (safeUserId == null) {
                return Result.unauthorized();
            }
        }
        Notification notification = notificationService.getById(id);
        if (notification == null) {
            return Result.notFound();
        }
        // 自动标记为已读
        boolean marked = notificationService.markAsRead(id, safeUserId);
        if (marked) {
            notification.setReadStatus(1);
        }
        return Result.success(notification);
    }

    // 添加消息通知
    @PostMapping
    public Result<?> addNotification(@RequestBody Notification notification) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        notification.setReadStatus(0); // 未读状态
        boolean success = notificationService.save(notification);
        return success ? Result.success() : Result.error("添加消息通知失败");
    }

    // 删除消息通知（逻辑删除）
    @DeleteMapping("/{id}")
    public Result<?> deleteNotification(@PathVariable Long id) {
        if (!isAdmin()) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            Notification notification = notificationService.getById(id);
            if (notification == null) {
                return Result.notFound();
            }
            if (notification.getUserId() == null || !notification.getUserId().equals(currentUserId)) {
                return Result.forbidden();
            }
        }
        boolean success = notificationService.removeById(id);
        return success ? Result.success() : Result.error("删除消息通知失败");
    }

    // 标记消息为已读
    @PutMapping("/read/{id}")
    public Result<?> markAsRead(@PathVariable Long id, @RequestParam Long userId) {
        Long safeUserId = userId;
        if (!isAdmin()) {
            safeUserId = getCurrentUserId();
            if (safeUserId == null) {
                return Result.unauthorized();
            }
        }
        boolean success = notificationService.markAsRead(id, safeUserId);
        return success ? Result.success() : Result.error("标记失败");
    }

    // 标记所有消息为已读
    @PutMapping("/read-all")
    public Result<?> markAllAsRead(@RequestBody Map<String, Object> params) {
        Long safeUserId = null;
        if (isAdmin() && params.get("userId") != null) {
            safeUserId = Long.valueOf(params.get("userId").toString());
        } else {
            safeUserId = getCurrentUserId();
        }
        if (safeUserId == null) {
            return Result.unauthorized();
        }
        boolean success = notificationService.markAllAsRead(safeUserId);
        return success ? Result.success() : Result.error("标记失败");
    }

    // 获取未读消息数量
    @GetMapping("/unread-count")
    public Result<?> getUnreadCount(@RequestParam String userId) {
        try {
            Long safeUserId = Long.valueOf(userId);
            if (!isAdmin()) {
                safeUserId = getCurrentUserId();
            }
            if (safeUserId == null) {
                return Result.unauthorized();
            }
            int count = notificationService.getUnreadCount(safeUserId);
            return Result.success(count);
        } catch (Exception e) {
            return Result.error("获取未读消息数失败: " + e.getMessage());
        }
    }
}
