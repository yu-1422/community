package com.comm.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comm.demo.entity.Collection;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CollectionMapper2 extends BaseMapper<Collection> {
    // 这是一个简化版的映射器接口，仅扩展BaseMapper
    // 我们可以逐步添加需要的方法
}