package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Collection;
import java.util.List;

public interface CollectionService extends IService<Collection> {
    // 自定义业务方法
    List<Collection> getCollectionsByUserId(Long userId, Integer targetType);
    boolean isCollected(Long userId, Long targetId, Integer targetType);
    boolean toggleCollection(Long userId, Long targetId, Integer targetType);
}