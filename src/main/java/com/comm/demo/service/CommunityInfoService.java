package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.CommunityInfo;

public interface CommunityInfoService extends IService<CommunityInfo> {
    // 自定义业务方法
    CommunityInfo getCurrentCommunityInfo();
}