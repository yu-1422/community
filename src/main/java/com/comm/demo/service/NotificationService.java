package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Notification;
import java.util.List;

public interface NotificationService extends IService<Notification> {
    // 自定义业务方法
    List<Notification> getNotificationsByUserId(Long userId, Integer readStatus, Integer notificationType);
    boolean markAsRead(Long id);
    boolean markAsRead(Long id, Long userId);
    boolean markAllAsRead(Long userId);
    int getUnreadCount(Long userId);
}