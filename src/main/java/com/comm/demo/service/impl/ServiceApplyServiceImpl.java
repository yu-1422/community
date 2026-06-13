package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.ServiceApply;
import com.comm.demo.mapper.ServiceApplyMapper;
import com.comm.demo.service.NotificationService;
import com.comm.demo.service.ServiceApplyService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ServiceApplyServiceImpl extends ServiceImpl<ServiceApplyMapper, ServiceApply> implements ServiceApplyService {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private NotificationService notificationService;

    private void sendServiceApplyNotification(Long receiverId, Long senderId, String title, String content) {
        if (receiverId == null || (senderId != null && receiverId.equals(senderId))) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(receiverId);
        notification.setSenderId(senderId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(1);
        notification.setReadStatus(0);
        notification.setCreateTime(LocalDateTime.now());
        notification.setUpdateTime(LocalDateTime.now());
        notificationService.save(notification);
    }

    private String getStatusText(Integer status) {
        if (status == null) {
            return "已更新";
        }
        return switch (status) {
            case 0 -> "待处理";
            case 1 -> "已处理";
            case 2 -> "已取消";
            case 4 -> "待支付";
            case 3 -> "已完成";
            default -> "已更新";
        };
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean saveServiceApply(ServiceApply serviceApply) {
        serviceApply.setStatus(0); // 默认待处理状态
        serviceApply.setPayStatus(0);
        serviceApply.setDeductStatus(0);
        if (serviceApply.getDeleted() == null) {
            serviceApply.setDeleted(0);
        }

        BigDecimal cost = serviceApply.getCost();
        if (cost != null) {
            cost = cost.setScale(2, RoundingMode.HALF_UP);
            if (cost.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalStateException("费用不能为负数");
            }
            serviceApply.setCost(cost);
        }

        return save(serviceApply);
    }
    
    @Override
    public ServiceApply getByServiceId(Long serviceId) {
        LambdaQueryWrapper<ServiceApply> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ServiceApply::getServiceId, serviceId);
        return getOne(queryWrapper);
    }
    
    @Override
    public List<ServiceApply> listByUserId(Long userId) {
        LambdaQueryWrapper<ServiceApply> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ServiceApply::getUserId, userId);
        queryWrapper.orderByDesc(ServiceApply::getCreateTime);
        return list(queryWrapper);
    }
    
    @Override
    @Transactional
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean updateStatus(Long id, Integer status, String remark, Long senderId) {
        ServiceApply serviceApply = getById(id);
        if (serviceApply == null) {
            return false;
        }
        if (serviceApply.getDeleted() == null) {
            serviceApply.setDeleted(0);
        }
        Integer oldStatus = serviceApply.getStatus();
        Integer targetStatus = status;
        if (status != null && status == 1) {
            BigDecimal cost = serviceApply.getCost();
            if (cost != null && cost.compareTo(BigDecimal.ZERO) > 0) {
                targetStatus = 4;
            }
        }
        serviceApply.setStatus(targetStatus);
        if (senderId != null && targetStatus != null && (targetStatus == 1 || targetStatus == 4 || targetStatus == 3)) {
            serviceApply.setHandlerId(senderId);
        }
        if (remark != null && !remark.trim().isEmpty()) {
            serviceApply.setRemark(remark.trim());
        }
        
        // 当管理员将状态改为待支付时，设置支付状态为未支付
        if (targetStatus != null && targetStatus == 4 && (oldStatus == null || oldStatus == 0)) {
            serviceApply.setPayStatus(0);
        }

        if (targetStatus != null && targetStatus == 2 && (oldStatus == null || oldStatus == 0)) {
            Integer deductStatus = serviceApply.getDeductStatus();
            if (deductStatus != null && deductStatus == 1) {
                BigDecimal cost = serviceApply.getCost();
                Long userId = serviceApply.getUserId();
                if (cost != null && cost.compareTo(BigDecimal.ZERO) > 0 && userId != null) {
                    int updated = jdbcTemplate.update(
                            "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) + ? " +
                                    "WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL)",
                            cost,
                            userId
                    );
                    if (updated <= 0) {
                        throw new IllegalStateException("退款失败");
                    }
                    serviceApply.setDeductStatus(0);
                    serviceApply.setPayStatus(0);
                    serviceApply.setPayTime(null);
                }
            }
        }
        
        boolean success = updateById(serviceApply);
        if (success && (oldStatus == null || !oldStatus.equals(targetStatus))) {
            String statusText = getStatusText(targetStatus);
            String serviceName = serviceApply.getServiceName();
            if (serviceName == null || serviceName.trim().isEmpty()) {
                serviceName = "服务";
            }
            String content = "你的" + serviceName + "申请（#" + serviceApply.getId() + "）状态已更新为：" + statusText;
            if (remark != null && !remark.trim().isEmpty()) {
                content = content + "\n备注：" + remark.trim();
            }
            sendServiceApplyNotification(
                    serviceApply.getUserId(),
                    senderId != null ? senderId : 1L,
                    "服务申请状态更新：" + statusText,
                    content
            );
        }
        return success;
    }
    
    @Override
    @Transactional
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean payServiceApply(Long id, Long userId) {
        if (id == null || userId == null) {
            return false;
        }

        Map<String, Object> row;
        try {
            row = jdbcTemplate.queryForMap(
                    "SELECT `id`,`user_id`,`status`,`cost`,`pay_status`,`pay_time`,`deduct_status`,`service_name`,`handler_id` " +
                            "FROM `service_apply` WHERE `id` = ? AND (IFNULL(`deleted`, 0) = 0) FOR UPDATE",
                    id
            );
        } catch (Exception e) {
            return false;
        }

        Long dbUserId = row.get("user_id") == null ? null : ((Number) row.get("user_id")).longValue();
        Integer status = row.get("status") == null ? null : ((Number) row.get("status")).intValue();
        BigDecimal costRaw = row.get("cost") == null ? null : (BigDecimal) row.get("cost");
        Integer payStatus = row.get("pay_status") == null ? null : ((Number) row.get("pay_status")).intValue();
        Integer deductStatus = row.get("deduct_status") == null ? null : ((Number) row.get("deduct_status")).intValue();
        String serviceName = row.get("service_name") == null ? null : String.valueOf(row.get("service_name"));
        Long handlerId = row.get("handler_id") == null ? null : ((Number) row.get("handler_id")).longValue();

        if (dbUserId == null || !dbUserId.equals(userId)) {
            throw new IllegalArgumentException("只能支付自己的服务申请");
        }
        if (status == null || (status != 4 && status != 1)) {
            throw new IllegalStateException("服务申请状态不是待支付，无法支付");
        }
        if (payStatus != null && payStatus == 1) {
            throw new IllegalStateException("服务申请已支付，无需重复支付");
        }
        if (costRaw == null) {
            throw new IllegalStateException("服务申请费用无效");
        }

        BigDecimal cost = costRaw.setScale(2, RoundingMode.HALF_UP);
        if (cost.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("服务申请费用无效");
        }
        if (handlerId == null) {
            throw new IllegalStateException("服务申请未指定处理人，无法结算");
        }

        LocalDateTime now = LocalDateTime.now();

        if (deductStatus != null && deductStatus == 1) {
            int handlerBalanceUpdated = jdbcTemplate.update(
                    "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) + ? " +
                            "WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL)",
                    cost,
                    handlerId
            );
            if (handlerBalanceUpdated <= 0) {
                throw new IllegalStateException("处理人不存在，无法结算");
            }
            jdbcTemplate.update(
                    "UPDATE `service_apply` SET `pay_status` = 1, `pay_time` = COALESCE(`pay_time`, ?), `deduct_status` = 2, `status` = 3, `deleted` = 0, `update_time` = ? WHERE `id` = ? AND (IFNULL(`deleted`, 0) = 0)",
                    now,
                    now,
                    id
            );
            if (serviceName == null || serviceName.trim().isEmpty()) {
                serviceName = "服务";
            }
            sendServiceApplyNotification(
                    userId,
                    handlerId,
                    "服务申请支付成功",
                    "你的" + serviceName + "申请（#" + id + "）支付成功，服务已完成"
            );
            sendServiceApplyNotification(
                    handlerId,
                    userId,
                    "收到服务费用",
                    "服务申请（#" + id + "）费用已结算到你的余额：" + cost
            );
            return true;
        }

        int balanceUpdated = jdbcTemplate.update(
                "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) - ? " +
                        "WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL) AND IFNULL(`balance`, 0) >= ?",
                cost,
                userId,
                cost
        );
        if (balanceUpdated <= 0) {
            throw new IllegalStateException("余额不足，请充值");
        }

        int handlerBalanceUpdated = jdbcTemplate.update(
                "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) + ? " +
                        "WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL)",
                cost,
                handlerId
        );
        if (handlerBalanceUpdated <= 0) {
            throw new IllegalStateException("处理人不存在，无法结算");
        }

        jdbcTemplate.update(
                "UPDATE `service_apply` SET `pay_status` = 1, `pay_time` = COALESCE(`pay_time`, ?), `deduct_status` = 2, `status` = 3, `deleted` = 0, `update_time` = ? WHERE `id` = ? AND (IFNULL(`deleted`, 0) = 0)",
                now,
                now,
                id
        );

        if (serviceName == null || serviceName.trim().isEmpty()) {
            serviceName = "服务";
        }
        sendServiceApplyNotification(
                userId,
                handlerId,
                "服务申请支付成功",
                "你的" + serviceName + "申请（#" + id + "）支付成功，服务已完成"
        );
        sendServiceApplyNotification(
                handlerId,
                userId,
                "收到服务费用",
                "服务申请（#" + id + "）费用已结算到你的余额：" + cost
        );

        return true;
    }
}
