package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.ServiceApply;
import java.util.List;

public interface ServiceApplyService extends IService<ServiceApply> {
    // 新增服务申请
    boolean saveServiceApply(ServiceApply serviceApply);
    
    // 根据服务ID查询申请
    ServiceApply getByServiceId(Long serviceId);
    
    // 根据用户ID查询申请列表
    List<ServiceApply> listByUserId(Long userId);
    
    // 更新服务申请状态和备注
    boolean updateStatus(Long id, Integer status, String remark, Long senderId);
    
    // 用户支付服务费用
    boolean payServiceApply(Long id, Long userId);
}
