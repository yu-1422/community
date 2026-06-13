package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.Repair;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.RepairMapper;
import com.comm.demo.service.NotificationService;
import com.comm.demo.service.RepairService;
import com.comm.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class RepairServiceImpl extends ServiceImpl<RepairMapper, Repair> implements RepairService {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserService userService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private void sendRepairNotification(Long receiverId, Long senderId, String title, String content) {
        if (receiverId == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(receiverId);
        notification.setSenderId(senderId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(3);
        notification.setReadStatus(0);
        notification.setCreateTime(LocalDateTime.now());
        notification.setUpdateTime(LocalDateTime.now());
        notificationService.save(notification);
    }

    @Override
    public boolean updateRepairStatus(Long id, Integer status, String cancelReason, Long operatorUserId) {
        Repair repair = getById(id);
        if (repair == null) {
            return false;
        }
        Integer oldStatus = repair.getStatus();
        repair.setStatus(status);
        if (status != null && status == 3) {
            repair.setCancelReason(cancelReason != null ? cancelReason.trim() : null);
        } else {
            repair.setCancelReason(null);
        }
        // 如果是完成状态，设置维修时间
        if (status == 2) {
            repair.setRepairTime(LocalDateTime.now());
            if (repair.getPayStatus() == null) {
                repair.setPayStatus(0);
            }
        }
        repair.setUpdateTime(LocalDateTime.now());
        boolean success = updateById(repair);
        if (success && (oldStatus == null || !oldStatus.equals(status))) {
            boolean selfCancel = status != null
                    && status == 3
                    && operatorUserId != null
                    && repair.getUserId() != null
                    && repair.getUserId().equals(operatorUserId);
            String statusText = switch (status) {
                case 0 -> "待处理";
                case 1 -> "处理中";
                case 2 -> "已完成";
                case 3 -> "已取消";
                default -> "已更新";
            };
            Long senderId = operatorUserId != null
                    ? operatorUserId
                    : (repair.getHandlerId() != null ? repair.getHandlerId() : 1L);
            String operatorName = "管理员";
            if (operatorUserId != null) {
                User operator = userService.getById(operatorUserId);
                if (operator != null) {
                    if (operator.getNickname() != null && !operator.getNickname().isBlank()) {
                        operatorName = operator.getNickname();
                    } else if (operator.getUsername() != null && !operator.getUsername().isBlank()) {
                        operatorName = operator.getUsername();
                    }
                }
            }
            if (!selfCancel) {
                sendRepairNotification(
                        repair.getUserId(),
                        senderId,
                        "报修进度更新：" + statusText,
                        operatorName + " 更新了你的报修单（#" + repair.getId() + "）进度为：" + statusText
                );
            }
            if (repair.getHandlerId() != null) {
                sendRepairNotification(
                        repair.getHandlerId(),
                        1L,
                        "报修单状态变更：" + statusText,
                        "报修单（#" + repair.getId() + "）状态已变更为：" + statusText
                );
            }
        }
        return success;
    }

    @Override
    public boolean assignRepair(Long id, Long handlerId) {
        // 简化版本，直接设置处理人ID和状态
        Repair repair = getById(id);
        if (repair == null) {
            return false;
        }
        if (repair.getDeleted() != null && repair.getDeleted() == 1) {
            return false;
        }
        if (repair.getStatus() == null || repair.getStatus() != 0) {
            return false;
        }
        repair.setHandlerId(handlerId);
        repair.setStatus(1); // 处理中状态
        repair.setUpdateTime(LocalDateTime.now());
        boolean success = updateById(repair);
        if (success) {
            User handler = handlerId != null ? userService.getById(handlerId) : null;
            String handlerName = handler != null && handler.getUsername() != null ? handler.getUsername() : "维修人员";
            sendRepairNotification(
                    handlerId,
                    1L,
                    "收到新的报修指派",
                    "你被指派处理报修单（#" + repair.getId() + "）： " + (repair.getTitle() != null ? repair.getTitle() : "")
            );
            sendRepairNotification(
                    repair.getUserId(),
                    1L,
                    "报修已指派维修人员",
                    "你的报修单（#" + repair.getId() + "）已指派给 " + handlerName
            );
        }
        return success;
    }

    @Override
    public boolean updateHandlerNotes(Long id, String handlerNotes) {
        Repair repair = getById(id);
        if (repair == null) {
            return false;
        }
        repair.setNotes(handlerNotes);
        repair.setUpdateTime(LocalDateTime.now());
        boolean success = updateById(repair);
        if (success) {
            Long senderId = repair.getHandlerId() != null ? repair.getHandlerId() : 1L;
            sendRepairNotification(
                    repair.getUserId(),
                    senderId,
                    "报修备注已更新",
                    "你的报修单（#" + repair.getId() + "）备注已更新：" + (handlerNotes != null ? handlerNotes : "")
            );
        }
        return success;
    }

    @Override
    public boolean completeRepair(Long id, Long handlerId, BigDecimal cost, String completeImages) {
        Repair repair = getById(id);
        if (repair == null) {
            return false;
        }
        if (handlerId == null || repair.getHandlerId() == null || !repair.getHandlerId().equals(handlerId)) {
            return false;
        }
        if (repair.getStatus() == null || repair.getStatus() != 1) {
            return false;
        }
        if (cost == null || cost.compareTo(BigDecimal.ZERO) < 0) {
            return false;
        }

        repair.setCost(cost);
        repair.setCompleteImages(completeImages);
        repair.setStatus(2);
        repair.setPayStatus(0);
        repair.setPayTime(null);
        repair.setRepairTime(LocalDateTime.now());
        repair.setUpdateTime(LocalDateTime.now());
        boolean success = updateById(repair);
        if (success) {
            sendRepairNotification(
                    repair.getUserId(),
                    handlerId,
                    "报修已完工，待支付",
                    "你的报修单（#" + repair.getId() + "）已完工，需支付费用：" + cost
            );
        }
        return success;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public boolean payRepair(Long id, Long userId) {
        if (id == null || userId == null) {
            return false;
        }

        Map<String, Object> row;
        try {
            row = jdbcTemplate.queryForMap(
                    "SELECT `id`,`user_id`,`status`,`cost`,`pay_status`,`pay_time`,`deduct_status`,`handler_id` " +
                            "FROM `repair` WHERE `id` = ? FOR UPDATE",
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
        Long handlerId = row.get("handler_id") == null ? null : ((Number) row.get("handler_id")).longValue();

        if (dbUserId == null || !dbUserId.equals(userId)) {
            return false;
        }
        if (status == null || status != 2) {
            return false;
        }
        if (costRaw == null) {
            return false;
        }

        BigDecimal cost = costRaw.setScale(2, RoundingMode.HALF_UP);
        if (cost.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("费用不正确，无法支付");
        }

        LocalDateTime now = LocalDateTime.now();

        if (deductStatus != null && deductStatus >= 2) {
            if (payStatus == null || payStatus != 1) {
                jdbcTemplate.update(
                        "UPDATE `repair` SET `pay_status` = 1, `pay_time` = COALESCE(`pay_time`, ?), `update_time` = ? WHERE `id` = ?",
                        now,
                        now,
                        id
                );
            }
            return true;
        }

        if (deductStatus != null && deductStatus == 1) {
            if (handlerId != null) {
                int workerBalanceUpdated = jdbcTemplate.update(
                        "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) + ? " +
                                "WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL)",
                        cost,
                        handlerId
                );
                if (workerBalanceUpdated <= 0) {
                    throw new IllegalStateException("维修人员不存在，无法结算");
                }
                jdbcTemplate.update(
                        "UPDATE `repair` SET `pay_status` = 1, `pay_time` = COALESCE(`pay_time`, ?), `deduct_status` = 2, `update_time` = ? " +
                                "WHERE `id` = ?",
                        now,
                        now,
                        id
                );
                sendRepairNotification(
                        handlerId,
                        userId,
                        "收到维修费用",
                        "报修单（#" + id + "）费用已结算到你的余额：" + cost
                );
            } else if (payStatus == null || payStatus != 1) {
                jdbcTemplate.update(
                        "UPDATE `repair` SET `pay_status` = 1, `pay_time` = COALESCE(`pay_time`, ?), `update_time` = ? WHERE `id` = ?",
                        now,
                        now,
                        id
                );
            }
            Long senderId = handlerId != null ? handlerId : 1L;
            sendRepairNotification(
                    userId,
                    senderId,
                    "支付成功",
                    "你已完成报修单（#" + id + "）费用支付：" + cost
            );
            return true;
        }

        if (handlerId == null) {
            throw new IllegalStateException("未指派维修人员，无法结算");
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

        int workerBalanceUpdated = jdbcTemplate.update(
                "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) + ? " +
                        "WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL)",
                cost,
                handlerId
        );
        if (workerBalanceUpdated <= 0) {
            throw new IllegalStateException("维修人员不存在，无法结算");
        }

        jdbcTemplate.update(
                "UPDATE `repair` SET `pay_status` = 1, `pay_time` = COALESCE(`pay_time`, ?), `deduct_status` = 2, `update_time` = ? " +
                        "WHERE `id` = ?",
                now,
                now,
                id
        );

        Long senderId = handlerId;
        sendRepairNotification(
                userId,
                senderId,
                "支付成功",
                "你已完成报修单（#" + id + "）费用支付：" + cost
        );
        sendRepairNotification(
                handlerId,
                userId,
                "收到维修费用",
                "报修单（#" + id + "）费用已结算到你的余额：" + cost
        );
        return true;
    }
}
