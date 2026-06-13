package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Collection;
import com.comm.demo.mapper.CollectionMapper;
import com.comm.demo.service.CollectionService;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CollectionServiceImpl extends ServiceImpl<CollectionMapper, Collection> implements CollectionService {

    @Override
    public List<Collection> getCollectionsByUserId(Long userId, Integer targetType) {
        if (targetType != null) {
            return lambdaQuery()
                    .eq(Collection::getUserId, userId)
                    .eq(Collection::getTargetType, targetType)
                    .orderByDesc(Collection::getCreateTime)
                    .list();
        } else {
            return lambdaQuery()
                    .eq(Collection::getUserId, userId)
                    .orderByDesc(Collection::getCreateTime)
                    .list();
        }
    }

    @Override
    public boolean isCollected(Long userId, Long targetId, Integer targetType) {
        Collection collection = lambdaQuery().eq(Collection::getUserId, userId)
                .eq(Collection::getTargetId, targetId)
                .eq(Collection::getTargetType, targetType)
                .one();
        return collection != null;
    }

    @Override
    public boolean toggleCollection(Long userId, Long targetId, Integer targetType) {
        Collection collection = lambdaQuery().eq(Collection::getUserId, userId)
                .eq(Collection::getTargetId, targetId)
                .eq(Collection::getTargetType, targetType)
                .one();
        if (collection != null) {
            // 已收藏，取消收藏
            return removeById(collection.getId());
        } else {
            // 未收藏，添加收藏
            Collection newCollection = new Collection();
            newCollection.setUserId(userId);
            newCollection.setTargetId(targetId);
            newCollection.setTargetType(targetType);
            return save(newCollection);
        }
    }
}