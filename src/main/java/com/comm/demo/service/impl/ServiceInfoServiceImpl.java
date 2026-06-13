package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.ServiceInfo;
import com.comm.demo.mapper.ServiceInfoMapper;
import com.comm.demo.service.ServiceInfoService;
import org.springframework.stereotype.Service;

@Service
public class ServiceInfoServiceImpl extends ServiceImpl<ServiceInfoMapper, ServiceInfo> implements ServiceInfoService {

    @Override
    public boolean updateServiceStatus(Long id, Integer status) {
        ServiceInfo serviceInfo = getById(id);
        if (serviceInfo == null) {
            return false;
        }
        serviceInfo.setStatus(status);
        return updateById(serviceInfo);
    }
}