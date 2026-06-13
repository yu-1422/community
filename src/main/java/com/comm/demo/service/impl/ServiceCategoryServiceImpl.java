package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.ServiceCategory;
import com.comm.demo.mapper.ServiceCategoryMapper;
import com.comm.demo.service.ServiceCategoryService;
import org.springframework.stereotype.Service;

@Service
public class ServiceCategoryServiceImpl extends ServiceImpl<ServiceCategoryMapper, ServiceCategory> implements ServiceCategoryService {
}
