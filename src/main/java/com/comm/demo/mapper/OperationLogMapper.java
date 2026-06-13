package com.comm.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comm.demo.entity.OperationLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLog> {
}
