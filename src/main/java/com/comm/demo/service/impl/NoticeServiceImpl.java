package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Notice;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.NoticeMapper;
import com.comm.demo.service.NoticeService;
import com.comm.demo.service.NotificationService;
import com.comm.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class NoticeServiceImpl extends ServiceImpl<NoticeMapper, Notice> implements NoticeService {

    private NotificationService notificationService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    public void setNotificationService(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    public List<Notice> getPublishedNotices(Integer type) {
        if (type != null) {
            return lambdaQuery()
                    .eq(Notice::getDeleted, 0)
                    .eq(Notice::getStatus, 1)
                    .eq(Notice::getType, type)
                    .orderByDesc(Notice::getIsTop)
                    .orderByDesc(Notice::getPublishTime)
                    .orderByDesc(Notice::getId)
                    .list();
        } else {
            return lambdaQuery()
                    .eq(Notice::getDeleted, 0)
                    .eq(Notice::getStatus, 1)
                    .orderByDesc(Notice::getIsTop)
                    .orderByDesc(Notice::getPublishTime)
                    .orderByDesc(Notice::getId)
                    .list();
        }
    }

    @Override
    public boolean publishNotice(Long id, Long publisherId) {
        Notice notice = getById(id);
        if (notice == null) {
            return false;
        }
        Long safePublisherId = publisherId != null ? publisherId : 1L;
        notice.setStatus(1); // 已发布状态
        notice.setPublishTime(LocalDateTime.now());
        notice.setPublisherId(safePublisherId);
        
        // 先更新公告状态
        boolean success = updateById(notice);
        
        if (success) {
            // 查询所有用户
            List<User> users = userService.list();
            
            // 为每个用户创建通知
            List<Notification> notifications = new ArrayList<>();
            for (User user : users) {
                Notification notification = new Notification();
                notification.setUserId(user.getId()); // 设置用户ID作为接收者ID
                notification.setTitle("新公告发布：" + notice.getTitle());
                notification.setContent(notice.getContent());
                notification.setType(2); // 2表示公告类型通知
                notification.setReadStatus(0); // 0表示未读
                notification.setSenderId(safePublisherId); // 发布者ID
                notification.setTargetId(notice.getId());
                notification.setCreateTime(LocalDateTime.now());
                notification.setUpdateTime(LocalDateTime.now());
                notifications.add(notification);
            }
            
            // 批量保存通知
            if (!notifications.isEmpty()) {
                notificationService.saveBatch(notifications);
            }
        }
        
        return success;
    }

    @Override
    public boolean updateNoticeStatus(Long id, Integer status) {
        Notice notice = getById(id);
        if (notice == null) {
            return false;
        }
        int oldStatus = notice.getStatus(); // 保存旧状态
        notice.setStatus(status);
        // 当设置为已发布状态时，自动设置发布时间
        if (status == 1 && notice.getPublishTime() == null) {
            notice.setPublishTime(LocalDateTime.now());
        }
        if (status == 1 && notice.getPublisherId() == null) {
            notice.setPublisherId(1L);
        }
        
        // 先更新公告状态
        boolean success = updateById(notice);
        
        // 当状态从非已发布变为已发布时，为所有用户创建通知
        if (success && status == 1 && oldStatus != 1) {
            // 查询所有用户
            List<User> users = userService.list();
            
            // 为每个用户创建通知
            List<Notification> notifications = new ArrayList<>();
            for (User user : users) {
                Notification notification = new Notification();
                notification.setUserId(user.getId()); // 设置用户ID作为接收者ID
                notification.setTitle("新公告发布：" + notice.getTitle());
                notification.setContent(notice.getContent());
                notification.setType(2); // 2表示公告类型通知
                notification.setReadStatus(0); // 0表示未读
                notification.setSenderId(1L); // 默认使用管理员ID
                notification.setTargetId(notice.getId());
                notification.setCreateTime(LocalDateTime.now());
                notification.setUpdateTime(LocalDateTime.now());
                notifications.add(notification);
            }
            
            // 批量保存通知
            if (!notifications.isEmpty()) {
                notificationService.saveBatch(notifications);
            }
        }
        
        return success;
    }
}
