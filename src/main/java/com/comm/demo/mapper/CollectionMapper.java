package com.comm.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comm.demo.entity.Collection;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CollectionMapper extends BaseMapper<Collection> {
    // 可以添加自定义的查询方法
}