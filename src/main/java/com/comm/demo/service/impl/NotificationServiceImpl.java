package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Notification;
import com.comm.demo.mapper.NotificationMapper;
import com.comm.demo.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements NotificationService {

    @Autowired
    private NotificationMapper notificationMapper;

    @Override
    public List<Notification> getNotificationsByUserId(Long userId, Integer readStatus, Integer notificationType) {
        QueryWrapper<Notification> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("receiver_id", userId);
        if (readStatus != null) {
            queryWrapper.eq("is_read", readStatus);
        }
        if (notificationType != null) {
            queryWrapper.eq("type", notificationType);
        }
        queryWrapper.orderByDesc("create_time");
        return notificationMapper.selectList(queryWrapper);
    }

    @Override
    public boolean markAsRead(Long id) {
        Notification update = new Notification();
        update.setReadStatus(1);
        update.setUpdateTime(LocalDateTime.now());
        return notificationMapper.update(update, new QueryWrapper<Notification>().eq("id", id)) > 0;
    }
    
    @Override
    public boolean markAsRead(Long id, Long userId) {
        Notification update = new Notification();
        update.setReadStatus(1);
        update.setUpdateTime(LocalDateTime.now());
        QueryWrapper<Notification> wrapper = new QueryWrapper<Notification>()
                .eq("id", id)
                .eq("receiver_id", userId);
        return notificationMapper.update(update, wrapper) > 0;
    }

    @Override
    public boolean markAllAsRead(Long userId) {
        QueryWrapper<Notification> updateWrapper = new QueryWrapper<>();
        updateWrapper.eq("receiver_id", userId);
        Notification notification = new Notification();
        notification.setReadStatus(1);
        notification.setUpdateTime(LocalDateTime.now());
        return notificationMapper.update(notification, updateWrapper) > 0;
    }

    @Override
    public int getUnreadCount(Long userId) {
        QueryWrapper<Notification> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("receiver_id", userId);
        queryWrapper.eq("is_read", 0);
        return Math.toIntExact(notificationMapper.selectCount(queryWrapper));
    }
}
