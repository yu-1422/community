package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.ServiceInfo;

public interface ServiceInfoService extends IService<ServiceInfo> {
    // 自定义业务方法
    boolean updateServiceStatus(Long id, Integer status);
}