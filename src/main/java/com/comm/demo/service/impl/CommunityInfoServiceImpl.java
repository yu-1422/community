package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.CommunityInfo;
import com.comm.demo.mapper.CommunityInfoMapper;
import com.comm.demo.service.CommunityInfoService;
import org.springframework.stereotype.Service;

@Service
public class CommunityInfoServiceImpl extends ServiceImpl<CommunityInfoMapper, CommunityInfo> implements CommunityInfoService {

    @Override
    public CommunityInfo getCurrentCommunityInfo() {
        // 尝试从数据库获取第一条记录
        CommunityInfo communityInfo = this.getById(1L);
        if (communityInfo == null) {
            // 如果ID为1的记录不存在，尝试获取列表中的第一条
            java.util.List<CommunityInfo> list = this.list();
            if (!list.isEmpty()) {
                communityInfo = list.get(0);
            }
        }
        return communityInfo;
    }
}