package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Repair;
import java.math.BigDecimal;

public interface RepairService extends IService<Repair> {
    // 自定义业务方法
    boolean updateRepairStatus(Long id, Integer status, String cancelReason, Long operatorUserId);
    boolean assignRepair(Long id, Long handlerId);
    boolean updateHandlerNotes(Long id, String handlerNotes);
    boolean completeRepair(Long id, Long handlerId, BigDecimal cost, String completeImages);
    boolean payRepair(Long id, Long userId);
}
